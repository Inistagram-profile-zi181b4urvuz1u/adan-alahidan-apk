package com.adan.alahidan

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class MoroccanCity(val id: String, val nameAr: String, val lat: Double, val lon: Double)
data class PrayerTimesDay(val date: LocalDate, val times: List<String>, val hijri: String, val source: String)
data class Prayer(val key: String, val name: String, val index: Int)

object PrayerRepository {
    val zone: ZoneId = ZoneId.of("Africa/Casablanca")
    val prayers = listOf(Prayer("fajr", "الفجر", 0), Prayer("dhuhr", "الظهر", 2),
        Prayer("asr", "العصر", 3), Prayer("maghrib", "المغرب", 4), Prayer("isha", "العشاء", 5))
    val CITIES = listOf(
        MoroccanCity("casablanca","الدار البيضاء",33.5731,-7.5898),
        MoroccanCity("rabat","الرباط",34.0209,-6.8416), MoroccanCity("marrakech","مراكش",31.6295,-7.9811),
        MoroccanCity("fes","فاس",34.0181,-5.0078), MoroccanCity("tangier","طنجة",35.7595,-5.8340),
        MoroccanCity("agadir","أكادير",30.4278,-9.5981), MoroccanCity("meknes","مكناس",33.8935,-5.5473),
        MoroccanCity("oujda","وجدة",34.6814,-1.9086), MoroccanCity("kenitra","القنيطرة",34.2610,-6.5802),
        MoroccanCity("tetouan","تطوان",35.5889,-5.3626), MoroccanCity("safi","آسفي",32.2994,-9.2372),
        MoroccanCity("jadida","الجديدة",33.2316,-8.5007), MoroccanCity("mellal","بني ملال",32.3373,-6.3498),
        MoroccanCity("nador","الناظور",35.1681,-2.9335), MoroccanCity("settat","سطات",33.0010,-7.6166),
        MoroccanCity("laayoune","العيون",27.1253,-13.1625), MoroccanCity("dakhla","الداخلة",23.6848,-15.9570),
        MoroccanCity("taza","تازة",34.2133,-4.0103), MoroccanCity("errachidia","الرشيدية",31.9314,-4.4248),
        MoroccanCity("ouarzazate","ورزازات",30.9189,-6.8934), MoroccanCity("khenifra","خنيفرة",32.9391,-5.6689),
        MoroccanCity("essaouira","الصويرة",31.5085,-9.7595), MoroccanCity("berrechid","برشيد",33.2655,-7.5875),
        MoroccanCity("sale","سلا",34.0531,-6.7985), MoroccanCity("chefchaouen","شفشاون",35.1688,-5.2636))
    fun prefs(c: Context) = c.getSharedPreferences("adan_prefs", Context.MODE_PRIVATE)
    fun today(): LocalDate = LocalDate.now(zone)
    fun getSelectedCity(c: Context): MoroccanCity {
        val p = prefs(c)
        if (p.getString("city_id", "casablanca") == "gps")
            return MoroccanCity("gps",p.getString("gps_name","موقعي")!!,
                p.getString("gps_lat","33.5731")!!.toDouble(),p.getString("gps_lon","-7.5898")!!.toDouble())
        return CITIES.find { it.id == p.getString("city_id","casablanca") } ?: CITIES.first()
    }
    fun setSelectedCity(c: Context, city: MoroccanCity) {
        prefs(c).edit().putString("city_id",city.id).apply()
    }
    fun isPrayerEnabled(c: Context, key: String) = prefs(c).getBoolean("bell_$key",true)
    fun setPrayerEnabled(c: Context,key: String,value: Boolean) { prefs(c).edit().putBoolean("bell_$key",value).apply() }
    fun offset(c: Context) = prefs(c).getInt("offset",2)
    private fun cacheKey(city: MoroccanCity, date: LocalDate) = "month_${city.id}_${city.lat}_${city.lon}_${date.year}_${date.monthValue}"
    private fun parse(data: JSONObject, date: LocalDate): PrayerTimesDay {
        val t = data.getJSONObject("timings")
        val h = data.getJSONObject("date").getJSONObject("hijri")
        return PrayerTimesDay(date,listOf("Fajr","Sunrise","Dhuhr","Asr","Maghrib","Isha").map { t.getString(it).take(5) },
            "${h.getString("day")} ${h.getJSONObject("month").getString("ar")} ${h.getString("year")}","Aladhan • طريقة المغرب 21")
    }
    fun day(c: Context,city: MoroccanCity,date: LocalDate = today()): PrayerTimesDay {
        try {
            val savedDay = prefs(c).getString("day_${city.id}_${city.lat}_${city.lon}_$date",null)
            if (savedDay != null) return parse(JSONObject(savedDay),date)
            val raw = prefs(c).getString(cacheKey(city,date),null)
            if (raw != null) {
                val a = JSONObject(raw).getJSONArray("data")
                for (i in 0 until a.length()) {
                    val d = a.getJSONObject(i)
                    if (d.getJSONObject("date").getJSONObject("gregorian").getString("date") == date.format(DateTimeFormatter.ofPattern("dd-MM-yyyy")))
                        return parse(d,date)
                }
            }
        } catch (_: Exception) { }
        val hijri = try {
            val h = java.time.chrono.HijrahDate.from(date)
            "${h.get(java.time.temporal.ChronoField.DAY_OF_MONTH)} / ${h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)} / ${h.get(java.time.temporal.ChronoField.YEAR)} هـ (تقريبي)"
        } catch (_: Exception) { "التاريخ الهجري تقريبي" }
        return PrayerTimesDay(date,PrayerMath.offline(date,city.lat,city.lon),hijri,"حساب فلكي تقريبي • دون إنترنت")
    }
    /** Network only on worker threads. Cache complete current and following month. */
    fun refresh(c: Context, city: MoroccanCity) {
        val dateToday=today()
        val dayKey="day_${city.id}_${city.lat}_${city.lon}_$dateToday"
        if (!prefs(c).contains(dayKey)) {
            var daily: HttpURLConnection?=null
            try {
                val formatted=dateToday.format(DateTimeFormatter.ofPattern("dd-MM-yyyy"))
                daily=URL("https://api.aladhan.com/v1/timings/$formatted?latitude=${city.lat}&longitude=${city.lon}&method=21&timezonestring=Africa%2FCasablanca").openConnection() as HttpURLConnection
                daily.connectTimeout=8000;daily.readTimeout=8000
                val result=JSONObject(daily.inputStream.bufferedReader().use { it.readText() })
                val data=result.getJSONObject("data")
                require(result.getInt("code")==200 && data.getJSONObject("date").getJSONObject("gregorian").getString("date")==formatted)
                prefs(c).edit().putString(dayKey,data.toString()).apply()
            } catch (_: Exception) { } finally { daily?.disconnect() }
        }
        for (date in listOf(today(),today().plusMonths(1))) {
            val key = cacheKey(city,date)
            if (prefs(c).contains(key) && System.currentTimeMillis()-prefs(c).getLong("${key}_at",0) < 86400000) continue
            var conn: HttpURLConnection? = null
            try {
                conn = URL("https://api.aladhan.com/v1/calendar/${date.year}/${date.monthValue}?latitude=${city.lat}&longitude=${city.lon}&method=21&timezonestring=Africa%2FCasablanca").openConnection() as HttpURLConnection
                conn.connectTimeout=12000;conn.readTimeout=15000
                val text=conn.inputStream.bufferedReader().use { it.readText() }
                val j=JSONObject(text)
                require(j.getInt("code")==200 && j.getJSONArray("data").length()>=28)
                prefs(c).edit().putString(key,text).putLong("${key}_at",System.currentTimeMillis()).apply()
            } catch (_: Exception) { } finally { conn?.disconnect() }
        }
    }
    fun timestamp(c: Context,d: PrayerTimesDay,p: Prayer): Long =
        d.date.atTime(LocalTime.parse(d.times[p.index])).atZone(zone).plusMinutes(offset(c).toLong()).toInstant().toEpochMilli()
    @Synchronized fun scheduleAlarms(c: Context) {
        val am=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show=PendingIntent.getActivity(c,0,Intent(c,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val city=getSelectedCity(c)
        // Stable date-slot IDs cancel disabled bells and prevent duplicate alarms after refresh.
        for (delta in 0..7) {
            val date=today().plusDays(delta.toLong()); val d=day(c,city,date)
            for ((i,p) in prayers.withIndex()) {
                val base=((date.toEpochDay()%8)*10+i).toInt()
                for (pre in listOf(false,true)) {
                    val id=1000+base+(if(pre) 10000 else 0)
                    val intent=Intent(c,AdhanReceiver::class.java).putExtra("prayer_name",p.name).putExtra("prayer_key",p.key).putExtra("pre",pre)
                    val pi=PendingIntent.getBroadcast(c,id,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                    am.cancel(pi)
                    val t=timestamp(c,d,p)-(if(pre) 10*60000 else 0)
                    if (delta>=7 || t<=System.currentTimeMillis() || !isPrayerEnabled(c,p.key) || (pre && !prefs(c).getBoolean("pre_adhan",false))) continue
                    if (Build.VERSION.SDK_INT>=31 && !am.canScheduleExactAlarms()) continue
                    try { am.setAlarmClock(AlarmManager.AlarmClockInfo(t,show),pi) } catch (_: SecurityException) { }
                }
            }
        }
        val maintenance=PendingIntent.getBroadcast(c,999,Intent(c,BootReceiver::class.java).setAction("com.adan.REFRESH"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        // Daily inexact maintenance is separate from exact adhan alarms.
        val next=today().plusDays(1).atTime(0,10).atZone(zone).toInstant().toEpochMilli()
        am.set(AlarmManager.RTC_WAKEUP,next,maintenance)
    }
}
