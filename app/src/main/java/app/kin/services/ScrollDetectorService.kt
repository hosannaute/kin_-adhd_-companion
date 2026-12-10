package app.kin.services

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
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
import app.kin.data.BreakSession
import app.kin.data.CompanionModeOptions
import app.kin.data.FocusSession
import app.kin.data.UserPreferences
import app.kin.data.isFocusBreak
import app.kin.domain.AlertPolicy
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.domain.FocusScrollGuardTracker
import app.kin.domain.ScrollAlert
import app.kin.domain.ScrollSessionTracker
import app.kin.ui.BreakPromptPanel
import app.kin.ui.KinTheme
import app.kin.ui.ScrollAlertKind
import app.kin.ui.ScrollAlertPanel
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import java.lang.ref.WeakReference
import java.time.LocalTime

data class ScrollDetectorStatus(
    val connected: Boolean = false,
    val monitoring: Boolean = false,
    val alertVisible: Boolean = false,
    val message: String = "Auto scroll detection is off"
)

/**
 * Offline AccessibilityService that listens strictly to scroll & window-change events
 * (never reading window content) during Focus mode and surfaces a persistent interrupting
 * Focus Scroll Guard window when distracting scrolling is detected.
 * Automatically pauses during timed scrolling breaks and deactivates when focus ends.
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
    private val focusGuard = FocusScrollGuardTracker()
    private val pausedBreakGuard = FocusScrollGuardTracker()
    private var sessionEndingPackages: Set<String> = emptySet()
    private var passthroughPackages: Set<String> = emptySet()
    private var ignoredScrollPackages: Set<String> = emptySet()
    private var activeFocusSession by mutableStateOf<FocusSession?>(null)
    private var activeBreakSession by mutableStateOf<BreakSession?>(null)
    private var activeFocusBreakCount by mutableIntStateOf(0)
    private var pausedFocusRemForBreak by mutableStateOf<Long?>(null)
    private var activeErrorMessage by mutableStateOf<String?>(null)

    private var activeAlert by mutableStateOf<ScrollAlert?>(null)
    private var activeAlertKind by mutableStateOf(ScrollAlertKind.IDLE)
    private var activeAppLabel by mutableStateOf("")
    private var root: FrameLayout? = null
    private var attached = false

    private fun timerModalHandlesDue(): Boolean =
        BreakPromptVisibility.modalVisible.value ||
            (Settings.canDrawOverlays(this) && BreakTimerService.status.value.running)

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
                    val now = SystemClock.elapsedRealtime()
                    tracker.reset(now)
                    focusGuard.reset(now)
                    pausedBreakGuard.reset(now)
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
            BreakPromptVisibility.modalVisible.collect { modal ->
                if (modal && activeAlert?.packageName !in listOf("preview", "preview_focus")) {
                    dismissOverlay()
                }
            }
        }
        scope.launch {
            combine(app.database.dao().activeFocus(), app.database.dao().activeBreak()) { focus, rest ->
                focus?.takeIf { !it.ended } to rest?.takeIf { it.phase in listOf("RUNNING", "PAUSED", "DUE") }
            }.collect { (focus, rest) ->
                val now = SystemClock.elapsedRealtime()
                activeFocusSession = focus
                activeBreakSession = rest
                focusGuard.bindSession(focus?.id, now)
                pausedBreakGuard.bindSession(rest?.id, now)
                pausedFocusRemForBreak = rest?.focusSessionId?.let { app.database.dao().session(it)?.remainingMillis }
                activeFocusBreakCount = if (focus != null) app.database.dao().focusBreakCount(focus.id) else 0

                when {
                    rest?.phase == "RUNNING" -> {
                        tracker.resetAll(now)
                        focusGuard.reset(now)
                        pausedBreakGuard.reset(now)
                        if (activeAlert?.packageName !in listOf("preview", "preview_focus")) {
                            dismissOverlay()
                        }
                    }
                    rest?.phase == "DUE" && rest.isFocusBreak() -> {
                        tracker.resetAll(now)
                        focusGuard.reset(now)
                        pausedBreakGuard.reset(now)
                        val inKinWithoutPip = KinVisibility.resumed.value && !PipVisibility.visible.value
                        if (timerModalHandlesDue() || inKinWithoutPip) {
                            if (activeAlert?.packageName !in listOf("preview", "preview_focus")) {
                                dismissOverlay()
                            }
                        } else if (!attached && options.scrollDetectionEnabled && !isScreenLocked()) {
                            showAlert(
                                ScrollAlert(packageName, (rest.durationMillis / 60_000L).toInt().coerceAtLeast(1), 1),
                                ScrollAlertKind.BREAK_DUE
                            )
                        }
                    }
                    rest?.phase == "PAUSED" && rest.isFocusBreak() -> {
                        tracker.resetAll(now)
                        focusGuard.reset(now)
                        if (activeAlertKind != ScrollAlertKind.BREAK_PAUSED &&
                            activeAlert?.packageName !in listOf("preview", "preview_focus")
                        ) {
                            dismissOverlay()
                        }
                    }
                    focus != null && rest == null -> {
                        tracker.resetAll(now)
                        pausedBreakGuard.reset(now)
                        if (attached && activeAlertKind == ScrollAlertKind.FOCUS_PAUSED && focus.running) {
                            activeAlertKind = ScrollAlertKind.FOCUS_ACTIVE
                        }
                        if (activeAlertKind !in listOf(ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED) &&
                            activeAlert?.packageName !in listOf("preview", "preview_focus")
                        ) {
                            dismissOverlay()
                        }
                    }
                    else -> {
                        // Focus mode is off (idle, completed, or standalone break): deactivate scroll detection.
                        tracker.resetAll(now)
                        focusGuard.reset(now)
                        pausedBreakGuard.reset(now)
                        if (activeAlert?.packageName !in listOf("preview", "preview_focus")) {
                            dismissOverlay()
                        }
                    }
                }
                updateStatus()
            }
        }
        scope.launch {
            var wasResumed = KinVisibility.resumed.value
            KinVisibility.resumed.collect { resumed ->
                if (resumed && !wasResumed) {
                    val now = SystemClock.elapsedRealtime()
                    tracker.reset(now)
                    focusGuard.reset(now)
                    pausedBreakGuard.reset(now)
                    if (activeAlert?.packageName !in listOf("preview", "preview_focus")) {
                        dismissOverlay()
                    }
                }
                wasResumed = resumed
                updateStatus()
            }
        }
        scope.launch {
            while (isActive) {
                delay(4_000L)
                periodicCheck()
            }
        }
        updateStatus()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val ev = event ?: return
        if (attached) return
        if (!options.scrollDetectionEnabled || isScreenLocked()) return
        if (BreakPromptVisibility.modalVisible.value) return

        val rest = activeBreakSession
        val focus = activeFocusSession
        if (rest?.phase == "RUNNING") return

        val inKinWithoutPip = KinVisibility.resumed.value && !PipVisibility.visible.value
        val pkg = ev.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        val now = SystemClock.elapsedRealtime()

        when {
            rest?.phase == "DUE" && rest.isFocusBreak() -> {
                if (inKinWithoutPip || timerModalHandlesDue()) return
                if (ev.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED && pkg !in ignoredScrollPackages) {
                    showAlert(
                        ScrollAlert(pkg, (rest.durationMillis / 60_000L).toInt().coerceAtLeast(1), 1),
                        ScrollAlertKind.BREAK_DUE
                    )
                }
            }
            rest?.phase == "PAUSED" && rest.isFocusBreak() -> {
                if (inKinWithoutPip) return
                if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    pausedBreakGuard.onWindowChanged(pkg, now, sessionEndingPackages, passthroughPackages)
                } else if (ev.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    val excluded = if (options.scrollAllApps) options.scrollExcludedApps else emptySet()
                    val alert = pausedBreakGuard.onScroll(
                        packageName = pkg,
                        nowElapsed = now,
                        ignoredPackages = ignoredScrollPackages + excluded,
                        monitorAllApps = options.scrollAllApps,
                        selectedApps = options.selectedApps
                    )
                    if (alert != null) showAlert(alert, ScrollAlertKind.BREAK_PAUSED)
                }
            }
            focus != null && rest == null -> {
                if (inKinWithoutPip) return
                if (ev.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
                    focusGuard.onWindowChanged(pkg, now, sessionEndingPackages, passthroughPackages)
                } else if (ev.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
                    val excluded = if (options.scrollAllApps) options.scrollExcludedApps else emptySet()
                    val alert = focusGuard.onScroll(
                        packageName = pkg,
                        nowElapsed = now,
                        ignoredPackages = ignoredScrollPackages + excluded,
                        monitorAllApps = options.scrollAllApps,
                        selectedApps = options.selectedApps
                    )
                    if (alert != null) {
                        val kind = if (focus.running) ScrollAlertKind.FOCUS_ACTIVE else ScrollAlertKind.FOCUS_PAUSED
                        showAlert(alert, kind)
                    }
                }
            }
            else -> return
        }
    }

    override fun onInterrupt() {
        // Android calls onInterrupt() strictly to halt spoken/audio feedback. Never reset state here.
    }

    private fun periodicCheck() {
        if (attached) {
            updateStatus()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (!options.scrollDetectionEnabled || isScreenLocked()) {
            tracker.reset(now)
            focusGuard.reset(now)
            pausedBreakGuard.reset(now)
            updateStatus()
            return
        }
        if (BreakPromptVisibility.modalVisible.value) {
            updateStatus()
            return
        }
        val rest = activeBreakSession
        val focus = activeFocusSession
        if (rest?.phase == "RUNNING") {
            if (app.breaks.remaining(rest) == 0L) {
                scope.launch {
                    app.breaks.refresh(rest.id)?.takeIf { it.phase == "DUE" }?.let { BreakNotifications.due(app, it) }
                }
            }
            updateStatus()
            return
        }
        val inKinWithoutPip = KinVisibility.resumed.value && !PipVisibility.visible.value
        if (rest?.phase == "DUE" && rest.isFocusBreak()) {
            if (!inKinWithoutPip && !timerModalHandlesDue()) {
                showAlert(
                    ScrollAlert(packageName, (rest.durationMillis / 60_000L).toInt().coerceAtLeast(1), 1),
                    ScrollAlertKind.BREAK_DUE
                )
            }
            updateStatus()
            return
        }
        when {
            rest?.phase == "PAUSED" && rest.isFocusBreak() -> {
                if (!inKinWithoutPip) {
                    pausedBreakGuard.checkAlert(now)?.let { showAlert(it, ScrollAlertKind.BREAK_PAUSED) }
                }
            }
            focus != null && rest == null -> {
                if (!focus.running && app.repository.pauseRemaining(focus) == 0L) {
                    scope.launch { app.repository.refreshFocus(focus.id) }
                }
                if (!inKinWithoutPip) {
                    focusGuard.checkAlert(now)?.let {
                        val kind = if (focus.running) ScrollAlertKind.FOCUS_ACTIVE else ScrollAlertKind.FOCUS_PAUSED
                        showAlert(it, kind)
                    }
                }
            }
            else -> {
                tracker.resetAll(now)
                focusGuard.reset(now)
                pausedBreakGuard.reset(now)
            }
        }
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
        triggerFocusGuardPreview()
    }

    fun triggerFocusGuardPreview() {
        showAlert(ScrollAlert("preview_focus", 0, 4, 15), ScrollAlertKind.FOCUS_ACTIVE, previewLabel = "your social feed")
    }

    private fun nudgeHaptic() {
        if (AlertPolicy.silent(prefs.alertMode, LocalTime.now().hour, prefs.quietStart, prefs.quietEnd)) return
        runCatching {
            val effect = VibrationEffect.createOneShot(90L, VibrationEffect.DEFAULT_AMPLITUDE)
            if (Build.VERSION.SDK_INT >= 31) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator?.vibrate(effect)
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)?.vibrate(effect)
            }
        }
    }

    private fun showAlert(alert: ScrollAlert, kind: ScrollAlertKind, previewLabel: String? = null) {
        val isPreview = alert.packageName in listOf("preview", "preview_focus")
        if (!isPreview && (BreakPromptVisibility.modalVisible.value || (kind == ScrollAlertKind.BREAK_DUE && timerModalHandlesDue()))) {
            tracker.clearPending()
            focusGuard.clearPending()
            pausedBreakGuard.clearPending()
            return
        }
        activeErrorMessage = null
        activeAlert = alert
        activeAlertKind = kind
        activeAppLabel = previewLabel ?: resolveAppLabel(alert.packageName)
        if (!isPreview && kind != ScrollAlertKind.IDLE) {
            nudgeHaptic()
        }
        if (!isPreview && kind in listOf(ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED) && focusGuard.catchCount >= 3) {
            activeFocusSession?.id?.let { sessionId ->
                scope.launch { app.repository.penalizeScrollDrift(sessionId) }
            }
        }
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
                                val isPreview = alert.packageName in listOf("preview", "preview_focus")
                                val kind = activeAlertKind
                                val focusSession = activeFocusSession
                                val breakSession = activeBreakSession
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                val event = awaitPointerEvent()
                                                event.changes.forEach { it.consume() }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(Modifier.widthIn(max = 344.dp)) {
                                        if (kind == ScrollAlertKind.BREAK_DUE) {
                                            if (breakSession != null) {
                                                BreakPromptPanel(
                                                    value = breakSession,
                                                    pref = prefs,
                                                    stage = stage,
                                                    maxHeight = maxHeight,
                                                    pausedFocusRemainingMillis = pausedFocusRemForBreak,
                                                    onStart = {
                                                        if (breakSession.isFocusBreak()) {
                                                            scope.launch {
                                                                if (app.breaks.resumeFocusFromBreak(breakSession.id, breakSession.revision)) {
                                                                    BreakTimerService.start(app)
                                                                }
                                                                dismissOverlay()
                                                                openKin("focus")
                                                            }
                                                        } else {
                                                            dismissOverlay()
                                                            val open = BreakNotifications.intent(this@ScrollDetectorService, breakSession, true)
                                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            if (runCatching { startActivity(open) }.isFailure) openKin("focus")
                                                        }
                                                    },
                                                    onSnooze = {
                                                        scope.launch {
                                                            if (app.breaks.snooze(breakSession.id, breakSession.revision)) {
                                                                app.database.dao().breakSession(breakSession.id)?.let { BreakNotifications.snoozed(app, it) }
                                                                BreakTimerService.start(app)
                                                            }
                                                            dismissOverlay()
                                                        }
                                                    },
                                                    onStop = {
                                                        scope.launch {
                                                            app.breaks.stop(breakSession.id, breakSession.revision, penalizeXp = true)
                                                            dismissOverlay()
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
                                            val canExclude = false
                                            val focusTaskTitle = focusSession?.taskTitle ?: breakSession?.taskTitle ?: "your focus task"
                                            val focusRemMillis by produceState(
                                                initialValue = focusSession?.let { app.repository.remaining(it) } ?: (20 * 60_000L),
                                                key1 = focusSession
                                            ) {
                                                while (true) {
                                                    value = focusSession?.let { app.repository.remaining(it) } ?: (20 * 60_000L)
                                                    if (focusSession?.running != true) break
                                                    delay(1_000L)
                                                }
                                            }
                                            val focusPauseRemMillis by produceState<Long?>(
                                                initialValue = focusSession?.takeIf { !it.running && breakSession == null }
                                                    ?.let { app.repository.pauseRemaining(it) },
                                                key1 = focusSession,
                                                key2 = breakSession
                                            ) {
                                                while (true) {
                                                    val s = focusSession
                                                    if (s == null || s.running || breakSession != null) {
                                                        value = null
                                                        break
                                                    }
                                                    val rem = app.repository.pauseRemaining(s)
                                                    value = rem
                                                    if (rem == 0L) {
                                                        app.repository.refreshFocus(s.id)
                                                        break
                                                    }
                                                    delay(1_000L)
                                                }
                                            }
                                            val catchCount = if (kind == ScrollAlertKind.BREAK_PAUSED) pausedBreakGuard.catchCount else focusGuard.catchCount
                                            val canTakeBreak = (focusSession != null || isPreview) &&
                                                activeFocusBreakCount < BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION
                                            ScrollAlertPanel(
                                                companionName = prefs.name,
                                                appLabel = activeAppLabel,
                                                minutes = alert.elapsedMinutes,
                                                seconds = alert.elapsedSeconds,
                                                stage = stage,
                                                reducedMotion = prefs.reducedMotion,
                                                isPreview = isPreview,
                                                maxHeight = maxHeight,
                                                alertKind = kind,
                                                focusTaskTitle = focusTaskTitle,
                                                focusRemainingMillis = focusRemMillis,
                                                focusPauseRemainingMillis = focusPauseRemMillis,
                                                focusCatchCount = catchCount,
                                                canTakeFocusBreak = canTakeBreak,
                                                canSnoozeIdle = tracker.canSnooze(),
                                                canAllowFocusWorkApp = false,
                                                errorMessage = activeErrorMessage,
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
                                                } else null,
                                                onReturnToFocus = {
                                                    if (!isPreview) {
                                                        val now = SystemClock.elapsedRealtime()
                                                        if (kind == ScrollAlertKind.BREAK_PAUSED) {
                                                            pausedBreakGuard.cooldownAfterAction(now)
                                                        } else {
                                                            focusGuard.cooldownAfterAction(now)
                                                            focusSession?.let { s ->
                                                                if (!s.running) scope.launch { app.repository.resumeFocus(s.id) }
                                                            }
                                                        }
                                                    }
                                                    dismissOverlay()
                                                    openKin("focus")
                                                },
                                                onTakeFocusBreak = { mins ->
                                                    if (isPreview) {
                                                        dismissOverlay()
                                                    } else {
                                                        scope.launch {
                                                            val session = focusSession
                                                            if (session == null) {
                                                                activeFocusBreakCount = BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION
                                                                activeErrorMessage = "Focus session ended. Return to KIN to start a new timer."
                                                                return@launch
                                                            }
                                                            runCatching {
                                                                app.breaks.beginFocusBreak(session.id, mins)
                                                                BreakTimerService.start(app)
                                                            }.onSuccess {
                                                                focusGuard.reset(SystemClock.elapsedRealtime())
                                                                activeFocusBreakCount = app.database.dao().focusBreakCount(session.id)
                                                                dismissOverlay()
                                                            }.onFailure { err ->
                                                                activeFocusBreakCount = app.database.dao().focusBreakCount(session.id)
                                                                activeErrorMessage = err.message ?: "Could not start break. Return to Focus instead."
                                                            }
                                                        }
                                                    }
                                                },
                                                onAllowFocusWorkApp = {
                                                    if (!isPreview) {
                                                        focusGuard.allowAppForSession(alert.packageName, SystemClock.elapsedRealtime())
                                                    }
                                                    dismissOverlay()
                                                },
                                                onCancelFocus = {
                                                    if (isPreview) {
                                                        dismissOverlay()
                                                    } else {
                                                        scope.launch {
                                                            focusSession?.let { s ->
                                                                app.repository.stopFocus(s.id, penalizeXp = true)
                                                            }
                                                            focusGuard.reset(SystemClock.elapsedRealtime())
                                                            dismissOverlay()
                                                        }
                                                    }
                                                },
                                                onResumePausedBreak = {
                                                    if (!isPreview) {
                                                        val rest = breakSession
                                                        if (rest != null) {
                                                            pausedBreakGuard.reset(SystemClock.elapsedRealtime())
                                                            scope.launch {
                                                                app.breaks.resume(rest.id, rest.revision)
                                                                BreakTimerService.start(app)
                                                            }
                                                        }
                                                    }
                                                    dismissOverlay()
                                                }
                                            )
                                        }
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
            val now = SystemClock.elapsedRealtime()
            when (activeAlertKind) {
                ScrollAlertKind.IDLE -> tracker.fallbackCooldown(now)
                ScrollAlertKind.BREAK_PAUSED -> pausedBreakGuard.cooldownAfterAction(now)
                ScrollAlertKind.BREAK_DUE -> Unit
                else -> focusGuard.cooldownAfterAction(now)
            }
            activeAlert = null
            alert?.let {
                val title = when (activeAlertKind) {
                    ScrollAlertKind.IDLE -> "You've been scrolling for more than ${it.elapsedMinutes} min"
                    ScrollAlertKind.BREAK_DUE -> "Your break is over"
                    else -> "You're scrolling instead of focusing"
                }
                val body = when (activeAlertKind) {
                    ScrollAlertKind.IDLE -> "Tap to set a focus timer in KIN."
                    ScrollAlertKind.BREAK_DUE -> "Return to your task or focus session in KIN."
                    else -> "Return to KIN focus mode or start a max 10-minute scrolling break."
                }
                Notifications.show(this, 22099, title, body, "focus")
            }
        }
    }

    private fun dismissOverlay() {
        activeErrorMessage = null
        activeAlert = null
        tracker.clearPending()
        focusGuard.clearPending()
        pausedBreakGuard.clearPending()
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
        val rest = activeBreakSession
        val focus = activeFocusSession
        val focusActive = focus != null && rest == null
        val midFocusDueFallback = rest?.phase == "DUE" && rest.isFocusBreak() && !timerModalHandlesDue()
        val midFocusPaused = rest?.phase == "PAUSED" && rest.isFocusBreak()
        val active = options.scrollDetectionEnabled && (focusActive || midFocusDueFallback || midFocusPaused)
        status.value = ScrollDetectorStatus(
            connected = true,
            monitoring = active,
            alertVisible = attached,
            message = when {
                attached -> "Focus scroll alert window is showing"
                !options.scrollDetectionEnabled -> "Accessibility connected · Focus scroll guard off"
                rest?.phase == "RUNNING" -> "Scrolling break active · scroll detection paused"
                midFocusDueFallback -> "Break over · guiding you back to focus"
                midFocusPaused -> "Mid-focus break paused · watching for scrolling"
                focusActive -> if (focus.running) "Active · Focus scroll guard armed" else "Active · Paused focus still guarded against scrolling"
                else -> "Standby · activates automatically in Focus mode"
            }
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val preservedAlert = activeAlert
        val preservedKind = activeAlertKind
        val preservedLabel = activeAppLabel
        if (attached) {
            try { root?.let { windows.removeView(it) } } catch (_: RuntimeException) { }
            attached = false
            root = null
            if (preservedAlert != null) {
                activeAlert = preservedAlert
                activeAlertKind = preservedKind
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

        fun previewFocusGuard(): Boolean {
            val service = instance?.get() ?: return false
            service.triggerFocusGuardPreview()
            return true
        }
    }
}
