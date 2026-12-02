package com.adan.alahidan
import android.app.*
import android.content.Context
import android.content.Intent
import android.media.*
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

class AdhanService : Service() {
    private var player: MediaPlayer?=null
    private var previousVolume=-1
    private var request: AudioFocusRequest?=null
    private val focusListener=AudioManager.OnAudioFocusChangeListener { change ->
        if(change==AudioManager.AUDIOFOCUS_LOSS || change==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) stopSelf()
    }
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        if(intent?.action=="STOP_ADHAN" || intent==null) { stopSelf(); return START_NOT_STICKY }
        val name=intent.getStringExtra("prayer_name") ?: "الصلاة"
        val nm=getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if(Build.VERSION.SDK_INT>=26) nm.createNotificationChannel(NotificationChannel("adhan_alarm_v2","الأذان",NotificationManager.IMPORTANCE_HIGH).apply {
            description="تنبيه الأذان؛ الصوت عبر قناة المنبه";setSound(null,null);lockscreenVisibility=Notification.VISIBILITY_PUBLIC
        })
        val stop=PendingIntent.getService(this,1,Intent(this,AdhanService::class.java).setAction("STOP_ADHAN"),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val open=PendingIntent.getActivity(this,2,Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n=NotificationCompat.Builder(this,"adhan_alarm_v2").setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("حان موعد أذان $name").setContentText("بصوت الشيخ محمد اللحيدان")
            .setCategory(NotificationCompat.CATEGORY_ALARM).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(open).setFullScreenIntent(open,true).setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MAX).addAction(0,"إيقاف الأذان",stop).build()
        startForeground(101,n)
        if(player!=null) return START_NOT_STICKY
        val am=getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        try {
            val focus=if(Build.VERSION.SDK_INT>=26) {
                val r=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE).setAudioAttributes(attrs).setOnAudioFocusChangeListener(focusListener).build()
                request=r;am.requestAudioFocus(r)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(focusListener,AudioManager.STREAM_ALARM,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            }
            if(focus!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED) { stopSelf();return START_NOT_STICKY }
            previousVolume=am.getStreamVolume(AudioManager.STREAM_ALARM)
            PrayerRepository.prefs(this).edit().putInt("restore_alarm_volume",previousVolume).apply()
            try { am.setStreamVolume(AudioManager.STREAM_ALARM,(am.getStreamMaxVolume(AudioManager.STREAM_ALARM)*0.5).roundToInt().coerceAtLeast(1),0) } catch (_: SecurityException) { }
            player=MediaPlayer().apply {
                setAudioAttributes(attrs)
                resources.openRawResourceFd(R.raw.adhan_luhaidan).use { setDataSource(it.fileDescriptor,it.startOffset,it.length) }
                setWakeMode(this@AdhanService,android.os.PowerManager.PARTIAL_WAKE_LOCK)
                setOnCompletionListener { stopSelf() }
                setOnErrorListener { _,_,_ -> stopSelf();true }
                setOnPreparedListener { it.start() }
                prepareAsync()
            }
            if(PrayerRepository.prefs(this).getBoolean("focus_enabled",false)) {
                PrayerLockManager.startLock(this,name)
                ContextCompat.startForegroundService(this,Intent(this,PrayerFocusService::class.java))
            }
        } catch (_: Exception) { stopSelf() }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        player?.release();player=null
        val am=getSystemService(Context.AUDIO_SERVICE) as AudioManager
        try {
            if(Build.VERSION.SDK_INT>=26) request?.let { am.abandonAudioFocusRequest(it) }
            else { @Suppress("DEPRECATION") am.abandonAudioFocus(focusListener) }
            if(previousVolume>=0) am.setStreamVolume(AudioManager.STREAM_ALARM,previousVolume,0)
            PrayerRepository.prefs(this).edit().remove("restore_alarm_volume").apply()
        } catch (_: Exception) { }
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder?=null
}
