package app.kin.services

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.ActivityNotFoundException
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.*
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import android.widget.FrameLayout
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.*
import androidx.savedstate.*
import app.kin.KinApplication
import app.kin.MainActivity
import app.kin.R
import app.kin.data.*
import app.kin.domain.*
import app.kin.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.time.LocalTime

data class FloatingStatus(val running: Boolean = false, val visible: Boolean = false,
                          val message: String = "Floating companion is off")

class FloatingCompanionService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as KinApplication
    private lateinit var windows: WindowManager
    private var windowContext: Context? = null
    private var root: FrameLayout? = null
    private var attached = false
    private var activated = false
    private var positionLoaded = false
    private var retryAfter = 0L
    private var windowError: String? = null
    private var pausedUntil = 0L
    private var nextUsagePoll = 0L
    private var options = CompanionModeOptions()
    private var plannedBreak = false
    private var prefs by mutableStateOf(UserPreferences())
    private var stage by mutableStateOf(Evolution.EGG)
    private var expanded by mutableStateOf(false)
    private var bubble by mutableStateOf("A little company, at your pace.")
    private var tracker = UsageSessionTracker(30 * 60_000L)
    private lateinit var poller: UsagePoller
    // Window offsets are physical screen coordinates; START would invert dragging in RTL.
    @android.annotation.SuppressLint("RtlHardcoded")
    private val layout = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.LEFT }

    override fun onCreate() {
        super.onCreate()
        savedState.performAttach(); savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windows = getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            windowContext = runCatching {
                val dm = getSystemService(DisplayManager::class.java)
                createDisplayContext(dm.getDisplay(Display.DEFAULT_DISPLAY))
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }.getOrNull()
        }
        poller = UsagePoller(this, tracker)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            STOP -> { stopSelf(); return START_NOT_STICKY }
            PAUSE -> {
                if (!activated) { stopSelf(); return START_NOT_STICKY }
                pausedUntil = SystemClock.elapsedRealtime() + 15 * 60_000L
                poller.reset(); expanded = false; hide()
                status.value = FloatingStatus(true, false, "Paused for 15 minutes")
                return START_STICKY
            }
        }
        if (!Settings.canDrawOverlays(this)) {
            status.value = FloatingStatus(message = "Overlay permission is off. Core features still work.")
            stopSelf(); return START_NOT_STICKY
        }
        if (!activated) {
            try { startForeground(NOTIFICATION_ID, notification()) }
            catch (_: RuntimeException) {
                status.value = FloatingStatus(message = "Android could not start floating mode. Open KIN and try again.")
                stopSelf(); return START_NOT_STICKY
            }
            activated = true
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            scope.launch {
                try {
                    combine(app.companionMode.flow, app.preferences.flow, PipVisibility.visible, BreakPromptVisibility.visible,
                        combine(app.database.dao().activeBreak(), app.database.dao().activeFocus()) { rest, focus ->
                            rest?.phase in listOf("RUNNING", "PAUSED", "DUE") || focus != null }) { mode, preference, _, _, timer -> Triple(mode, preference, timer) }
                        .collect { (mode, preference, timer) ->
                            plannedBreak = timer
                            val changed = mode.monitorUsage != options.monitorUsage ||
                                mode.selectedApps != options.selectedApps || mode.thresholdMinutes != options.thresholdMinutes
                            options = mode; prefs = preference
                            if (!positionLoaded) {
                                layout.x = mode.x
                                layout.y = mode.y
                                positionLoaded = true
                            }
                            if (changed) { tracker = UsageSessionTracker(mode.thresholdMinutes * 60_000L); poller = UsagePoller(this@FloatingCompanionService, tracker); nextUsagePoll = 0 }
                            tick()
                        }
                } catch (_: java.io.IOException) {
                    status.value = FloatingStatus(message = "Could not read preferences. Floating mode stopped.")
                    stopSelf()
                }
            }
            scope.launch { app.database.dao().companion().collect { stage = Evolution.at(it?.xp ?: 0) } }
            scope.launch {
                ScrollDetectorService.status
                    .map { it.alertVisible }
                    .distinctUntilChanged()
                    .collect { tick() }
            }
            scope.launch { while (isActive) { delay(1_500L); tick() } }
        } else {
            runCatching { startForeground(NOTIFICATION_ID, notification()) }
            pausedUntil = 0; tick()
        }
        return START_STICKY
    }

    private fun createView() {
        root = FrameLayout(this).apply {
            setViewTreeLifecycleOwner(this@FloatingCompanionService)
            setViewTreeSavedStateRegistryOwner(this@FloatingCompanionService)
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> constrainPosition() }
            addView(ComposeView(this@FloatingCompanionService).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
                setContent {
                    KinTheme(prefs.darkMode) {
                        FloatingCompanionPanel(prefs.name, stage, prefs.reducedMotion, expanded, bubble,
                            onToggle = { expanded = !expanded; root?.post { constrainPosition() } },
                            onDrag = { dx, dy -> layout.x += dx; layout.y += dy; constrainPosition() },
                            onDragEnd = { scope.launch { app.companionMode.position(layout.x, layout.y) } },
                            onBreak = { acknowledge(10, "Rest is part of the journey.") },
                            onScrolling = { acknowledge(5, "No judgment. I'm here when you're ready.") },
                            onGoals = { openGoals() }, onStop = { stopSelf() })
                    }
                }
            })
        }
    }

    private fun tick() {
        if (!activated) return
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        val paused = SystemClock.elapsedRealtime() < pausedUntil
        val quiet = ReminderPolicy.isQuiet(LocalTime.now().hour, prefs.quietStart, prefs.quietEnd)
        val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
            !getSystemService(PowerManager::class.java).isInteractive
        val pip = PipVisibility.visible.value
        val breakPrompt = BreakPromptVisibility.visible.value
        val scrollAlert = ScrollDetectorService.status.value.alertVisible
        if (paused || quiet || locked || pip || breakPrompt || plannedBreak || scrollAlert) {
            poller.reset(); nextUsagePoll = 0; expanded = false; hide()
            status.value = FloatingStatus(true, false, when { paused -> "Paused for 15 minutes"; plannedBreak -> "Timer companion is active · floating companion resting"; quiet -> "Quiet hours · companion resting";
                pip -> "Picture-in-Picture is visible · floating companion resting";
                scrollAlert -> "Scroll check-in window is showing";
                breakPrompt -> "Break reminder is visible · floating companion resting"; else -> "Resting while your screen is locked or off" })
            return
        }
        if (attached && root?.isAttachedToWindow != true) {
            try { root?.let { windows.removeViewImmediate(it) } } catch (_: RuntimeException) { }
            attached = false
            root = null
        }
        if (!attached) show()
        if (!attached) {
            status.value = FloatingStatus(true, false, windowError ?: "Floating companion is reconnecting…")
            return
        }
        val granted = UsageAccess.granted(this)
        status.value = FloatingStatus(true, true, when {
            plannedBreak -> "Floating companion is on · planned break timer controls reminders"
            !options.monitorUsage -> "Floating companion is on · usage reminders off"
            !granted -> "Floating companion is on · usage access is off"
            options.selectedApps.isEmpty() -> "Floating companion is on · choose apps for reminders"
            else -> "Floating companion is on · local app-time reminders active"
        })
        if (!plannedBreak && options.monitorUsage && granted && options.selectedApps.isNotEmpty()) {
            if (SystemClock.elapsedRealtime() < nextUsagePoll) return
            nextUsagePoll = SystemClock.elapsedRealtime() + 14_000L
            try {
                val triggeredPkg = poller.poll(options.selectedApps)
                if (triggeredPkg != null) {
                    val label = runCatching {
                        packageManager.getApplicationLabel(packageManager.getApplicationInfo(triggeredPkg, 0)).toString()
                    }.getOrDefault("")
                    val prefix = if (label.isNotBlank()) "You've spent over ${options.thresholdMinutes} min in $label."
                        else "You've been in this app for over ${options.thresholdMinutes} min."
                    bubble = "$prefix Still taking a break, or ready for a small step?"
                    expanded = true
                    root?.post { constrainPosition() }
                }
            } catch (_: RuntimeException) {
                poller.reset()
                status.value = FloatingStatus(true, true, "Floating companion is on · app-time monitoring unavailable")
            }
        } else { poller.reset(); nextUsagePoll = 0 }
    }

    private fun acknowledge(minutes: Int, message: String) {
        tracker.takeBreak(SystemClock.elapsedRealtime(), minutes)
        bubble = message; expanded = false
        root?.post { constrainPosition() }
    }
    private fun openGoals() {
        acknowledge(10, "One tiny step is enough.")
        try {
            startActivity(Intent(this, MainActivity::class.java).putExtra("route", "tasks")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
        } catch (_: ActivityNotFoundException) { bubble = "Open KIN to return to your goals." }
    }
    @Suppress("DEPRECATION")
    private fun screen(): DisplayMetrics {
        val dm = DisplayMetrics()
        dm.setTo(resources.displayMetrics)
        if (Build.VERSION.SDK_INT >= 30) {
            runCatching {
                val wm = (windowContext?.getSystemService(WindowManager::class.java) ?: windows).currentWindowMetrics
                val insets = wm.windowInsets.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
                )
                dm.widthPixels = (wm.bounds.width() - insets.left - insets.right).coerceAtLeast(1)
                dm.heightPixels = (wm.bounds.height() - insets.top - insets.bottom).coerceAtLeast(1)
            }.onFailure {
                windows.defaultDisplay.getMetrics(dm)
            }
        } else {
            windows.defaultDisplay.getMetrics(dm)
        }
        return dm
    }
    private fun show() {
        if (SystemClock.elapsedRealtime() < retryAfter) return
        if (root == null) createView()
        val view = root ?: return
        val metrics = screen()
        val margin = (32 * metrics.density).toInt()
        layout.x = layout.x.coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
        layout.y = layout.y.coerceIn(margin, (metrics.heightPixels - view.height - margin).coerceAtLeast(margin))
        try {
            windows.addView(view, layout)
            attached = true
            windowError = null
            view.post { constrainPosition() }
        } catch (_: RuntimeException) {
            hide()
            retryAfter = SystemClock.elapsedRealtime() + 1_500L
            windowError = "Android hid the floating companion · retrying"
        }
    }
    private fun hide() {
        if (attached) {
            try { root?.let { windows.removeView(it) } }
            catch (_: IllegalArgumentException) { /* Android already removed it. */ }
            catch (_: RuntimeException) { /* Ignore transient removal failures while reconnecting. */ }
            attached = false
        }
        root = null
    }
    private fun constrainPosition() {
        if (!attached) return
        val view = root ?: return
        if (view.isAttachedToWindow != true) return
        val metrics = screen()
        val margin = (32 * metrics.density).toInt()
        layout.x = layout.x.coerceIn(0, (metrics.widthPixels - view.width).coerceAtLeast(0))
        layout.y = layout.y.coerceIn(margin, (metrics.heightPixels - view.height - margin).coerceAtLeast(margin))
        try {
            windows.updateViewLayout(view, layout)
        } catch (_: RuntimeException) {
            hide()
            retryAfter = SystemClock.elapsedRealtime() + 1_500L
            windowError = "Android hid the floating companion · retrying"
        }
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(
            "kin_floating", "Floating companion controls", NotificationManager.IMPORTANCE_LOW).apply { setSound(null, null) })
        fun action(action: String, code: Int) = PendingIntent.getService(this, code,
            Intent(this, FloatingCompanionService::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val open = PendingIntent.getActivity(this, 50, Intent(this, MainActivity::class.java)
            .setAction("app.kin.OPEN_FLOATING_CONTROLS").putExtra("route", "more"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(this, "kin_floating").setSmallIcon(R.drawable.ic_kin_notification)
            .setContentTitle("KIN is keeping you company").setContentText("Tap to open KIN. Pause or stop anytime.")
            .setContentIntent(open).setOngoing(true).setSilent(true)
            .addAction(0, "Pause 15 min", action(PAUSE, 51)).addAction(0, "Stop", action(STOP, 52)).build()
    }

    override fun onDestroy() {
        hide(); scope.cancel()
        if (activated) { registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE); registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP) }
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        root = null
        if (status.value.running) status.value = FloatingStatus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        root?.post { constrainPosition() }
    }
    override fun onBind(intent: Intent?) = null

    companion object {
        private const val NOTIFICATION_ID = 21002
        private const val STOP = "app.kin.FLOAT_STOP"
        private const val PAUSE = "app.kin.FLOAT_PAUSE"
        val status = MutableStateFlow(FloatingStatus())
        fun start(context: Context): Boolean {
            if (!Settings.canDrawOverlays(context)) {
                status.value = FloatingStatus(message = "Allow display over other apps before starting floating mode.")
                return false
            }
            val intent = Intent(context, FloatingCompanionService::class.java)
            if (status.value.running) {
                try { context.startService(intent); return true } catch (_: RuntimeException) { }
            }
            return try { ContextCompat.startForegroundService(context, intent); true }
            catch (_: RuntimeException) {
                status.value = FloatingStatus(message = "Android could not start floating mode. Keep KIN open and try again."); false
            }
        }
        fun stop(context: Context) {
            val service = Intent(context, FloatingCompanionService::class.java)
            context.stopService(service)
        }
    }
}
