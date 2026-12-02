package com.adan.alahidan
import android.content.Intent
import android.graphics.Color
import android.os.*
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale
class PrayerLockActivity: AppCompatActivity() {
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var message: TextView
    private lateinit var timer: TextView
    private lateinit var question: LinearLayout
    private val tick=object: Runnable {
        override fun run() {
            if(!PrayerLockManager.isLocked(this@PrayerLockActivity)) { finish();return }
            val seconds=(PrayerLockManager.getRemainingMs(this@PrayerLockActivity)+999)/1000
            timer.text=String.format(Locale.US,"%02d:%02d",seconds/60,seconds%60)
            question.visibility=if(seconds==0L) View.VISIBLE else View.GONE
            handler.postDelayed(this,1000)
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection=View.LAYOUT_DIRECTION_RTL
        val root=LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(32,48,32,48)
            setBackgroundColor(Color.parseColor("#F5EFE0"))
        }
        fun label(text: String,size: Float)=TextView(this).apply { this.text=text;textSize=size;gravity=Gravity.CENTER;setTextColor(Color.parseColor("#17382C"));setPadding(12,16,12,16) }
        root.addView(label("۞   الصلاة أولاً",28f))
        root.addView(label("حان وقت ${PrayerLockManager.getPrayerName(this)}",20f))
        message=label(intent.getStringExtra("lock_msg") ?: "نوض تصلي!",25f);root.addView(message)
        timer=label("10:00",54f).apply { layoutDirection=View.LAYOUT_DIRECTION_LTR };root.addView(timer)
        root.addView(label("أطفئ الشاشة وخذ وقتك للصلاة.\nالعد يتوقف عندما تضيء الشاشة.",16f))
        question=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL;visibility=View.GONE }
        question.addView(label("واش صليتي؟",25f))
        question.addView(Button(this).apply {
            text="آه، صليت";setOnClickListener {
                AlertDialog.Builder(this@PrayerLockActivity).setTitle("تأكيد الصلاة")
                    .setMessage("احلف بالله أنك صليتي ${PrayerLockManager.getPrayerName(this@PrayerLockActivity)}")
                    .setPositiveButton("والله صليت") { _,_ -> exitFocus() }.setNegativeButton("رجوع",null).show()
            }
        })
        question.addView(Button(this).apply { text="لا، باقي";setOnClickListener { PrayerLockManager.resetTimer(this@PrayerLockActivity) } })
        root.addView(question)
        root.addView(Button(this).apply { text="إنهاء التركيز / طوارئ";setOnClickListener { exitFocus() } })
        root.addView(Button(this).apply { text="إيقاف صوت الأذان";setOnClickListener { stopService(Intent(this@PrayerLockActivity,AdhanService::class.java)) } })
        setContentView(ScrollView(this).apply { addView(root) })
    }
    override fun onNewIntent(intent: Intent?) { super.onNewIntent(intent);message.text=intent?.getStringExtra("lock_msg") ?: "نوض تصلي!" }
    override fun onResume() { super.onResume();handler.post(tick) }
    override fun onPause() { handler.removeCallbacks(tick);super.onPause() }
    private fun exitFocus() { PrayerLockManager.unlock(this);stopService(Intent(this,PrayerFocusService::class.java));finish() }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { exitFocus() }
}
