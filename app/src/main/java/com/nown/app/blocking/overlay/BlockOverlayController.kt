package com.nown.app.blocking.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Space
import android.widget.TextView
import com.nown.app.R
import com.nown.app.diagnostics.DeviceDiagnostics
import com.nown.app.core.ui.NownPalette
import com.nown.app.core.ui.view.SessionTimeProgressView
import com.nown.app.data.SessionRepository
import com.nown.app.data.StatsRepository

class BlockOverlayController(
    private val service: AccessibilityService,
    private val sessionRepository: SessionRepository,
    private val statsRepository: StatsRepository,
    private val onReturnHome: () -> Unit,
) {
    private val windowManager = service.getSystemService(AccessibilityService.WINDOW_SERVICE) as WindowManager
    private var overlay: View? = null
    private var timerView: SessionTimeProgressView? = null

    var currentBlockedPackage: String? = null
        private set

    val isShowing: Boolean get() = overlay != null

    fun show(blockedPackage: String): Boolean {
        if (!sessionRepository.isActive()) return false
        if (overlay != null && currentBlockedPackage == blockedPackage) {
            updateTimer()
            return true
        }

        hide()
        currentBlockedPackage = blockedPackage

        val appLabel = runCatching {
            val info = service.packageManager.getApplicationInfo(blockedPackage, 0)
            service.packageManager.getApplicationLabel(info).toString()
        }.getOrDefault(service.getString(R.string.default_app_label))

        val root = FrameLayout(service).apply {
            setBackgroundColor(NownPalette.Background.toInt())
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setOnKeyListener { _, keyCode, keyEvent ->
                if (keyCode == KeyEvent.KEYCODE_BACK && keyEvent.action == KeyEvent.ACTION_UP) {
                    onReturnHome()
                    true
                } else {
                    false
                }
            }
        }

        val scroll = ScrollView(service).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val panel = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(22), dp(24), dp(40))
        }

        panel.addView(
            createBrandHeader(),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        panel.addView(space(28))

        panel.addView(
            TextView(service).apply {
                text = service.getString(R.string.app_is_locked, appLabel)
                setTextColor(NownPalette.Ink.toInt())
                textSize = 34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                setLineSpacing(0f, 1.14f)
                gravity = Gravity.CENTER
                includeFontPadding = false
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        panel.addView(space(10))
        panel.addView(
            TextView(service).apply {
                setText(R.string.focus_session_running)
                setTextColor(NownPalette.Muted.toInt())
                textSize = 14f
                gravity = Gravity.CENTER
                includeFontPadding = false
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        panel.addView(space(24))
        timerView = SessionTimeProgressView(service).also { timer ->
            val session = sessionRepository.activeSession()
            timer.bind(
                remainingMillis = sessionRepository.remainingMillis(),
                durationMillis = session?.durationMillis ?: 1L,
            )
            panel.addView(
                timer,
                LinearLayout.LayoutParams(dp(248), dp(248)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                },
            )
        }

        panel.addView(space(24))
        panel.addView(
            TextView(service).apply {
                setText(R.string.nfc_tap_hint)
                setTextColor(NownPalette.Muted.toInt())
                textSize = 14f
                gravity = Gravity.CENTER
                includeFontPadding = false
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                bottomMargin = dp(22)
            },
        )

        panel.addView(
            Button(service).apply {
                setText(R.string.back_to_home)
                isAllCaps = false
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(android.graphics.Color.WHITE)
                stateListAnimator = null
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(12).toFloat()
                    setColor(NownPalette.Orange.toInt())
                }
                setOnClickListener { onReturnHome() }
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56),
            ),
        )

        scroll.addView(
            panel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        root.addView(
            scroll,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.TOP or Gravity.START }

        val added = runCatching {
            windowManager.addView(root, params)
            true
        }.getOrDefault(false)

        if (added) {
            overlay = root
            statsRepository.incrementBlockedAttempt()
            updateTimer()
            DeviceDiagnostics.event("overlay.show", blockedPackage)
            return true
        }

        DeviceDiagnostics.event("overlay.show_failed", blockedPackage)
        currentBlockedPackage = null
        timerView = null
        return false
    }

    fun updateTimer() {
        if (overlay == null) return
        val session = sessionRepository.activeSession()
        timerView?.bind(
            remainingMillis = sessionRepository.remainingMillis(),
            durationMillis = session?.durationMillis ?: 1L,
        )
    }

    fun hide() {
        overlay?.let { view ->
            runCatching {
                windowManager.removeViewImmediate(view)
                DeviceDiagnostics.event("overlay.hide", currentBlockedPackage.orEmpty())
            }.onFailure {
                runCatching {
                    windowManager.removeView(view)
                    DeviceDiagnostics.event("overlay.hide", currentBlockedPackage.orEmpty())
                }.onFailure {
                    DeviceDiagnostics.event("overlay.hide_failed", currentBlockedPackage.orEmpty())
                }
            }
        }
        overlay = null
        timerView = null
        currentBlockedPackage = null
    }

    private fun createBrandHeader(): View = LinearLayout(service).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        addView(
            ImageView(service).apply {
                setImageResource(R.drawable.nown_logo)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
            },
            LinearLayout.LayoutParams(dp(32), dp(32)),
        )
        addView(
            TextView(service).apply {
                setText(R.string.app_name)
                setTextColor(NownPalette.Ink.toInt())
                textSize = 17f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply {
                marginStart = dp(9)
            },
        )
    }

    private fun space(heightDp: Int): View = Space(service).apply {
        layoutParams = LinearLayout.LayoutParams(1, dp(heightDp))
    }

    private fun dp(value: Int): Int = (value * service.resources.displayMetrics.density).toInt()
}
