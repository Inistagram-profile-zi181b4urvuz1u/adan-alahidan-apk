package com.adan.alahidan

import android.content.Context

object PrayerLockManager {
    private const val PREFS = "prayer_lock_prefs"
    private const val KEY_LOCKED = "is_locked"
    private const val KEY_PRAYER = "locked_prayer"
    private const val KEY_CLICKS = "click_count"
    private const val KEY_SCREEN_OFF_ACCUM_MS = "screen_off_accum_ms"
    private const val KEY_LAST_SCREEN_OFF_TS = "last_screen_off_ts"
    const val REQUIRED_SCREEN_OFF_MS = 10 * 60 * 1000L // 10 minutes

    fun startLock(context: Context, prayerName: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LOCKED, true)
            .putString(KEY_PRAYER, prayerName)
            .putInt(KEY_CLICKS, 0)
            .putLong(KEY_SCREEN_OFF_ACCUM_MS, 0L)
            .putLong(KEY_LAST_SCREEN_OFF_TS, 0L)
            .apply()
    }

    fun isLocked(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCKED, false)
    }

    fun getPrayerName(context: Context): String {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PRAYER, "الصلاة") ?: "الصلاة"
    }

    fun onScreenOff(context: Context) {
        if (!isLocked(context)) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_LAST_SCREEN_OFF_TS, System.currentTimeMillis())
            .apply()
    }

    fun onScreenOn(context: Context) {
        if (!isLocked(context)) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastOff = prefs.getLong(KEY_LAST_SCREEN_OFF_TS, 0L)
        if (lastOff > 0L) {
            val delta = (System.currentTimeMillis() - lastOff).coerceAtLeast(0L)
            val total = prefs.getLong(KEY_SCREEN_OFF_ACCUM_MS, 0L) + delta
            prefs.edit()
                .putLong(KEY_SCREEN_OFF_ACCUM_MS, total)
                .putLong(KEY_LAST_SCREEN_OFF_TS, 0L)
                .apply()
        }
    }

    fun getRemainingMs(context: Context): Long {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        var accum = prefs.getLong(KEY_SCREEN_OFF_ACCUM_MS, 0L)
        val lastOff = prefs.getLong(KEY_LAST_SCREEN_OFF_TS, 0L)
        if (lastOff > 0L) {
            accum += (System.currentTimeMillis() - lastOff).coerceAtLeast(0L)
        }
        return (REQUIRED_SCREEN_OFF_MS - accum).coerceAtLeast(0L)
    }

    fun isTenMinutesDone(context: Context): Boolean {
        return getRemainingMs(context) <= 0L
    }

    fun resetTimer(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_SCREEN_OFF_ACCUM_MS, 0L)
            .putLong(KEY_LAST_SCREEN_OFF_TS, 0L)
            .apply()
    }

    fun unlock(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LOCKED, false)
            .putInt(KEY_CLICKS, 0)
            .putLong(KEY_SCREEN_OFF_ACCUM_MS, 0L)
            .putLong(KEY_LAST_SCREEN_OFF_TS, 0L)
            .apply()
    }

    fun nextClickMessage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val count = prefs.getInt(KEY_CLICKS, 0) + 1
        prefs.edit().putInt(KEY_CLICKS, count).apply()
        val prayer = getPrayerName(context)

        return when (count) {
            1 -> "نوض تصلي!"
            2 -> "الصلاة ثقيلة على المنافقين!"
            3 -> "إن العهد الذي بيننا وبينهم الصلاة، فمن تركها فقد كفر"
            4 -> "فويلٌ للمصلين الذين هم عن صلاتهم ساهون"
            5 -> "وا نوووووووض تصلي $prayer!"
            6 -> "أرحنا بها يا بلال! حان وقت $prayer"
            7 -> "أول ما يُحاسب عليه العبد يوم القيامة الصلاة!"
            else -> "وا نوووووووض تصلي $prayer! سد التليفون و سير تصلي!"
        }
    }
}
