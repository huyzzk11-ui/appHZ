package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

class OverlayService : Service() {

    companion object {
        const val EXTRA_GAME_PACKAGE = "extra_game_package"
        const val EXTRA_GAME_NAME = "extra_game_name"
        const val ACTION_STOP_AND_RESTORE = "com.example.ACTION_STOP_AND_RESTORE"

        private const val CHANNEL_ID = "vortex_boost_overlay_channel"
        private const val NOTIFICATION_ID = 4041
        private const val TELEMETRY_INTERVAL_MS = 1500L

        fun start(context: Context, gamePackage: String, gameName: String) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, OverlayService::class.java).apply {
                putExtra(EXTRA_GAME_PACKAGE, gamePackage)
                putExtra(EXTRA_GAME_NAME, gameName)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var telemetryJob: Job? = null

    private lateinit var windowManager: WindowManager
    private lateinit var shizukuHelper: ShizukuHelper
    private lateinit var gameRepository: GameRepository
    private lateinit var boostManager: BoostManager
    private lateinit var touchManager: TouchManager

    private var rootContainer: FrameLayout? = null
    private var collapsedBubble: LinearLayout? = null
    private var expandedPanel: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var bubbleFpsText: TextView? = null
    private var panelTitleText: TextView? = null
    private var panelFpsValue: TextView? = null
    private var panelTempValue: TextView? = null
    private var panelStatusText: TextView? = null
    private var reboostButton: TextView? = null

    private var activeGamePackage: String = ""
    private var activeGameName: String = "Game Session"
    private var isExpanded = false

    private var lastGfxTotalFrames: Long = -1L
    private var lastGfxSampleTimeNs: Long = 0L

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        shizukuHelper = ShizukuHelper(applicationContext).apply { registerListeners() }
        gameRepository = GameRepository(applicationContext)
        boostManager = BoostManager(applicationContext, shizukuHelper, gameRepository)
        touchManager = TouchManager(shizukuHelper, gameRepository)

        createNotificationChannel()
        startForegroundWithNotification()
        setupOverlayWindow()
        startTelemetryLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_AND_RESTORE) {
            exitGameAndRestore()
            return START_NOT_STICKY
        }

        val pkg = intent?.getStringExtra(EXTRA_GAME_PACKAGE)
        val name = intent?.getStringExtra(EXTRA_GAME_NAME)
        if (!pkg.isNullOrBlank()) {
            activeGamePackage = pkg
            lastGfxTotalFrames = -1L
            lastGfxSampleTimeNs = 0L
        }
        if (!name.isNullOrBlank()) {
            activeGameName = name
            panelTitleText?.text = activeGameName
        }

        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        telemetryJob?.cancel()
        serviceScope.cancel()
        runCatching {
            rootContainer?.let { windowManager.removeView(it) }
        }
        rootContainer = null
        shizukuHelper.unregisterListeners()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_channel_description)
                setShowBadge(false)
            }
            manager?.createNotificationChannel(channel)
        }
    }

    private fun startForegroundWithNotification() {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, OverlayService::class.java).apply {
                action = ACTION_STOP_AND_RESTORE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(0, "Restore & Exit", stopIntent)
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

    private fun setupOverlayWindow() {
        if (!Settings.canDrawOverlays(this)) return

        val container = FrameLayout(this)
        val bubble = buildCollapsedBubble()
        val panel = buildExpandedPanel().apply { visibility = View.GONE }

        container.addView(bubble)
        container.addView(panel)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16)
            y = dp(140)
        }

        attachDragAndTap(container, params)

        rootContainer = container
        collapsedBubble = bubble
        expandedPanel = panel
        layoutParams = params

        runCatching {
            windowManager.addView(container, params)
        }
    }

    private fun buildCollapsedBubble(): LinearLayout {
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(24).toFloat()
            setColor(Color.parseColor("#E60B0F17"))
            setStroke(dp(1.5f), Color.parseColor("#00F0FF"))
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(8), dp(14), dp(8))

            val bolt = TextView(context).apply {
                text = "⚡"
                textSize = 14f
                setTextColor(Color.parseColor("#A3FF12"))
            }

            val fpsLabel = TextView(context).apply {
                text = "-- FPS"
                textSize = 12f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#00F0FF"))
                setPadding(dp(6), 0, 0, 0)
            }
            bubbleFpsText = fpsLabel

            addView(bolt)
            addView(fpsLabel)
        }
    }

    private fun buildExpandedPanel(): LinearLayout {
        val panelBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#F20B0F17"))
            setStroke(dp(1.5f), Color.parseColor("#00F0FF"))
        }

        val metricBg = { strokeHex: String ->
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#121824"))
                setStroke(dp(1f), Color.parseColor(strokeHex))
            }
        }

        val buttonBg = { fillHex: String, strokeHex: String ->
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(fillHex))
                setStroke(dp(1f), Color.parseColor(strokeHex))
            }
        }

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = panelBg
            elevation = dp(12).toFloat()
            setPadding(dp(14), dp(12), dp(14), dp(14))
            minimumWidth = dp(236)

            // Header row (tap to collapse)
            val headerRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, 0, 0, dp(10))
                setOnClickListener { toggleExpanded(false) }
            }

            val titleTv = TextView(context).apply {
                text = activeGameName
                textSize = 14f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                setTextColor(Color.parseColor("#F1F5F9"))
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            panelTitleText = titleTv

            val collapseChip = TextView(context).apply {
                text = "✕"
                textSize = 13f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(dp(10), dp(4), dp(4), dp(4))
                setOnClickListener { toggleExpanded(false) }
            }

            headerRow.addView(titleTv)
            headerRow.addView(collapseChip)
            addView(headerRow)

            // Telemetry row: FPS + Battery Temp
            val metricsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    bottomMargin = dp(10)
                }
            }

            val fpsBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = metricBg("#1A2233")
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
                addView(TextView(context).apply {
                    text = "LIVE FPS"
                    textSize = 9f
                    typeface = Typeface.MONOSPACE
                    setTextColor(Color.parseColor("#94A3B8"))
                })
                val fpsVal = TextView(context).apply {
                    text = "--"
                    textSize = 17f
                    typeface = Typeface.MONOSPACE
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor("#A3FF12"))
                }
                panelFpsValue = fpsVal
                addView(fpsVal)
            }

            val tempBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                background = metricBg("#1A2233")
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(6)
                }
                addView(TextView(context).apply {
                    text = "BATTERY"
                    textSize = 9f
                    typeface = Typeface.MONOSPACE
                    setTextColor(Color.parseColor("#94A3B8"))
                })
                val tempVal = TextView(context).apply {
                    text = "--°C"
                    textSize = 17f
                    typeface = Typeface.MONOSPACE
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(Color.parseColor("#00F0FF"))
                }
                panelTempValue = tempVal
                addView(tempVal)
            }

            metricsRow.addView(fpsBox)
            metricsRow.addView(tempBox)
            addView(metricsRow)

            val statusTv = TextView(context).apply {
                text = "Tap header to collapse"
                textSize = 11f
                setTextColor(Color.parseColor("#94A3B8"))
                setPadding(0, 0, 0, dp(10))
            }
            panelStatusText = statusTv
            addView(statusTv)

            // Action buttons row
            val actionsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }

            val reboostBtn = TextView(context).apply {
                text = "⚡ Re-Boost"
                textSize = 12f
                gravity = Gravity.CENTER
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextColor(Color.parseColor("#0B0F17"))
                background = buttonBg("#00F0FF", "#00F0FF")
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(6)
                }
                setOnClickListener { triggerReBoost() }
            }
            reboostButton = reboostBtn

            val exitBtn = TextView(context).apply {
                text = "Exit Game"
                textSize = 12f
                gravity = Gravity.CENTER
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextColor(Color.parseColor("#FF3B5C"))
                background = buttonBg("#3E101C", "#FF3B5C")
                setPadding(dp(10), dp(10), dp(10), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(6)
                }
                setOnClickListener { exitGameAndRestore() }
            }

            actionsRow.addView(reboostBtn)
            actionsRow.addView(exitBtn)
            addView(actionsRow)
        }
    }

    private fun attachDragAndTap(target: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        runCatching { windowManager.updateViewLayout(target, params) }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleExpanded(!isExpanded)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        isExpanded = expand
        collapsedBubble?.visibility = if (expand) View.GONE else View.VISIBLE
        expandedPanel?.visibility = if (expand) View.VISIBLE else View.GONE
        rootContainer?.let { container ->
            layoutParams?.let { params ->
                runCatching { windowManager.updateViewLayout(container, params) }
            }
        }
    }

    private fun startTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = serviceScope.launch {
            while (isActive) {
                val tempCelsius = readBatteryTemperatureCelsius()
                val fps = readLiveFpsFromDumpsys()

                val fpsDisplay = if (fps > 0) "$fps FPS" else "-- FPS"
                val fpsNumeric = if (fps > 0) "$fps" else "--"
                val tempDisplay = String.format("%.1f°C", tempCelsius)

                bubbleFpsText?.text = fpsDisplay
                panelFpsValue?.text = fpsNumeric
                panelTempValue?.text = tempDisplay
                panelTempValue?.setTextColor(
                    when {
                        tempCelsius >= 43f -> Color.parseColor("#FF3B5C")
                        tempCelsius >= 39f -> Color.parseColor("#F59E0B")
                        else -> Color.parseColor("#00F0FF")
                    }
                )

                delay(TELEMETRY_INTERVAL_MS)
            }
        }
    }

    private fun readBatteryTemperatureCelsius(): Float {
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        return tenths / 10f
    }

    private suspend fun readLiveFpsFromDumpsys(): Int = withContext(Dispatchers.IO) {
        if (!shizukuHelper.isReady()) return@withContext -1

        // Primary: SurfaceFlinger --latency timestamps
        val sfResult = shizukuHelper.runShellCommand("dumpsys SurfaceFlinger --latency")
        if (sfResult.success && sfResult.output.isNotBlank()) {
            val parsedSfFps = parseSurfaceFlingerLatency(sfResult.output)
            if (parsedSfFps > 0) return@withContext parsedSfFps
        }

        // Secondary: gfxinfo total frames delta for active game package
        if (activeGamePackage.isNotBlank()) {
            val gfxResult = shizukuHelper.runShellCommand("dumpsys gfxinfo $activeGamePackage")
            if (gfxResult.success && gfxResult.output.isNotBlank()) {
                val parsedGfx = parseGfxInfoFps(gfxResult.output)
                if (parsedGfx > 0) return@withContext parsedGfx
            }
        }

        -1
    }

    private fun parseSurfaceFlingerLatency(output: String): Int {
        val lines = output.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size <= 2) return -1

        val timestamps = mutableListOf<Long>()
        for (i in 1 until lines.size) {
            val cols = lines[i].split(Regex("\\s+"))
            if (cols.size >= 2) {
                val presentNs = cols[1].toLongOrNull() ?: continue
                if (presentNs > 0L && presentNs != Long.MAX_VALUE) {
                    timestamps.add(presentNs)
                }
            }
        }
        if (timestamps.size < 2) return -1

        val latest = timestamps.last()
        val oneSecondAgo = latest - 1_000_000_000L
        val recentFrames = timestamps.count { it >= oneSecondAgo }
        return if (recentFrames > 1) recentFrames.coerceAtMost(240) else -1
    }

    private fun parseGfxInfoFps(output: String): Int {
        val match = Regex("Total frames rendered:\\s*(\\d+)").find(output) ?: return -1
        val totalFrames = match.groupValues[1].toLongOrNull() ?: return -1
        val nowNs = System.nanoTime()

        val fps = if (lastGfxTotalFrames >= 0L && lastGfxSampleTimeNs > 0L && nowNs > lastGfxSampleTimeNs) {
            val deltaFrames = totalFrames - lastGfxTotalFrames
            val deltaSeconds = (nowNs - lastGfxSampleTimeNs) / 1_000_000_000.0
            if (deltaFrames >= 0 && deltaSeconds > 0.2) {
                (deltaFrames / deltaSeconds).roundToInt().coerceIn(0, 240)
            } else {
                -1
            }
        } else {
            -1
        }

        lastGfxTotalFrames = totalFrames
        lastGfxSampleTimeNs = nowNs
        return fps
    }

    private fun triggerReBoost() {
        reboostButton?.isEnabled = false
        panelStatusText?.text = "Re-boosting..."
        serviceScope.launch {
            val targetPkg = activeGamePackage.ifBlank {
                gameRepository.getBoostBackup().activeGamePackage.orEmpty()
            }
            val result = boostManager.applyBoost(targetPkg)
            panelStatusText?.text = result.message
            reboostButton?.isEnabled = true
        }
    }

    private fun exitGameAndRestore() {
        panelStatusText?.text = "Restoring settings..."
        serviceScope.launch {
            boostManager.restoreBoost()
            touchManager.restoreSavedSettings()
            val launchSelf = Intent(applicationContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            runCatching { startActivity(launchSelf) }
            stopSelf()
        }
    }

    private fun dp(value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            resources.displayMetrics
        ).roundToInt()
    }

    private fun dp(value: Int): Int = dp(value.toFloat())
}
