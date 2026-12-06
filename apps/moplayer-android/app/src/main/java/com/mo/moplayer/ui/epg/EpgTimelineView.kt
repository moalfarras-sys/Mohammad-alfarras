package com.mo.moplayer.ui.epg

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.mo.moplayer.R
import java.text.SimpleDateFormat
import java.util.*

/**
 * Premium EPG Timeline View
 * Shows current time indicator and program schedule
 */
class EpgTimelineView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    // Paint objects
    private val timelinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val currentTimePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    
    // Colors
    private val accentColor = ContextCompat.getColor(context, R.color.liquid_accent_primary)
    private val textSecondary = ContextCompat.getColor(context, R.color.liquid_text_secondary)
    private val divider = ContextCompat.getColor(context, R.color.liquid_divider)
    private var timeLabelTextColor = android.graphics.Color.BLACK
    
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val labelBounds = Rect()
    private val labelGap = resources.displayMetrics.density * 8f
    private val hourLabels = List(24) { hour -> String.format(Locale.ROOT, "%02d:00", hour) }
    private var showCurrentTime = true

    init {
        setupPaints()
    }
    
    private fun setupPaints() {
        // Timeline background
        timelinePaint.color = divider
        timelinePaint.strokeWidth = 2f
        
        // Current time indicator
        currentTimePaint.color = accentColor
        currentTimePaint.strokeWidth = 4f
        
        // Time text
        textPaint.color = textSecondary
        textPaint.textSize = resources.getDimension(R.dimen.liquid_text_caption)
        textPaint.textAlign = Paint.Align.CENTER
        
        // Grid lines
        gridPaint.color = divider
        gridPaint.strokeWidth = 1f
        gridPaint.alpha = 100

        // Label background for current time
        labelBgPaint.color = accentColor
        labelBgPaint.style = Paint.Style.FILL
    }
    
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        
        val width = width.toFloat()
        val height = height.toFloat()
        
        // Draw timeline background
        canvas.drawLine(0f, height / 2, width, height / 2, timelinePaint)
        
        // Draw hour markers and labels
        val hoursInDay = 24
        val hourWidth = width / hoursInDay
        val labelWidth = textPaint.measureText(hourLabels[0])
        val labelEvery = when {
            hourWidth >= labelWidth + labelGap -> 1
            hourWidth * 2 >= labelWidth + labelGap -> 2
            else -> 4
        }

        for (hour in 0 until hoursInDay) {
            val x = hour * hourWidth
            
            // Draw vertical grid line
            canvas.drawLine(x, 0f, x, height, gridPaint)
            
            // Draw hour label
            if (hour % labelEvery == 0) {
                canvas.drawText(hourLabels[hour], x + hourWidth * labelEvery / 2, height - 20f, textPaint)
            }
            
            // Draw 30-minute marker
            val halfX = x + hourWidth / 2
            canvas.drawLine(halfX, height / 2 - 10f, halfX, height / 2 + 10f, gridPaint)
        }
        
        if (!showCurrentTime) return
        val now = Calendar.getInstance()
        val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        val currentTimeX = (minuteOfDay / 1440f) * width
        canvas.drawLine(currentTimeX, 0f, currentTimeX, height, currentTimePaint)
        
        // Draw current time label
        val currentTime = timeFormat.format(now.time)
        textPaint.getTextBounds(currentTime, 0, currentTime.length, labelBounds)
        
        // Background for time label
        val labelHalfWidth = labelBounds.width() / 2f + labelGap
        val labelX = currentTimeX.coerceIn(labelHalfWidth, (width - labelHalfWidth).coerceAtLeast(labelHalfWidth))
        canvas.drawRect(
            labelX - labelHalfWidth,
            10f,
            labelX + labelHalfWidth,
            labelBounds.height() + 20f,
            labelBgPaint
        )
        
        // Time label text
        textPaint.color = timeLabelTextColor
        canvas.drawText(currentTime, labelX, labelBounds.height() + 15f, textPaint)
        textPaint.color = textSecondary // Reset
    }
    
    fun setCurrentTimeVisible(visible: Boolean) {
        if (showCurrentTime == visible) return
        showCurrentTime = visible
        scheduleUpdate()
    }

    fun setAccentColor(color: Int) {
        currentTimePaint.color = color
        labelBgPaint.color = color
        timeLabelTextColor = if (androidx.core.graphics.ColorUtils.calculateLuminance(color) > 0.18)
            android.graphics.Color.BLACK else android.graphics.Color.WHITE
        invalidate()
    }

    private fun scheduleUpdate() {
        removeCallbacks(updateRunnable)
        invalidate()
        if (showCurrentTime && isAttachedToWindow && isShown && windowVisibility == VISIBLE) {
            postDelayed(updateRunnable, 60_000L - System.currentTimeMillis() % 60_000L)
        }
    }

    private val updateRunnable = Runnable { scheduleUpdate() }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (isVisible) scheduleUpdate() else removeCallbacks(updateRunnable)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(updateRunnable)
        super.onDetachedFromWindow()
    }
}
