package com.adan.alahidan
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlin.concurrent.thread
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context,intent: Intent) {
        val pending=goAsync()
        thread {
            try {
                if (intent.action==Intent.ACTION_BOOT_COMPLETED) PrayerLockManager.unlock(context)
                PrayerRepository.scheduleAlarms(context)
            } finally { pending.finish() }
        }
    }
}
