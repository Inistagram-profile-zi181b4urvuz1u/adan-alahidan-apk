package com.adan.alahidan

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class PrayerLockAccessibilityService : AccessibilityService() {

    private var lastTriggerMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!PrayerLockManager.isLocked(this)) return

        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val now = System.currentTimeMillis()
        if (now - lastTriggerMs < 3000L) return
        lastTriggerMs = now

        val msg = PrayerLockManager.nextClickMessage(this)
        val lockIntent = Intent(this, PrayerLockActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("lock_msg", msg)
        }
        startActivity(lockIntent)
    }

    override fun onInterrupt() {}
}
