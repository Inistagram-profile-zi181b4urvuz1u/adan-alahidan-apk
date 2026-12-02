package com.adan.alahidan
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.concurrent.thread
class AdhanReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val key=intent.getStringExtra("prayer_key") ?: return
        if (!PrayerRepository.isPrayerEnabled(context,key)) return
        val name=intent.getStringExtra("prayer_name") ?: "الصلاة"
        if (intent.getBooleanExtra("pre",false)) {
            if (Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) {
                val nm=context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel("reminders","قبل الأذان",NotificationManager.IMPORTANCE_DEFAULT))
                nm.notify(900,NotificationCompat.Builder(context,"reminders").setSmallIcon(R.drawable.ic_notification).setContentTitle("اقترب أذان $name").setContentText("باقي 10 دقائق على التنبيه").setAutoCancel(true).build())
            }
        } else {
            try { ContextCompat.startForegroundService(context,Intent(context,AdhanService::class.java).putExtra("prayer_name",name)) } catch (_: Exception) { }
        }
        val pending=goAsync()
        thread { try { PrayerRepository.scheduleAlarms(context) } finally { pending.finish() } }
    }
}
