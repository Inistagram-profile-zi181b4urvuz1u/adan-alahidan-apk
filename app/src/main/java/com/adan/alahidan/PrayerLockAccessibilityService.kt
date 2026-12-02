package com.adan.alahidan
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
class PrayerLockAccessibilityService: AccessibilityService() {
    private var lastTrigger=0L
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if(event?.eventType!=AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || !PrayerLockManager.isLocked(this)) return
        if(!PrayerRepository.prefs(this).getBoolean("focus_enabled",false)) return
        val pkg=event.packageName?.toString() ?: return
        // Do not interfere with emergency calls, permissions, settings, keyboard, or system UI.
        if(pkg==packageName || pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("phone") ||
            pkg.contains("contacts") || pkg.contains("emergency") || pkg.contains("settings") ||
            pkg.contains("systemui") || pkg.contains("permissioncontroller") || pkg.contains("inputmethod")) return
        val now=SystemClock.elapsedRealtime()
        if(now-lastTrigger<3000) return
        lastTrigger=now
        try { startActivity(Intent(this,PrayerLockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("lock_msg",PrayerLockManager.nextClickMessage(this))) } catch (_: Exception) { }
    }
    override fun onInterrupt() { }
}
