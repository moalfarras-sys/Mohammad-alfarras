package com.mo.moplayer.ui.widgets

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.mo.moplayer.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * HTC Sense-style Mechanical 3D Flip Clock Widget.
 */
class FlipClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private val tvHour1: SplitFlapDigitView
    private val tvHour2: SplitFlapDigitView
    private val tvMinute1: SplitFlapDigitView
    private val tvMinute2: SplitFlapDigitView
    private val tvColon: TextView
    private val tvAmPm: TextView
    private val tvDate: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false
    private var use24Hour = true
    private var reduceMotion = false
    private var colonVisible = true

    private var lastHour1 = ""
    private var lastHour2 = ""
    private var lastMinute1 = ""
    private var lastMinute2 = ""

    init {
        LayoutInflater.from(context).inflate(R.layout.widget_flip_clock, this, true)

        tvHour1 = findViewById(R.id.tvHour1)
        tvHour2 = findViewById(R.id.tvHour2)
        tvMinute1 = findViewById(R.id.tvMinute1)
        tvMinute2 = findViewById(R.id.tvMinute2)
        tvColon = findViewById(R.id.tvColon)
        tvAmPm = findViewById(R.id.tvClockAmPm)
        tvDate = findViewById(R.id.tvClockDate)

        updateTime(animate = false)
    }

    fun start() {
        if (!isRunning) {
            isRunning = true
            handler.post(updateRunnable)
        }
    }

    fun stop() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
    }

    fun setUse24HourFormat(use24Hour: Boolean) {
        this.use24Hour = use24Hour
        updateTime(animate = false)
    }

    fun setReduceMotion(enabled: Boolean) {
        this.reduceMotion = enabled
        listOf(tvHour1, tvHour2, tvMinute1, tvMinute2).forEach { it.setReduceMotion(enabled) }
    }

    private val updateRunnable = object : Runnable {
        override fun run() {
            updateTime(animate = true)
            blinkColon()
            if (isRunning) {
                handler.postDelayed(this, 1000L)
            }
        }
    }

    private fun updateTime(animate: Boolean) {
        val calendar = Calendar.getInstance()
        val hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        val displayHour = if (use24Hour) {
            hour24
        } else {
            val h = calendar.get(Calendar.HOUR)
            if (h == 0) 12 else h
        }
        val minute = calendar.get(Calendar.MINUTE)

        val hourStr = String.format(Locale.ROOT, "%02d", displayHour)
        val minuteStr = String.format(Locale.ROOT, "%02d", minute)

        val hour1 = hourStr[0].toString()
        val hour2 = hourStr[1].toString()
        val minute1 = minuteStr[0].toString()
        val minute2 = minuteStr[1].toString()

        if (hour1 != lastHour1) {
            tvHour1.setDigit(hour1, animate = animate && lastHour1.isNotEmpty())
            lastHour1 = hour1
        }
        if (hour2 != lastHour2) {
            tvHour2.setDigit(hour2, animate = animate && lastHour2.isNotEmpty())
            lastHour2 = hour2
        }
        if (minute1 != lastMinute1) {
            tvMinute1.setDigit(minute1, animate = animate && lastMinute1.isNotEmpty())
            lastMinute1 = minute1
        }
        if (minute2 != lastMinute2) {
            tvMinute2.setDigit(minute2, animate = animate && lastMinute2.isNotEmpty())
            lastMinute2 = minute2
        }

        if (use24Hour) {
            tvAmPm.visibility = View.GONE
        } else {
            tvAmPm.visibility = View.VISIBLE
            tvAmPm.text = if (hour24 < 12) "AM" else "PM"
        }
        tvDate.text = SimpleDateFormat("EEE dd", Locale.getDefault()).format(calendar.time)
            .uppercase(Locale.getDefault())
    }

    private fun blinkColon() {
        if (reduceMotion) {
            tvColon.alpha = 1f
            return
        }
        colonVisible = !colonVisible
        tvColon.alpha = if (colonVisible) 1f else 0.35f
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        start()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        stop()
    }
}
