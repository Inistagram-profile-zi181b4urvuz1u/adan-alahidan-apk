package com.adan.alahidan

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class PrayerLockActivity : AppCompatActivity() {

    private val bgColor = Color.parseColor("#F5EFE0")
    private val cardColor = Color.parseColor("#FFFBF0")
    private val borderColor = Color.parseColor("#E3D8BC")
    private val greenColor = Color.parseColor("#17382C")
    private val goldColor = Color.parseColor("#E8C46E")
    private val mutedColor = Color.parseColor("#6B6451")

    private lateinit var msgTv: TextView
    private lateinit var timerTv: TextView
    private lateinit var statusTv: TextView
    private lateinit var questionBox: LinearLayout
    private val handler = Handler(Looper.getMainLooper())

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> PrayerLockManager.onScreenOff(context)
                Intent.ACTION_SCREEN_ON -> {
                    PrayerLockManager.onScreenOn(context)
                    refreshUI()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_RTL
        window.statusBarColor = greenColor

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        registerReceiver(screenReceiver, filter)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bgColor)
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(cardColor)
                cornerRadius = dp(24).toFloat()
                setStroke(3, borderColor)
            }
            setPadding(dp(22), dp(28), dp(22), dp(28))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val titleTv = TextView(this).apply {
            text = "🕌 حان وقت صلاة ${PrayerLockManager.getPrayerName(this@PrayerLockActivity)}"
            setTextColor(greenColor)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        msgTv = TextView(this).apply {
            text = intent.getStringExtra("lock_msg") ?: PrayerLockManager.nextClickMessage(this@PrayerLockActivity)
            setTextColor(Color.parseColor("#B91C1C"))
            textSize = 19f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(16))
        }

        timerTv = TextView(this).apply {
            text = "10:00"
            setTextColor(greenColor)
            textSize = 36f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        statusTv = TextView(this).apply {
            text = "سد التليفون وحطو باش يبدا العد التنازلي (10 دقائق)"
            setTextColor(mutedColor)
            textSize = 13f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(18))
        }

        questionBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
        }

        val qTv = TextView(this).apply {
            text = "واش صليتي؟"
            setTextColor(greenColor)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(14))
        }

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val yesBtn = Button(this).apply {
            text = "آه، صليت"
            setTextColor(Color.WHITE)
            setBackgroundColor(greenColor)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { showSwearDialog() }
        }

        val noBtn = Button(this).apply {
            text = "لا، باقي"
            setTextColor(greenColor)
            setBackgroundColor(goldColor)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                PrayerLockManager.resetTimer(this@PrayerLockActivity)
                msgTv.text = "سير توضأ وصلي دابا! التليفون غيبقى مبلكي"
                refreshUI()
            }
        }

        btnRow.addView(yesBtn)
        btnRow.addView(noBtn)
        questionBox.addView(qTv)
        questionBox.addView(btnRow)

        card.addView(titleTv)
        card.addView(msgTv)
        card.addView(timerTv)
        card.addView(statusTv)
        card.addView(questionBox)
        root.addView(card)
        setContentView(root)

        handler.post(object : Runnable {
            override fun run() {
                refreshUI()
                handler.postDelayed(this, 1000)
            }
        })
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        msgTv.text = intent?.getStringExtra("lock_msg") ?: PrayerLockManager.nextClickMessage(this)
        refreshUI()
    }

    private fun refreshUI() {
        if (!PrayerLockManager.isLocked(this)) {
            finish()
            return
        }
        val remMs = PrayerLockManager.getRemainingMs(this)
        val totalSec = (remMs / 1000).toInt()
        val m = totalSec / 60
        val s = totalSec % 60
        timerTv.text = String.format("%02d:%02d", m, s)

        if (remMs <= 0L) {
            questionBox.visibility = View.VISIBLE
            statusTv.text = "انتهت 10 دقائق"
        } else {
            questionBox.visibility = View.GONE
            statusTv.text = "سد التليفون وحطو باش يبدا العد التنازلي (10 دقائق)"
        }
    }

    private fun showSwearDialog() {
        val prayer = PrayerLockManager.getPrayerName(this)
        AlertDialog.Builder(this)
            .setTitle("احلف بالله")
            .setMessage("واش كتحلف بالله أنك صليتي $prayer دابا؟")
            .setPositiveButton("والله العظيم صليت") { _, _ ->
                PrayerLockManager.unlock(this)
                finish()
            }
            .setNegativeButton("رجوع", null)
            .show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Block back button while locked
        msgTv.text = PrayerLockManager.nextClickMessage(this)
    }

    override fun onDestroy() {
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()
}
