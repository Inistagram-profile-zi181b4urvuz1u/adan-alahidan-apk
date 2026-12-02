package com.adan.alahidan
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock
object PrayerLockManager {
    const val REQUIRED_SCREEN_OFF_MS=600000L
    private fun prefs(c: Context)=c.getSharedPreferences("prayer_focus",Context.MODE_PRIVATE)
    fun startLock(c: Context,name: String) {
        prefs(c).edit().putBoolean("locked",true).putString("name",name).putInt("attempt",0)
            .putLong("accum",0).putLong("off",0).apply()
        if(!(c.getSystemService(Context.POWER_SERVICE) as PowerManager).isInteractive) onScreenOff(c)
    }
    fun isLocked(c: Context)=prefs(c).getBoolean("locked",false)
    fun getPrayerName(c: Context)=prefs(c).getString("name","الصلاة")!!
    @Synchronized fun onScreenOff(c: Context) {
        if(isLocked(c) && prefs(c).getLong("off",0)==0L) prefs(c).edit().putLong("off",SystemClock.elapsedRealtime()).apply()
    }
    @Synchronized fun onScreenOn(c: Context) {
        val p=prefs(c);val off=p.getLong("off",0)
        if(off>0) p.edit().putLong("accum",p.getLong("accum",0)+(SystemClock.elapsedRealtime()-off).coerceAtLeast(0)).putLong("off",0).apply()
    }
    fun getRemainingMs(c: Context): Long {
        val p=prefs(c);val off=p.getLong("off",0)
        val extra=if(off>0) (SystemClock.elapsedRealtime()-off).coerceAtLeast(0) else 0
        return (REQUIRED_SCREEN_OFF_MS-p.getLong("accum",0)-extra).coerceAtLeast(0)
    }
    fun resetTimer(c: Context) { prefs(c).edit().putLong("accum",0).putLong("off",0).apply() }
    fun unlock(c: Context) { prefs(c).edit().clear().apply() }
    fun nextClickMessage(c: Context): String {
        val p=prefs(c);val count=p.getInt("attempt",0)+1;p.edit().putInt("attempt",count).apply()
        return when(count) {
            1 -> "نوض تصلي!"
            2 -> "الصلاة ثقيلة على المنافقين!"
            3 -> "إن العهد الذي بيننا وبينهم الصلاة، فمن تركها فقد كفر"
            4 -> "فويلٌ للمصلين الذين هم عن صلاتهم ساهون"
            else -> "وا نوووووووض تصلي ${getPrayerName(c)}!"
        }
    }
}
