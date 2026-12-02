package com.adan.alahidan

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.*
import android.location.*
import android.net.Uri
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.*

class MainActivity: AppCompatActivity(), SensorEventListener {
    private val prefs get()=PrayerRepository.prefs(this)
    private val green=Color.parseColor("#17382C")
    private val gold=Color.parseColor("#E8C46E")
    private val goldDark=Color.parseColor("#B8872B")
    private val dark get()=prefs.getBoolean("dark",false)
    private val bg get()=Color.parseColor(if(dark) "#0E1A15" else "#F5EFE0")
    private val card get()=Color.parseColor(if(dark) "#14241D" else "#FFFBF0")
    private val ink get()=Color.parseColor(if(dark) "#F5EFE0" else "#17382C")
    private val muted get()=Color.parseColor(if(dark) "#B9B49F" else "#6B6451")
    private val border get()=Color.parseColor(if(dark) "#344A3C" else "#E3D8BC")
    private lateinit var body: FrameLayout
    private lateinit var navigation: LinearLayout
    private var tab=0
    private var city=PrayerRepository.CITIES.first()
    private lateinit var day: PrayerTimesDay
    private var countdown: TextView?=null
    private var nextName: TextView?=null
    private var compass: CompassView?=null
    private var compassText: TextView?=null
    private lateinit var sensors: SensorManager
    private var angle: Double?=null
    private val handler=Handler(Looper.getMainLooper())
    private var refreshing=false
    private val tick=object: Runnable {
        override fun run() {
            if(::day.isInitialized && day.date!=PrayerRepository.today()) { day=PrayerRepository.day(this@MainActivity,city);render();refresh() }
            updateCountdown();handler.postDelayed(this,1000)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab=savedInstanceState?.getInt("tab") ?: 0
        city=PrayerRepository.getSelectedCity(this);day=PrayerRepository.day(this,city)
        sensors=getSystemService(Context.SENSOR_SERVICE) as SensorManager
        // Recover volume if Android killed the previous playback process without onDestroy.
        val old=prefs.getInt("restore_alarm_volume",-1)
        if(old>=0 && !isAdhanRunning()) {
            try { (getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager).setStreamVolume(android.media.AudioManager.STREAM_ALARM,old,0) } catch (_: Exception) { }
            prefs.edit().remove("restore_alarm_volume").apply()
        }
        buildShell();refresh()
    }
    @Suppress("DEPRECATION") private fun isAdhanRunning(): Boolean =
        (getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getRunningServices(Int.MAX_VALUE).any { it.service.className==AdhanService::class.java.name }
    override fun onSaveInstanceState(outState: Bundle) { outState.putInt("tab",tab);super.onSaveInstanceState(outState) }
    private fun dp(n: Int)=(n*resources.displayMetrics.density).roundToInt()
    private fun background(color: Int,radius: Int=22,stroke: Boolean=false)=GradientDrawable().apply {
        setColor(color);cornerRadius=dp(radius).toFloat();if(stroke) setStroke(dp(1),border)
    }
    private fun label(text: String,size: Float=16f,color: Int=ink,bold: Boolean=false)=TextView(this).apply {
        this.text=text;textSize=size;setTextColor(color);gravity=Gravity.START or Gravity.CENTER_VERTICAL
        if(bold) typeface=Typeface.create("sans-serif",Typeface.BOLD)
        setLineSpacing(dp(3).toFloat(),1.1f)
    }
    private fun column()=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
    private fun row()=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL }
    private fun LinearLayout.space(h: Int=12) { addView(View(this@MainActivity),LinearLayout.LayoutParams(1,dp(h))) }
    private fun box(): LinearLayout=column().apply { background=background(card,22,true);setPadding(dp(18),dp(18),dp(18),dp(18)) }
    private fun button(text: String, filled: Boolean=false,action: ()->Unit)=TextView(this).apply {
        this.text=text;textSize=15f;gravity=Gravity.CENTER;typeface=Typeface.DEFAULT_BOLD
        setTextColor(if(filled) Color.WHITE else ink);background=background(if(filled) green else card,14,!filled)
        setPadding(dp(14),dp(13),dp(14),dp(13));isClickable=true;isFocusable=true
        setOnClickListener { action() }
        layoutParams=LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(9) }
    }
    private fun page(title: String,subtitle: String): LinearLayout {
        val scroll=ScrollView(this).apply { isFillViewport=true;clipToPadding=false }
        val c=column().apply { setPadding(dp(20),dp(20),dp(20),dp(28)) }
        c.addView(label(title,28f,ink,true));c.addView(label(subtitle,13f,muted));c.space(20)
        scroll.addView(c);body.addView(scroll);return c
    }
    private fun buildShell() {
        window.decorView.layoutDirection=View.LAYOUT_DIRECTION_RTL
        window.statusBarColor=bg;window.navigationBarColor=card
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=if(dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        val root=column().apply { setBackgroundColor(bg);layoutDirection=View.LAYOUT_DIRECTION_RTL }
        val header=row().apply { setPadding(dp(22),dp(12),dp(22),dp(8)) }
        header.addView(label("۞",30f,goldDark),LinearLayout.LayoutParams(dp(42),-2))
        header.addView(label("أذان اللحيدان",20f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(label("المغرب",12f,muted))
        root.addView(header)
        body=FrameLayout(this);root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        navigation=row().apply { setPadding(dp(6),dp(9),dp(6),dp(11));background=background(card,0) }
        root.addView(navigation,LinearLayout.LayoutParams(-1,dp(76)))
        setContentView(root);render()
    }
    private fun render() {
        if(!::body.isInitialized) return
        countdown=null;nextName=null;compass=null;compassText=null
        body.removeAllViews();navigation.removeAllViews()
        val titles=listOf("الرئيسية","القبلة","الأذكار","الإعدادات")
        val symbols=listOf("⌂","◈","☷","⚙")
        for(i in titles.indices) {
            val item=column().apply {
                gravity=Gravity.CENTER
                if(i==tab) background=background(if(dark) green else Color.parseColor("#EDE6D1"),15)
                addView(label(symbols[i],23f,if(i==tab) goldDark else muted).apply { gravity=Gravity.CENTER })
                addView(label(titles[i],11f,if(i==tab) ink else muted,i==tab).apply { gravity=Gravity.CENTER })
                setOnClickListener { tab=i;render() };contentDescription=titles[i]
            }
            navigation.addView(item,LinearLayout.LayoutParams(0,-1,1f))
        }
        when(tab) { 0->home();1->qibla();2->adhkar();else->settings() }
    }
    private fun home() {
        val c=page("حيّ على الصلاة","راحة القلب تبدأ من هنا")
        val hero=column().apply { background=background(green,26);setPadding(dp(20),dp(22),dp(20),dp(22)) }
        val top=row()
        val text=column()
        text.addView(label("الأذان القادم",13f,gold))
        nextName=label("—",31f,Color.WHITE,true);text.addView(nextName)
        text.addView(label("بصوت الشيخ محمد اللحيدان",11f,Color.parseColor("#D8E1CC")))
        top.addView(text,LinearLayout.LayoutParams(0,-2,1f))
        val photo=ImageView(this).apply {
            setImageResource(R.drawable.sheikh_luhaidan);scaleType=ImageView.ScaleType.CENTER_CROP
            background=background(gold,22);clipToOutline=true;contentDescription="الشيخ محمد اللحيدان"
        }
        top.addView(photo,LinearLayout.LayoutParams(dp(90),dp(104)).apply { marginStart=dp(8) });hero.addView(top)
        hero.space(18)
        countdown=label("00:00:00",43f,gold,true).apply {
            gravity=Gravity.CENTER;layoutDirection=View.LAYOUT_DIRECTION_LTR;typeface=Typeface.MONOSPACE
        };hero.addView(countdown)
        hero.addView(label("متبقي على تنبيه الأذان • إزاحة ${PrayerRepository.offset(this)} د",11f,Color.parseColor("#D8E1CC")).apply { gravity=Gravity.CENTER })
        hero.space(16)
        hero.addView(View(this).apply { setBackgroundColor(Color.parseColor("#42614D")) },LinearLayout.LayoutParams(-1,dp(1)))
        hero.space(12)
        hero.addView(label("⌖  ${city.nameAr}",15f,Color.WHITE,true))
        hero.addView(label("${day.hijri}\n${day.date.format(DateTimeFormatter.ofPattern("EEEE، d MMMM yyyy",Locale("ar")))}",12f,Color.parseColor("#D8E1CC")))
        c.addView(hero);c.space(20)
        val heading=row();heading.addView(label("مواقيت اليوم",20f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
        heading.addView(label("Africa/Casablanca",10f,muted).apply { layoutDirection=View.LAYOUT_DIRECTION_LTR });c.addView(heading);c.space(10)
        val list=box().apply { setPadding(dp(15),dp(6),dp(15),dp(6)) }
        val names=listOf("الفجر","الشروق","الظهر","العصر","المغرب","العشاء")
        val icons=listOf("☾","☀","☀","◷","◒","☾")
        for(i in names.indices) {
            val r=row().apply { minimumHeight=dp(60) }
            r.addView(label(icons[i],23f,goldDark),LinearLayout.LayoutParams(dp(34),-2))
            r.addView(label(names[i],17f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
            r.addView(label(day.times[i],21f,ink,true).apply { layoutDirection=View.LAYOUT_DIRECTION_LTR;gravity=Gravity.CENTER },LinearLayout.LayoutParams(dp(75),-2))
            val prayer=PrayerRepository.prayers.find { it.index==i }
            if(prayer!=null) {
                val bell=label(if(PrayerRepository.isPrayerEnabled(this,prayer.key)) "🔔" else "🔕",20f).apply {
                    gravity=Gravity.CENTER;contentDescription="تفعيل أو كتم أذان ${prayer.name}";isFocusable=true
                    setOnClickListener {
                        val value=!PrayerRepository.isPrayerEnabled(this@MainActivity,prayer.key)
                        PrayerRepository.setPrayerEnabled(this@MainActivity,prayer.key,value)
                        this.text=if(value) "🔔" else "🔕"
                        thread { PrayerRepository.scheduleAlarms(applicationContext) }
                    }
                };r.addView(bell,LinearLayout.LayoutParams(dp(48),dp(52)))
            } else r.addView(label("—",18f,muted).apply { gravity=Gravity.CENTER },LinearLayout.LayoutParams(dp(48),dp(52)))
            list.addView(r)
            if(i<5) list.addView(View(this).apply { setBackgroundColor(border) },LinearLayout.LayoutParams(-1,dp(1)))
        }
        c.addView(list);c.space(10)
        c.addView(label(day.source,11f,muted))
        c.addView(label("المواقيت المعروضة قبل الإزاحة. التنبيه +${PrayerRepository.offset(this)} دقيقة. راجع مسجدك؛ لا توجد مزامنة مضمونة بالثانية.",11f,muted))
        if(Build.VERSION.SDK_INT>=31 && !(getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms())
            c.addView(button("⚠ فعّل إذن المنبّهات الدقيقة") { exactPermission() })
        if(!androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled())
            c.addView(button("⚠ فعّل الإشعارات من الإعدادات") { tab=3;render() })
        c.addView(button("تحديث المواقيت",true) { refresh(true) })
        c.addView(button("إيقاف الأذان") { stopService(Intent(this,AdhanService::class.java)) })
        if(PrayerLockManager.isLocked(this)) c.addView(button("العودة إلى الصلاة أولاً") { startActivity(Intent(this,PrayerLockActivity::class.java)) })
        updateCountdown()
    }
    private fun updateCountdown() {
        if(countdown==null) return
        val now=System.currentTimeMillis()
        var upcoming: Pair<Prayer,Long>?=null
        for(delta in 0..1) {
            val d=PrayerRepository.day(this,city,PrayerRepository.today().plusDays(delta.toLong()))
            for(p in PrayerRepository.prayers) {
                val t=PrayerRepository.timestamp(this,d,p)
                if(t>now) { upcoming=p to t;break }
            }
            if(upcoming!=null) break
        }
        upcoming?.let { (p,t)->
            nextName?.text=p.name
            val s=(t-now+999)/1000
            countdown?.text=String.format(Locale.US,"%02d:%02d:%02d",s/3600,s%3600/60,s%60)
        }
    }
    private fun refresh(showToast: Boolean=false) {
        if(refreshing) return
        refreshing=true
        if(showToast) toast("جارٍ تحديث الشهر وحفظه دون إنترنت…")
        val selected=city
        thread {
            try { PrayerRepository.refresh(applicationContext,selected);PrayerRepository.scheduleAlarms(applicationContext) }
            finally { runOnUiThread {
                refreshing=false
                if(!isFinishing && selected==city) { day=PrayerRepository.day(this,city);render();if(showToast) toast(day.source) }
            } }
        }
    }
    private fun qibla() {
        val c=page("اتجاه القبلة","من ${city.nameAr} إلى المسجد الحرام")
        val b=PrayerMath.qibla(city.lat,city.lon)
        val card=box()
        card.addView(label("وجّه هاتفك نحو الكعبة",20f,ink,true).apply { gravity=Gravity.CENTER })
        compass=CompassView(this,b).apply { heading=angle ?: 0.0 }
        card.addView(compass,LinearLayout.LayoutParams(-1,dp(310)))
        compassText=label("حرّك الهاتف برفق لمعايرة البوصلة",14f,muted).apply { gravity=Gravity.CENTER };card.addView(compassText)
        card.addView(label(String.format(Locale.US,"%.1f°",b),32f,goldDark,true).apply { gravity=Gravity.CENTER;layoutDirection=View.LAYOUT_DIRECTION_LTR })
        card.addView(label("زاوية القبلة من الشمال الحقيقي",13f,muted).apply { gravity=Gravity.CENTER });c.addView(card);c.space()
        c.addView(label("ضع الهاتف مسطحًا بعيدًا عن المعادن والمغناطيس. حرّكه على شكل 8. دقة الاتجاه تعتمد على مستشعر الهاتف؛ التصحيح المغناطيسي محسوب لموقعك.",14f,muted))
        if(sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)==null && sensors.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)==null)
            c.addView(label("لا يتوفر مستشعر اتجاه مناسب. زاوية القبلة الرقمية متاحة أعلاه.",15f,goldDark))
    }
    override fun onSensorChanged(event: SensorEvent?) {
        if(event==null || tab!=1) return
        val rotation=FloatArray(9);SensorManager.getRotationMatrixFromVector(rotation,event.values)
        val adjusted=FloatArray(9)
        @Suppress("DEPRECATION") val displayRotation=windowManager.defaultDisplay.rotation
        val axes=when(displayRotation) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotation,axes.first,axes.second,adjusted)
        val orientation=FloatArray(3);SensorManager.getOrientation(adjusted,orientation)
        val declination=GeomagneticField(city.lat.toFloat(),city.lon.toFloat(),0f,System.currentTimeMillis()).declination
        val raw=PrayerMath.normalize(Math.toDegrees(orientation[0].toDouble())+declination)
        angle=angle?.let { PrayerMath.smoothAngle(it,raw) } ?: raw
        compass?.heading=angle!!;compass?.invalidate()
        val diff=abs(((PrayerMath.qibla(city.lat,city.lon)-angle!!+540)%360)-180)
        compassText?.text=if(diff<5) "✓ أنت في اتجاه القبلة" else "لف الهاتف حتى يشير السهم للأعلى"
    }
    override fun onAccuracyChanged(sensor: Sensor?,accuracy: Int) {
        if(accuracy==SensorManager.SENSOR_STATUS_UNRELIABLE) compassText?.text="الدقة ضعيفة؛ عاير البوصلة بعيدًا عن المعادن"
    }
    override fun onResume() {
        super.onResume();handler.post(tick)
        if(::day.isInitialized) { day=PrayerRepository.day(this,city);render() }
        val sensor=sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) ?: sensors.getDefaultSensor(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR)
        sensor?.let { sensors.registerListener(this,it,SensorManager.SENSOR_DELAY_UI) }
        if(::day.isInitialized) thread { PrayerRepository.scheduleAlarms(applicationContext) }
    }
    override fun onPause() { handler.removeCallbacks(tick);sensors.unregisterListener(this);super.onPause() }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null);super.onDestroy() }

    private fun adhkar() {
        val c=page("اذكر الله","ألا بذكر الله تطمئن القلوب")
        val counter=box()
        counter.addView(label("المسبحة",22f,ink,true))
        counter.addView(label("سبحان الله • الحمد لله • الله أكبر",15f,muted))
        val value=label(prefs.getInt("tasbih",0).toString(),56f,goldDark,true).apply { gravity=Gravity.CENTER }
        counter.addView(value)
        counter.addView(button("سبّح  +1",true) {
            val n=prefs.getInt("tasbih",0)+1;prefs.edit().putInt("tasbih",n).apply();value.text=n.toString()
        })
        counter.addView(button("تصفير العداد") { prefs.edit().putInt("tasbih",0).apply();value.text="0" })
        c.addView(counter);c.space(18)
        var period=prefs.getInt("adhkar_period",0)
        val choice=row()
        val morning=button("أذكار الصباح",period==0) { prefs.edit().putInt("adhkar_period",0).apply();render() }
        val evening=button("أذكار المساء",period==1) { prefs.edit().putInt("adhkar_period",1).apply();render() }
        choice.addView(morning,LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=dp(4) })
        choice.addView(evening,LinearLayout.LayoutParams(0,-2,1f).apply { marginStart=dp(4) });c.addView(choice);c.space()
        val adhkar=listOf(
            Triple("سيد الاستغفار","اللهم أنت ربي لا إله إلا أنت، خلقتني وأنا عبدك، وأنا على عهدك ووعدك ما استطعت، أعوذ بك من شر ما صنعت، أبوء لك بنعمتك علي، وأبوء بذنبي فاغفر لي، فإنه لا يغفر الذنوب إلا أنت.\nالبخاري 6306",1),
            Triple("التسبيح","سبحان الله وبحمده.\nمسلم 2692 — مائة مرة صباحًا ومساءً",100),
            Triple("التوحيد","لا إله إلا الله وحده لا شريك له، له الملك وله الحمد، وهو على كل شيء قدير.\nالبخاري 3293، مسلم 2691 — مائة مرة في اليوم",100),
            Triple("الإخلاص والمعوذتان","قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُنْ لَهُ كُفُوًا أَحَدٌ\n\nقُلْ أَعُوذُ بِرَبِّ الْفَلَقِ ۝ مِنْ شَرِّ مَا خَلَقَ ۝ وَمِنْ شَرِّ غَاسِقٍ إِذَا وَقَبَ ۝ وَمِنْ شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ ۝ وَمِنْ شَرِّ حَاسِدٍ إِذَا حَسَدَ\n\nقُلْ أَعُوذُ بِرَبِّ النَّاسِ ۝ مَلِكِ النَّاسِ ۝ إِلَهِ النَّاسِ ۝ مِنْ شَرِّ الْوَسْوَاسِ الْخَنَّاسِ ۝ الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ ۝ مِنَ الْجِنَّةِ وَالنَّاسِ\nأبو داود 5082، الترمذي 3575 — السور الثلاث، ثلاث مرات",3)
        )
        val date=PrayerRepository.today().toString()
        for((index,item) in adhkar.withIndex()) {
            val key="dhikr_${date}_${period}_$index"
            val card=box();card.addView(label(item.first,19f,ink,true));card.space(8)
            card.addView(label(item.second,17f,ink));card.space(8)
            lateinit var count: TextView
            count=button("${prefs.getInt(key,0)} / ${item.third}  •  اضغط بعد القراءة",true) {
                val n=(prefs.getInt(key,0)+1).coerceAtMost(item.third);prefs.edit().putInt(key,n).apply()
                count.text=if(n==item.third) "✓ اكتمل الذكر" else "$n / ${item.third}  •  اضغط بعد القراءة"
            };card.addView(count);c.addView(card);c.space()
        }
        val hadith=box();hadith.addView(label("من هدي النبي ﷺ",21f,ink,true));hadith.space()
        hadith.addView(label("«أحب الأعمال إلى الله الصلاة على وقتها»\nالبخاري 527، مسلم 85\n\n«الطهور شطر الإيمان»\nمسلم 223\n\n«من صلى علي واحدة صلى الله عليه بها عشرًا»\nمسلم 408\n\n«العهد الذي بيننا وبينهم الصلاة، فمن تركها فقد كفر»\nأحمد 22987، الترمذي 2621 (حسن صحيح؛ ترقيم أحمد يختلف باختلاف الطبعة).",17f))
        hadith.space();hadith.addView(label("الشافعي إمام فقيه؛ لا ننسب أقوالًا إليه على أنها أحاديث نبوية دون تخريج موثوق. أرقام الأحاديث حسب الترقيم الشائع.",12f,muted));c.addView(hadith)
    }
    private fun settings() {
        val c=page("الإعدادات","اجعل الأذان أقرب إليك")
        val location=box();location.addView(label("الموقع والتوقيت",21f,ink,true));location.addView(label(city.nameAr,16f,muted))
        location.addView(button("اختيار المدينة") { cityPicker() })
        location.addView(button("تحديد موقعي GPS") { locate() })
        location.addView(button("إضافة محلة بالإحداثيات") { customLocation() })
        location.addView(label("التوقيت: Africa/Casablanca • يشمل تغييرات الساعة القانونية حسب بيانات نظام الهاتف.",12f,muted))
        c.addView(location);c.space()
        val options=box();options.addView(label("التفضيلات",21f,ink,true))
        options.addView(toggle("الوضع الداكن",prefs.getBoolean("dark",false)) { prefs.edit().putBoolean("dark",it).apply();buildShell() })
        options.addView(toggle("تنبيه قبل الأذان بعشر دقائق",prefs.getBoolean("pre_adhan",false)) { prefs.edit().putBoolean("pre_adhan",it).apply();thread { PrayerRepository.scheduleAlarms(applicationContext) } })
        options.addView(button("إزاحة الأذان: ${PrayerRepository.offset(this)} دقيقة") {
            val values=(-5..10).toList()
            AlertDialog.Builder(this).setTitle("إزاحة التنبيه عن الوقت المعروض").setSingleChoiceItems(values.map { "$it دقيقة" }.toTypedArray(),values.indexOf(PrayerRepository.offset(this))) { dialog,which ->
                prefs.edit().putInt("offset",values[which]).apply();thread { PrayerRepository.scheduleAlarms(applicationContext) };dialog.dismiss();render()
            }.setNegativeButton("إلغاء",null).show()
        })
        c.addView(options);c.space()
        val focus=box();focus.addView(label("الصلاة أولاً",21f,ink,true))
        focus.addView(label("ميزة اختيارية. تبدأ مع الأذان؛ يحسب العداد 10 دقائق والشاشة مطفأة فقط. يمكنك الخروج للطوارئ أو إيقاف الميزة دائمًا.",14f,muted))
        focus.addView(toggle("تفعيل جلسة التركيز عند الأذان",prefs.getBoolean("focus_enabled",false)) { value ->
            if(value) {
                AlertDialog.Builder(this).setTitle("موافقة على التركيز الاختياري")
                    .setMessage(getString(R.string.accessibility_description)+"\nلا يلزم تفعيل إمكانية الوصول لسماع الأذان.")
                    .setPositiveButton("أوافق") { _,_ -> prefs.edit().putBoolean("focus_enabled",true).apply();render() }
                    .setNegativeButton("إلغاء") { _,_ -> render() }.setOnCancelListener { render() }.show()
            } else { prefs.edit().putBoolean("focus_enabled",false).apply();PrayerLockManager.unlock(this);stopService(Intent(this,PrayerFocusService::class.java)) }
        })
        focus.addView(button("خدمة تذكير فتح التطبيقات (اختيارية)") {
            AlertDialog.Builder(this).setTitle("إفصاح إمكانية الوصول").setMessage(getString(R.string.accessibility_description))
                .setPositiveButton("فتح إعدادات إمكانية الوصول") { _,_ -> openSettings(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }.setNegativeButton("إلغاء",null).show()
        })
        focus.addView(button("إنهاء جلسة التركيز") { PrayerLockManager.unlock(this);stopService(Intent(this,PrayerFocusService::class.java));toast("انتهت جلسة التركيز") })
        c.addView(focus);c.space()
        val permissions=box();permissions.addView(label("جاهزية التنبيهات",21f,ink,true))
        val exact=Build.VERSION.SDK_INT<31 || (getSystemService(Context.ALARM_SERVICE) as AlarmManager).canScheduleExactAlarms()
        val notifications=androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
        permissions.addView(label("المنبهات الدقيقة: ${if(exact) "مفعّلة ✓" else "غير مفعّلة ⚠"}\nالإشعارات: ${if(notifications) "مفعّلة ✓" else "غير مفعّلة ⚠"}",14f,muted))
        permissions.addView(button("السماح بالمنبهات الدقيقة") { exactPermission() })
        permissions.addView(button("إذن الإشعارات") {
            if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.POST_NOTIFICATIONS),20)
            else openSettings(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,packageName))
        })
        if(Build.VERSION.SDK_INT>=34) permissions.addView(button("إشعارات ملء الشاشة") { openSettings(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:$packageName"))) })
        permissions.addView(button("إعدادات عدم الإزعاج") {
            AlertDialog.Builder(this).setTitle("عدم الإزعاج").setMessage("اسمح للمنبّهات في إعدادات عدم الإزعاج. استخدام قناة المنبّه لا يضمن تجاوز كل أوضاع DND. لا يغيّر التطبيق وضع عدم الإزعاج تلقائيًا.")
                .setPositiveButton("فتح الإعدادات") { _,_ -> openSettings(Intent("android.settings.ZEN_MODE_SETTINGS")) }.setNegativeButton("رجوع",null).show()
        })
        permissions.addView(button("إعدادات توفير البطارية") { openSettings(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) })
        permissions.addView(button("تجربة الأذان",true) { ContextCompat.startForegroundService(this,Intent(this,AdhanService::class.java).putExtra("prayer_name","تجريبي")) })
        permissions.addView(button("إيقاف الأذان") { stopService(Intent(this,AdhanService::class.java)) })
        permissions.addView(label("تُضبط قناة المنبّه على 50% أثناء الأذان ثم تُستعاد. قد تمنع إعدادات الجهاز أو الإيقاف الإجباري التنبيه. أعد فتح التطبيق بعد الإيقاف الإجباري.",12f,muted))
        c.addView(permissions);c.space()
        c.addView(label("أذان اللحيدان 2.0\nKotlin • واجهات Android أصلية • دون WebView\nالمواقيت: Aladhan (طريقة المغرب)، وليست اتصالًا رسميًا مباشرًا بوزارة الأوقاف. الفلك دون إنترنت تقريبي، والتاريخ الهجري قد يختلف عن الإعلان المغربي.\nالموقع يُرسل إلى Aladhan لجلب المواقيت فقط. لا إعلانات ولا تحليلات. لا تُرسل بيانات استخدام التطبيقات.\nالصوت والصورة من المستودع المقدم؛ يلزم التحقق من حقوق إعادة التوزيع قبل النشر العام.",12f,muted))
    }
    private fun toggle(title: String,value: Boolean,change: (Boolean)->Unit)=Switch(this).apply {
        text=title;textSize=15f;setTextColor(ink);isChecked=value;setPadding(0,dp(12),0,dp(12));minimumHeight=dp(52)
        setOnCheckedChangeListener { _,checked -> change(checked) }
    }
    private fun cityPicker() {
        AlertDialog.Builder(this).setTitle("اختر المدينة المغربية").setItems(PrayerRepository.CITIES.map { it.nameAr }.toTypedArray()) { _,i ->
            city=PrayerRepository.CITIES[i];PrayerRepository.setSelectedCity(this,city);day=PrayerRepository.day(this,city);angle=null;render();refresh(true)
        }.setNegativeButton("إلغاء",null).show()
    }
    private fun saveCoordinates(lat: Double,lon: Double,name: String) {
        prefs.edit().putString("city_id","gps").putString("gps_lat",lat.toString()).putString("gps_lon",lon.toString()).putString("gps_name",name).apply()
        city=PrayerRepository.getSelectedCity(this);day=PrayerRepository.day(this,city);angle=null;render();refresh(true)
    }
    private fun customLocation() {
        val c=column().apply { setPadding(dp(20),dp(10),dp(20),dp(10)) }
        val name=EditText(this).apply { hint="اسم المحلة" };val lat=EditText(this).apply { hint="خط العرض، مثال 33.5731";inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED }
        val lon=EditText(this).apply { hint="خط الطول، مثال -7.5898";inputType=lat.inputType }
        c.addView(name);c.addView(lat);c.addView(lon)
        val dialog=AlertDialog.Builder(this).setTitle("إحداثيات محلتك في المغرب").setView(c).setPositiveButton("حفظ",null).setNegativeButton("إلغاء",null).create()
        dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val a=lat.text.toString().toDoubleOrNull();val b=lon.text.toString().toDoubleOrNull()
            if(a==null || b==null || a !in 20.0..37.0 || b !in -18.0..0.0) toast("أدخل إحداثيات صحيحة داخل المغرب")
            else { saveCoordinates(a,b,name.text.toString().ifBlank { "محلتي" });dialog.dismiss() }
        } };dialog.show()
    }
    private fun locate() {
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED && ContextCompat.checkSelfPermission(this,Manifest.permission.ACCESS_COARSE_LOCATION)!=PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION),21);return
        }
        val lm=getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val provider=when { lm.isProviderEnabled(LocationManager.GPS_PROVIDER)->LocationManager.GPS_PROVIDER;lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)->LocationManager.NETWORK_PROVIDER;else->null }
        if(provider==null) { toast("فعّل خدمات الموقع أولًا");openSettings(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));return }
        toast("جارٍ تحديد الموقع…")
        try {
            if(Build.VERSION.SDK_INT>=30) {
                val cancel=CancellationSignal();handler.postDelayed({ cancel.cancel() },30000)
                lm.getCurrentLocation(provider,cancel,mainExecutor) { loc ->
                    if(loc==null) toast("تعذر تحديد الموقع؛ اختر مدينة أو أدخل الإحداثيات") else acceptLocation(loc)
                }
            } else {
                @Suppress("DEPRECATION") val last=lm.getLastKnownLocation(provider)
                if(last!=null && System.currentTimeMillis()-last.time<3600000) acceptLocation(last)
                else {
                    val listener=object: LocationListener {
                        override fun onLocationChanged(location: Location) { lm.removeUpdates(this);acceptLocation(location) }
                        @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?,status: Int,extras: Bundle?) { }
                        override fun onProviderEnabled(provider: String) { }
                        override fun onProviderDisabled(provider: String) { }
                    }
                    lm.requestLocationUpdates(provider,0,0f,listener,Looper.getMainLooper())
                    handler.postDelayed({ lm.removeUpdates(listener) },30000)
                }
            }
        } catch (_: SecurityException) { toast("يلزم إذن الموقع") }
    }
    private fun acceptLocation(loc: Location) {
        if(loc.latitude !in 20.0..37.0 || loc.longitude !in -18.0..0.0) { toast("هذا الإصدار مخصص لتوقيت المغرب؛ اختر مدينة مغربية");return }
        val nearest=PrayerRepository.CITIES.minByOrNull { (it.lat-loc.latitude).pow(2)+(it.lon-loc.longitude).pow(2) }!!
        saveCoordinates(loc.latitude,loc.longitude,"موقعي قرب ${nearest.nameAr}")
    }
    override fun onRequestPermissionsResult(requestCode: Int,permissions: Array<out String>,grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==21 && grantResults.any { it==PackageManager.PERMISSION_GRANTED }) locate() else if(requestCode==20) render()
    }
    private fun exactPermission() {
        if(Build.VERSION.SDK_INT>=31) openSettings(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName")))
        else toast("إذن المنبّهات متاح على هذا الإصدار")
    }
    private fun openSettings(intent: Intent) { try { startActivity(intent) } catch (_: Exception) { toast("هذه الإعدادات غير متاحة على جهازك") } }
    private fun toast(text: String)=Toast.makeText(this,text,Toast.LENGTH_LONG).show()
}

/** One native Canvas compass; no layout churn or repeated animations. */
class CompassView(context: Context,private val bearing: Double): View(context) {
    var heading=0.0
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val x=width/2f;val y=height/2f;val r=min(width,height)*0.40f
        p.style=Paint.Style.STROKE;p.strokeWidth=3f;p.color=Color.parseColor("#B8872B")
        canvas.drawCircle(x,y,r,p);canvas.drawCircle(x,y,r*0.88f,p)
        canvas.save();canvas.rotate(-heading.toFloat(),x,y)
        for(i in 0 until 72) {
            val a=Math.toRadians(i*5.0);val major=i%6==0
            p.strokeWidth=if(major) 3f else 1.5f
            val inner=if(major) r*0.78 else r*0.83
            canvas.drawLine(x+(sin(a)*inner).toFloat(),y-(cos(a)*inner).toFloat(),x+(sin(a)*r*0.86).toFloat(),y-(cos(a)*r*0.86).toFloat(),p)
        }
        p.style=Paint.Style.FILL;p.textSize=r*0.15f;p.textAlign=Paint.Align.CENTER
        canvas.drawText("N",x,y-r*0.60f,p);canvas.drawText("S",x,y+r*0.69f,p)
        canvas.drawText("E",x+r*0.65f,y+r*0.05f,p);canvas.drawText("W",x-r*0.65f,y+r*0.05f,p)
        canvas.restore();canvas.save();canvas.rotate((bearing-heading).toFloat(),x,y)
        val path=Path().apply { moveTo(x,y-r*0.72f);lineTo(x-r*0.15f,y+r*0.25f);lineTo(x,y+r*0.12f);lineTo(x+r*0.15f,y+r*0.25f);close() }
        p.color=Color.parseColor("#B8872B");canvas.drawPath(path,p)
        p.color=Color.parseColor("#17382C");canvas.drawCircle(x,y,r*0.10f,p)
        canvas.restore()
        p.color=Color.parseColor("#B8872B");p.textSize=r*0.18f;canvas.drawText("◆",x,y-r*1.07f,p)
    }
}
