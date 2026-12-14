package com.mirac.zikirmatik.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.mirac.zikirmatik.MainActivity
import com.mirac.zikirmatik.R
import com.mirac.zikirmatik.data.ZikirAppState
import com.mirac.zikirmatik.data.ZikirStateManager
import com.mirac.zikirmatik.ui.HapticHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Persistent edge-docked floating counter sidebar ("Yan Sayaç") that renders over
 * other apps (such as Instagram) and stays synchronized in real time with [ZikirStateManager].
 */
class FloatingSidebarService : Service() {

    private var windowManager: WindowManager? = null
    private var rootView: View? = null
    private var params: WindowManager.LayoutParams? = null

    private lateinit var stateManager: ZikirStateManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var isCollapsed = false
    private var lastCountTapMs = 0L
    private var lastAppOpenMs = 0L
    private lateinit var expandedBox: LinearLayout
    private lateinit var collapsedBox: LinearLayout
    private lateinit var zikirTitleView: TextView
    private lateinit var countView: TextView
    private lateinit var miniCountView: TextView

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        stateManager = ZikirStateManager.getInstance(applicationContext)

        startForegroundSafely()

        if (!Settings.canDrawOverlays(this)) {
            stateManager.setSidebarRunning(false)
            stopSelf()
            return
        }

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val dm = resources.displayMetrics
        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (dm.widthPixels - dp(72)).coerceAtLeast(0)
            y = dp(180)
        }
        params = layoutParams

        val view = buildOverlayView()
        rootView = view
        try {
            windowManager?.addView(view, layoutParams)
        } catch (_: Exception) {
            stateManager.setSidebarRunning(false)
            stopSelf()
            return
        }

        stateManager.setSidebarRunning(true)

        serviceScope.launch {
            stateManager.state.collect { appState ->
                bindState(appState)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val p = params ?: return
        val rv = rootView ?: return
        val dm = resources.displayMetrics
        val viewW = if (rv.width > 0) rv.width else dp(if (isCollapsed) 44 else 68)
        val maxX = (dm.widthPixels - viewW - dp(4)).coerceAtLeast(0)
        val maxY = (dm.heightPixels - dp(100)).coerceAtLeast(dp(24))
        val snapRight = (p.x + viewW / 2) > (dm.widthPixels / 2)
        p.x = if (snapRight) maxX else dp(4).coerceAtMost(maxX)
        p.y = p.y.coerceIn(dp(24), maxY)
        try {
            windowManager?.updateViewLayout(rv, p)
        } catch (_: Exception) {
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::stateManager.isInitialized) {
            stateManager.setSidebarRunning(false)
        }
        serviceScope.cancel()
        rootView?.let {
            try {
                windowManager?.removeView(it)
            } catch (_: Exception) {
            }
        }
        rootView = null
    }

    private fun startForegroundSafely() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Zikirmatik Yan Sayaç",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Diğer uygulamaların üzerinde kayan zikir sayacı"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingSidebarService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_tasbih)
            .setContentTitle("Zikirmatik Yan Sayaç Açık")
            .setContentText("Diğer uygulamalar üzerinde sayabilirsiniz")
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Kapat", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildOverlayView(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        expandedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundedBg(
                fillColor = Color.parseColor("#EB0A221C"),
                radius = dp(22).toFloat(),
                strokeColor = Color.parseColor("#6628B88D")
            )
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(68), LinearLayout.LayoutParams.WRAP_CONTENT)
        }

        // Top controls: Collapse (—) and Close (✕)
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        }

        val collapseBtn = TextView(this).apply {
            text = "—"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#A2BEB5"))
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#183D32"), dp(8).toFloat(), Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(22))
            setOnClickListener { toggleCollapse() }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#FF7B7B"))
            gravity = Gravity.CENTER
            background = roundedBg(Color.parseColor("#2A1A1E"), dp(8).toFloat(), Color.TRANSPARENT)
            layoutParams = LinearLayout.LayoutParams(dp(26), dp(22)).apply {
                marginStart = dp(4)
            }
            setOnClickListener { stopSelf() }
        }

        topRow.addView(collapseBtn)
        topRow.addView(closeBtn)
        expandedBox.addView(topRow)

        // Active zikir short label
        zikirTitleView = TextView(this).apply {
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E7C267"))
            gravity = Gravity.CENTER
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        }
        expandedBox.addView(zikirTitleView)

        // Live counter readout (double/triple-tap or long-press opens full Zikirmatik app; single-tap stays in current app)
        countView = TextView(this).apply {
            text = "0"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3F8F6"))
            gravity = Gravity.CENTER
            isSingleLine = true
            background = roundedBg(
                fillColor = Color.parseColor("#142F27"),
                radius = dp(12).toFloat(),
                strokeColor = Color.parseColor("#3328B88D")
            )
            setPadding(dp(2), dp(6), dp(2), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
            setOnClickListener {
                val now = SystemClock.elapsedRealtime()
                if (now - lastAppOpenMs < 600L) return@setOnClickListener
                if (now - lastCountTapMs <= 420L) {
                    lastCountTapMs = 0L
                    openMainApp()
                } else {
                    lastCountTapMs = now
                }
            }
            setOnLongClickListener {
                openMainApp()
                true
            }
        }
        expandedBox.addView(countView)

        // Big +1 increment button
        val plusBtn = TextView(this).apply {
            text = "+"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#042219"))
            gravity = Gravity.CENTER
            background = roundedBg(
                fillColor = Color.parseColor("#28B88D"),
                radius = dp(16).toFloat(),
                strokeColor = Color.TRANSPARENT
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { topMargin = dp(6) }
            setOnClickListener {
                val hitTarget = stateManager.increment(1)
                val vib = stateManager.state.value.vibrationEnabled
                if (hitTarget) {
                    HapticHelper.targetReached(this@FloatingSidebarService, vib)
                } else {
                    HapticHelper.tick(this@FloatingSidebarService, vib)
                }
            }
        }
        expandedBox.addView(plusBtn)

        // -1 decrement button
        val minusBtn = TextView(this).apply {
            text = "−"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3F8F6"))
            gravity = Gravity.CENTER
            background = roundedBg(
                fillColor = Color.parseColor("#17382F"),
                radius = dp(14).toFloat(),
                strokeColor = Color.parseColor("#66E7C267")
            )
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            ).apply { topMargin = dp(5) }
            setOnClickListener {
                if (stateManager.decrement(1)) {
                    HapticHelper.lightTap(
                        this@FloatingSidebarService,
                        stateManager.state.value.vibrationEnabled
                    )
                }
            }
        }
        expandedBox.addView(minusBtn)

        // Collapsed mini edge tab
        collapsedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            background = roundedBg(
                fillColor = Color.parseColor("#EB0A221C"),
                radius = dp(18).toFloat(),
                strokeColor = Color.parseColor("#8828B88D")
            )
            setPadding(dp(4), dp(6), dp(4), dp(6))
            layoutParams = LinearLayout.LayoutParams(dp(44), LinearLayout.LayoutParams.WRAP_CONTENT)
            setOnClickListener { toggleCollapse() }
        }

        val iconView = TextView(this).apply {
            text = "📿"
            textSize = 14f
            gravity = Gravity.CENTER
        }
        miniCountView = TextView(this).apply {
            text = "0"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F3F8F6"))
            gravity = Gravity.CENTER
            isSingleLine = true
            ellipsize = TextUtils.TruncateAt.END
        }
        collapsedBox.addView(iconView)
        collapsedBox.addView(miniCountView)

        attachDragListener(expandedBox)
        attachDragListener(zikirTitleView)
        attachDragListener(countView)
        attachDragListener(collapsedBox)

        root.addView(expandedBox)
        root.addView(collapsedBox)
        return root
    }

    private fun bindState(appState: ZikirAppState) {
        val active = appState.activeItem
        val title = active.title.trim().ifEmpty { "Zikir" }
        val count = active.count

        zikirTitleView.text = title
        countView.text = count.toString()
        countView.textSize = when {
            count >= 1_000_000 -> 11f
            count >= 10_000 -> 13.5f
            else -> 17f
        }
        miniCountView.text = count.toString()
    }

    private fun toggleCollapse() {
        isCollapsed = !isCollapsed
        if (isCollapsed) {
            expandedBox.visibility = View.GONE
            collapsedBox.visibility = View.VISIBLE
        } else {
            expandedBox.visibility = View.VISIBLE
            collapsedBox.visibility = View.GONE
        }
        val p = params ?: return
        val rv = rootView ?: return
        val dm = resources.displayMetrics
        val targetW = dp(if (isCollapsed) 44 else 68)
        val snapRight = (p.x + rv.width / 2) > (dm.widthPixels / 2)
        p.x = if (snapRight) (dm.widthPixels - targetW - dp(4)).coerceAtLeast(0) else dp(4)
        try {
            windowManager?.updateViewLayout(rv, p)
        } catch (_: Exception) {
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(target: View) {
        var initX = 0
        var initY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false
        val slopPx = dp(6)

        target.setOnTouchListener { v, event ->
            val p = params ?: return@setOnTouchListener false
            val rv = rootView ?: return@setOnTouchListener false
            val dm = resources.displayMetrics
            val viewW = if (rv.width > 0) rv.width else dp(if (isCollapsed) 44 else 68)
            val maxX = (dm.widthPixels - viewW).coerceAtLeast(0)
            val maxY = (dm.heightPixels - dp(100)).coerceAtLeast(dp(24))

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initX = p.x
                    initY = p.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    !(v.isClickable || v.isLongClickable)
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (moved || kotlin.math.abs(dx) > slopPx || kotlin.math.abs(dy) > slopPx) {
                        if (!moved) {
                            moved = true
                            v.cancelLongPress()
                        }
                        p.x = (initX + dx).coerceIn(0, maxX)
                        p.y = (initY + dy).coerceIn(dp(24), maxY)
                        try {
                            windowManager?.updateViewLayout(rv, p)
                        } catch (_: Exception) {
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        v.cancelLongPress()
                        val centerX = p.x + (viewW / 2)
                        p.x = if (centerX > dm.widthPixels / 2) {
                            (dm.widthPixels - viewW - dp(4)).coerceAtLeast(0)
                        } else {
                            dp(4).coerceAtMost(maxX)
                        }
                        try {
                            windowManager?.updateViewLayout(rv, p)
                        } catch (_: Exception) {
                        }
                        true
                    } else {
                        !(v.isClickable || v.isLongClickable)
                    }
                }
                else -> false
            }
        }
    }

    private fun openMainApp() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastAppOpenMs < 600L) return
        lastAppOpenMs = now
        val openIntent = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
        }
        startActivity(openIntent)
    }

    private fun roundedBg(fillColor: Int, radius: Float, strokeColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(fillColor)
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    companion object {
        const val ACTION_STOP = "com.mirac.zikirmatik.action.STOP_SIDEBAR"
        private const val CHANNEL_ID = "zikirmatik_sidebar_channel"
        private const val NOTIFICATION_ID = 1001
    }
}
