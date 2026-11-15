package com.nown.app.core.ui.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.nown.app.R
import com.nown.app.core.ui.NownPalette
import com.nown.app.core.util.formatDuration

/**
 * One timer/progress component shared by the Compose active-session screen and the
 * native Accessibility overlay. Keeping the rendering here prevents visual drift.
 */
class SessionTimeProgressView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) :
    FrameLayout(context, attrs) {
    private val ringView = RingView(context)
    private val timeView = TextView(context).apply {
        gravity = Gravity.CENTER
        setTextColor(NownPalette.Ink.toInt())
        textSize = 36f
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        includeFontPadding = false
    }
    private val labelView = TextView(context).apply {
        gravity = Gravity.CENTER
        setTextColor(NownPalette.Muted.toInt())
        textSize = 12f
        includeFontPadding = false
        setText(R.string.remaining_label)
    }

    init {
        addView(
            ringView,
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
        addView(
            LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                addView(
                    timeView,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ),
                )
                addView(
                    labelView,
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply {
                        topMargin = dp(3)
                    },
                )
            },
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT),
        )
    }

    fun bind(remainingMillis: Long, durationMillis: Long) {
        val safeDuration = durationMillis.coerceAtLeast(1L)
        timeView.text = formatDuration(remainingMillis)
        ringView.progress = (remainingMillis.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
        contentDescription = context.getString(R.string.remaining_time_accessibility_fmt, timeView.text)
        ringView.invalidate()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private class RingView(context: Context) : View(context) {
        var progress: Float = 1f
        private val bounds = RectF()
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NownPalette.Border.toInt()
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 9f
            strokeCap = Paint.Cap.ROUND
        }
        private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NownPalette.Success.toInt()
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 9f
            strokeCap = Paint.Cap.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val inset = trackPaint.strokeWidth / 2f + 1f
            bounds.set(inset, inset, width - inset, height - inset)
            canvas.drawArc(bounds, -90f, 360f, false, trackPaint)
            canvas.drawArc(bounds, -90f, 360f * progress.coerceIn(0f, 1f), false, progressPaint)
        }
    }
}
