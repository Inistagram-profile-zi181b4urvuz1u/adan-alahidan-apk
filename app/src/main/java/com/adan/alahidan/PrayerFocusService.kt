package com.adan.alahidan
import android.app.*
import android.content.*
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
/** Visible, voluntary session; dynamic screen receiver remains alive after audio completes. */
class PrayerFocusService : Service() {
    private val screen=object: BroadcastReceiver() {
        override fun onReceive(c: Context,i: Intent) {
            if(i.action==Intent.ACTION_SCREEN_OFF) PrayerLockManager.onScreenOff(c)
            else PrayerLockManager.onScreenOn(c)
        }
    }
    override fun onCreate() {
        super.onCreate()
        val nm=getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel("focus","الصلاة أولاً",NotificationManager.IMPORTANCE_LOW))
        ContextCompat.registerReceiver(this,screen,IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF);addAction(Intent.ACTION_SCREEN_ON) },ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onStartCommand(i: Intent?,flags: Int,id: Int): Int {
        val stop=PendingIntent.getService(this,55,Intent(this,PrayerFocusService::class.java).setAction("EXIT"),PendingIntent.FLAG_IMMUTABLE)
        val open=PendingIntent.getActivity(this,56,Intent(this,PrayerLockActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        startForeground(102,NotificationCompat.Builder(this,"focus").setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("الصلاة أولاً • ${PrayerLockManager.getPrayerName(this)}")
            .setContentText("يُحسب الوقت عندما تكون الشاشة مطفأة فقط").setContentIntent(open)
            .addAction(0,"إنهاء التركيز / طوارئ",stop).setOngoing(true).build())
        if(i?.action=="EXIT" || !PrayerLockManager.isLocked(this)) { PrayerLockManager.unlock(this);stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        unregisterReceiver(screen);PrayerLockManager.unlock(this);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
    override fun onBind(i: Intent?): IBinder?=null
}
