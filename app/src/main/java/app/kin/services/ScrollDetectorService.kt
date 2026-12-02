package app.kin.services

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.savedstate.*
import app.kin.KinApplication
import app.kin.MainActivity
import app.kin.data.CompanionModeOptions
import app.kin.data.UserPreferences
import app.kin.domain.Evolution
import app.kin.domain.ScrollAlert
import app.kin.domain.ScrollSessionTracker
import app.kin.ui.KinTheme
import app.kin.ui.ScrollAlertPanel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.lang.ref.WeakReference

data class ScrollDetectorStatus(
    val connected: Boolean = false,
    val monitoring: Boolean = false,
    val alertVisible: Boolean = false,
    val message: String = "Auto scroll detection is off"
)

/**
 * Offline AccessibilityService that listens strictly to scroll & window-change events
 * (never reading window content) and surfaces a persistent interrupting reminder window
 * when scrolling exceeds the user's chosen duration threshold so they can start a focus timer.
 */
class ScrollDetectorService : AccessibilityService(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val app get() = application as KinApplication
    private lateinit var windows: WindowManager

    private var options = CompanionModeOptions()
    private var prefs by mutableStateOf(UserPreferences())
    private var stage by mutableStateOf(Evolution.EGG)
    private var tracker = ScrollSessionTracker(10 * 60_000L)
    private var sessionEndingPackages: Set<String> = emptySet()
    private var passthroughPackages: Set<String> = emptySet()
    private var ignoredScrollPackages: Set<String> = emptySet()
    private var timerBusy = false
    private var activeBreakBusy = false

    private var activeAlert by mutableStateOf<ScrollAlert?>(null)
    private var activeAppLabel by mutableStateOf("")
    private var root: FrameLayout? = null
    private var attached = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = WeakReference(this)
        savedState.performAttach()
        savedState.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        windows = getSystemService(WindowManager::class.java)
        refreshPackageSets()

        scope.launch {
            app.companionMode.flow.collect { mode ->
                val thresholdChanged = mode.scrollThresholdMinutes != options.scrollThresholdMinutes
                options = mode
                if (thresholdChanged) {
                    tracker.setThresholdMillis(mode.scrollThresholdMinutes * 60_000L)
                }
                if (!mode.scrollDetectionEnabled) {
                    tracker.reset(SystemClock.elapsedRealtime())
                    dismissOverlay()
                }
                updateStatus()
            }
        }
        scope.launch {
            app.preferences.flow.collect { pref ->
                prefs = pref
            }
        }
        scope.launch {
            app.database.dao().companion().collect { stage = Evolution.at(it?.xp ?: 0) }
        }
        scope.launch {
            combine(app.database.dao().activeFocus(), app.database.dao().activeBreak()) { focus, rest ->
                (focus != null) to (rest?.phase in listOf("RUNNING", "PAUSED", "DUE"))
            }.collect { (hasFocus, hasBreak) ->
                timerBusy = hasFocus || hasBreak
                activeBreakBusy = hasBreak
                if (timerBusy) {
                    tracker.reset(SystemClock.elapsedRealtime())
                    dismissOverlay()
                }
                updateStatus()
            }
        }
        scope.launch {
            var wasResumed = KinVisibility.resumed.value
            KinVisibility.resumed.collect { resumed ->
                // Dismiss a real scroll alert only when the user genuinely switches from another
                // app into KIN's Activity — never when KIN's own overlay window attaches, and
                // never when testing the preview popup from inside KIN Settings.
                if (resumed && !wasResumed) {
                    tracker.reset(SystemClock.elapsedRealtime())
                    if (activeAlert?.packageName != "preview") {
                        dismissOverlay()
                    }
                }
                wasResumed = resumed
                updateStatus()
            }
        }
        scope.launch {
            while (isActive) {
                delay(5_000L)
                periodicCheck()
            }
        }
        updateStatus()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        // While the interrupting scroll window is on screen, ignore all incoming accessibility
        // events (including TYPE_WINDOW_STATE_CHANGED emitted by our own overlay window) so the
        // popup stays locked on screen until the user chooses an action.
        if (attached) return
        if (!options.scrollDetectionEnabled || timerBusy || isScreenLocked()) return
        if (KinVisibility.resumed.value || BreakPromptVisibility.visible.value || PipVisibility.visible.value) return

        val pkg = ev.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        val now = SystemClock.elapsedRealtime()
        if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            tracker.onWindowChanged(
                packageName = pkg,
                nowElapsed = now,
                sessionEndingPackages = sessionEndingPackages,
                passthroughPackages = passthroughPackages
            )
        } else if (ev.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            val alert = tracker.onScroll(
                packageName = pkg,
                nowElapsed = now,
                monitorAllApps = options.scrollAllApps,
                selectedApps = options.selectedApps,
                ignoredPackages = ignoredScrollPackages,
                excludedApps = options.scrollExcludedApps
            )
            if (alert != null) {
                showAlert(alert)
            }
        }
    }

    override fun onInterrupt() {
        // Android calls onInterrupt() strictly to halt spoken/audio feedback (e.g. when media
        // focus changes in video feeds). Never reset the scroll session or dismiss the overlay here.
    }

    private fun periodicCheck() {
        if (attached) {
            updateStatus()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!options.scrollDetectionEnabled || timerBusy || isScreenLocked()) {
            tracker.reset(now)
            updateStatus()
            return
        }
        if (KinVisibility.resumed.value || BreakPromptVisibility.visible.value || PipVisibility.visible.value) {
            updateStatus()
            return
        }
        val alert = tracker.checkAlert(now)
        if (alert != null) showAlert(alert)
        updateStatus()
    }

    private fun isScreenLocked(): Boolean =
        getSystemService(KeyguardManager::class.java).isKeyguardLocked ||
            !getSystemService(PowerManager::class.java).isInteractive

    private fun refreshPackageSets() {
        val ending = mutableSetOf(
            "com.android.launcher",
            "com.android.launcher3",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.miui.home",
            "com.transsion.hilauncher",
            "com.transsion.XOSLauncher"
        )
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.let {
                ending += it
            }
        }

        // Note: packageName is treated as passthrough for accessibility window events so KIN's own
        // overlays/toasts never reset active sessions; actual KIN foreground entry is tracked via KinVisibility.resumed.
        val passthrough = mutableSetOf(
            packageName,
            "com.android.systemui",
            "com.android.settings",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.intentresolver",
            "com.google.android.inputmethod.latin",
            "com.samsung.android.honeyboard"
        )
        runCatching {
            val imm = getSystemService(InputMethodManager::class.java)
            imm?.enabledInputMethodList?.forEach { info ->
                info.packageName?.takeIf { it.isNotBlank() }?.let { passthrough += it }
            }
        }

        sessionEndingPackages = ending
        passthroughPackages = passthrough
        ignoredScrollPackages = ending + passthrough
    }

    private fun resolveAppLabel(pkg: String): String = runCatching {
        val info = packageManager.getApplicationInfo(pkg, 0)
        packageManager.getApplicationLabel(info).toString()
    }.getOrDefault("")

    fun triggerPreview() {
        val mins = options.scrollThresholdMinutes
        showAlert(ScrollAlert("preview", mins, 25), previewLabel = "your scrolling feed")
    }

    private fun showAlert(alert: ScrollAlert, previewLabel: String? = null) {
        if (alert.packageName != "preview" && (BreakPromptVisibility.visible.value || PipVisibility.visible.value)) {
            tracker.clearPending()
            return
        }
        activeAlert = alert
        activeAppLabel = previewLabel ?: resolveAppLabel(alert.packageName)
        attachOverlay()
        updateStatus()
    }

    @Suppress("DEPRECATION")
    private fun screenMetrics(): DisplayMetrics =
        DisplayMetrics().also { windows.defaultDisplay.getRealMetrics(it) }

    private fun attachOverlay() {
        val metrics = screenMetrics()
        val maxHeight = (metrics.heightPixels / metrics.density - 96f).coerceAtLeast(240f)

        if (root == null) {
            root = FrameLayout(this).apply {
                isClickable = true
                isFocusable = false
                setViewTreeLifecycleOwner(this@ScrollDetectorService)
                setViewTreeSavedStateRegistryOwner(this@ScrollDetectorService)
                addView(ComposeView(this@ScrollDetectorService).apply {
                    setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
                    setContent {
                        KinTheme(prefs.darkMode) {
                            val alert = activeAlert
                            if (alert != null) {
                                val isPreview = alert.packageName == "preview"
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .pointerInput(Unit) {
                                            // Consume all backdrop touches so the scrolling feed underneath is completely blocked.
                                            awaitEachGesture {
                                                val event = awaitPointerEvent()
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(Modifier.widthIn(max = 344.dp)) {
                                        val canExclude = options.scrollAllApps && !isPreview
                                        ScrollAlertPanel(
                                            companionName = prefs.name,
                                            appLabel = activeAppLabel,
                                            minutes = alert.elapsedMinutes,
                                            stage = stage,
                                            reducedMotion = prefs.reducedMotion,
                                            isPreview = isPreview,
                                            maxHeight = maxHeight,
                                            onSetFocus = {
                                                if (!isPreview) tracker.reset(SystemClock.elapsedRealtime())
                                                dismissOverlay()
                                                openKin("focus", openFocusSetup = true)
                                            },
                                            onGoals = {
                                                if (!isPreview) tracker.reset(SystemClock.elapsedRealtime())
                                                dismissOverlay()
                                                openKin("tasks")
                                            },
                                            onSnooze = {
                                                if (!isPreview) tracker.snooze(SystemClock.elapsedRealtime(), 5)
                                                dismissOverlay()
                                            },
                                            onClosePreview = {
                                                dismissOverlay()
                                            },
                                            onExcludeApp = if (canExclude) {
                                                {
                                                    val pkg = alert.packageName
                                                    tracker.reset(SystemClock.elapsedRealtime())
                                                    dismissOverlay()
                                                    scope.launch { app.companionMode.excludeScrollApp(pkg, true) }
                                                }
                                            } else null
                                        )
                                    }
                                }
                            }
                        }
                    }
                })
            }
        }

        val layout = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        try {
            if (!attached) {
                windows.addView(root, layout)
                attached = true
            } else {
                windows.updateViewLayout(root, layout)
            }
        } catch (_: RuntimeException) {
            attached = false
            val alert = activeAlert
            tracker.fallbackCooldown(SystemClock.elapsedRealtime())
            activeAlert = null
            alert?.let {
                Notifications.show(
                    this,
                    22099,
                    "You've been scrolling for more than ${it.elapsedMinutes} min",
                    "Tap to set a focus timer in KIN.",
                    "focus"
                )
            }
        }
    }

    private fun dismissOverlay() {
        activeAlert = null
        tracker.clearPending()
        if (attached) {
            try { root?.let { windows.removeView(it) } } catch (_: RuntimeException) { }
            attached = false
        }
        updateStatus()
    }

    private fun openKin(route: String, openFocusSetup: Boolean = false) {
        val intent = Intent(this, MainActivity::class.java)
            .putExtra("route", route)
            .putExtra("openFocusSetup", openFocusSetup)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) {
            Notifications.show(
                this,
                22099,
                "Set your focus timer in KIN",
                "Tap to open KIN and start focusing.",
                route
            )
        }
    }

    private fun updateStatus() {
        val active = options.scrollDetectionEnabled && !timerBusy
        status.value = ScrollDetectorStatus(
            connected = true,
            monitoring = active,
            alertVisible = attached,
            message = when {
                attached -> "Scroll interruption window is showing"
                !options.scrollDetectionEnabled -> "Accessibility connected · scroll alerts paused"
                activeBreakBusy -> "Planned scrolling break active · auto alerts resting"
                timerBusy -> "Focus timer active · scroll detection resting"
                options.scrollAllApps -> {
                    val excludedNote = if (options.scrollExcludedApps.isNotEmpty()) " (${options.scrollExcludedApps.size} excluded)" else ""
                    "Active · interrupts after ${options.scrollThresholdMinutes} min$excludedNote"
                }
                options.selectedApps.isEmpty() -> "Choose apps below or turn on Detect across all apps"
                else -> "Active · ${options.selectedApps.size} apps · ${options.scrollThresholdMinutes} min limit"
            }
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val preservedAlert = activeAlert
        val preservedLabel = activeAppLabel
        if (attached) {
            try { root?.let { windows.removeView(it) } } catch (_: RuntimeException) { }
            attached = false
            root = null
            if (preservedAlert != null) {
                activeAlert = preservedAlert
                activeAppLabel = preservedLabel
                attachOverlay()
            }
        }
    }

    override fun onDestroy() {
        dismissOverlay()
        scope.cancel()
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        root = null
        if (instance?.get() === this) instance = null
        status.value = ScrollDetectorStatus()
        super.onDestroy()
    }

    companion object {
        val status = MutableStateFlow(ScrollDetectorStatus())
        private var instance: WeakReference<ScrollDetectorService>? = null

        fun settingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

        fun isEnabled(context: Context): Boolean {
            if (status.value.connected) return true
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val expected = ComponentName(context, ScrollDetectorService::class.java).flattenToString()
            val shortExpected = ComponentName(context, ScrollDetectorService::class.java).flattenToShortString()
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) || it.equals(shortExpected, ignoreCase = true) }
        }

        fun preview(): Boolean {
            val service = instance?.get() ?: return false
            service.triggerPreview()
            return true
        }
    }
}
