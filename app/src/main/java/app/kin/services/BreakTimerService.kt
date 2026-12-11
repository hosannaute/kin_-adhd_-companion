package app.kin.services

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.*
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.*
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.*
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.*
import androidx.savedstate.*
import app.kin.KinApplication
import app.kin.MainActivity
import app.kin.ReminderActivity
import app.kin.data.*
import app.kin.domain.*
import app.kin.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class BreakTimerStatus(val running: Boolean = false, val visible: Boolean = false, val message: String = "Timer icon is off", val expanded: Boolean = false)

/** One user-started foreground owner for both persisted clocks. View attachment never owns time. */
class BreakTimerService : Service(), LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    override val lifecycle: Lifecycle get() = registry
    private val saved = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = saved.savedStateRegistry
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val lock = Mutex()
    private val app get() = application as KinApplication
    private lateinit var windows: WindowManager
    private var windowContext: Context? = null
    private var root: FrameLayout? = null
    private var attached = false
    private var activated = false
    private var lastStartId = 0
    private var current by mutableStateOf<BreakSession?>(null)
    private var focus by mutableStateOf<FocusSession?>(null)
    private var completedFocus by mutableStateOf<FocusSession?>(null)
    private var pref by mutableStateOf<UserPreferences?>(null)
    private var stage by mutableStateOf(Evolution.EGG)
    private var expanded by mutableStateOf(false)
    private var acknowledgment by mutableStateOf(false)
    private var remaining by mutableLongStateOf(0)
    private var options = TimerOptions()
    private var positionLoaded = false
    private var dragging = false
    private var ackUntil = 0L
    private var seenDue = ""
    private var seenCompletedFocusId = 0L
    private var previous: BreakSession? = null
    private var modeKey = ""
    private var notificationKey = ""
    private var layoutKey = ""
    private var params: WindowManager.LayoutParams? = null
    private var retryAfter = 0L
    private var windowError: String? = null
    private var canTakeFocusBreak by mutableStateOf(false)
    private var pausedFocusRemainingMillis by mutableStateOf<Long?>(null)
    private var focusPauseRemaining by mutableStateOf<Long?>(null)
    private var bubbleWidthDp by mutableFloatStateOf(116f)
    private var bubbleHeightDp by mutableFloatStateOf(64f)
    private var overlayMaxHeightDp by mutableFloatStateOf(520f)
    private var timerControlError by mutableStateOf<String?>(null)
    @Volatile private var dbDirty = true
    private var cachedDoneFocus: FocusSession? = null

    override fun onCreate() {
        super.onCreate(); saved.performAttach(); saved.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        windows = getSystemService(WindowManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            windowContext = runCatching {
                val dm = getSystemService(android.hardware.display.DisplayManager::class.java)
                createDisplayContext(dm.getDisplay(Display.DEFAULT_DISPLAY))
                    .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }.getOrNull()
        }
    }
    private fun currentNotification(): Notification = when {
        current != null -> BreakNotifications.foreground(this, current, remaining, pref ?: UserPreferences())
        focus != null -> FocusTimerNotifications.foreground(this, focus!!, remaining, focusPauseRemaining)
        else -> BreakNotifications.foreground(this, null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        if (intent?.action == "app.kin.REVEAL_TIMER") {
            hide(); expanded = false; acknowledgment = false; ackUntil = 0
            retryAfter = 0; windowError = null; timerControlError = null; dbDirty = true
            scope.launch { tick() }
        }
        if (!activated) {
            try { startForeground(BreakNotifications.FOREGROUND_ID, BreakNotifications.foreground(this, null)) }
            catch (_: RuntimeException) { status.value = BreakTimerStatus(message = "Background timer unavailable. Reopen KIN to recover the saved timer."); stopSelf(); return START_NOT_STICKY }
            activated = true
            registry.handleLifecycleEvent(Lifecycle.Event.ON_START); registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            scope.launch { app.timerPreferences.flow.collect { options = it; positionLoaded = true; tick() } }
            scope.launch { app.preferences.flow.collect { pref = it; tick() } }
            scope.launch { app.database.dao().companion().collect { stage = Evolution.at(it?.xp ?: 0) } }
            scope.launch {
                kotlinx.coroutines.flow.combine(
                    app.database.dao().activeBreak(),
                    app.database.dao().activeFocus(),
                    app.database.dao().tasks(),
                    app.completions.flow
                ) { _, _, _, _ -> Unit }.collect {
                    dbDirty = true
                    tick()
                }
            }
            scope.launch {
                kotlinx.coroutines.flow.combine(
                    KinVisibility.resumed,
                    PipVisibility.visible,
                    OverlayPreviewService.visible
                ) { _, _, _ -> Unit }.collect { tick() }
            }
            scope.launch { while (isActive) { tick(); delay(500) } }
        } else {
            runCatching { startForeground(BreakNotifications.FOREGROUND_ID, currentNotification()) }
            notificationKey = ""
        }
        return START_STICKY
    }
    private suspend fun tick() = lock.withLock {
        if (!activated) return@withLock
        try {
            val needDb = dbDirty ||
                (current?.let { it.phase == "RUNNING" && app.breaks.remaining(it) == 0L } == true) ||
                (focus?.let { it.running && app.repository.remaining(it) == 0L } == true) ||
                (focus?.let { !it.running && current == null && app.repository.pauseRemaining(it) == 0L } == true)
            val rest: BreakSession?
            val work: FocusSession?
            val doneFocus: FocusSession?
            if (needDb) {
                dbDirty = false
                val found = app.database.dao().currentBreak()
                rest = found?.let { app.breaks.refresh(it.id) }?.takeIf { it.phase in listOf("RUNNING", "PAUSED", "DUE") }
                var activeWork = if (rest == null) app.database.dao().currentFocus() else null
                if (activeWork != null) {
                    app.repository.refreshFocus(activeWork.id)
                    activeWork = app.database.dao().currentFocus()
                }
                work = activeWork
                val pendingDoneId = if (rest == null && work == null) app.completions.flow.first() else 0L
                doneFocus = if (pendingDoneId > 0L) {
                    app.database.dao().session(pendingDoneId)?.takeIf { it.completed }
                } else null
                cachedDoneFocus = doneFocus
                pausedFocusRemainingMillis = rest?.focusSessionId?.let { app.database.dao().session(it)?.remainingMillis }
                canTakeFocusBreak = work != null && app.database.dao().focusBreakCount(work.id) < BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION
            } else {
                rest = current
                work = focus
                doneFocus = cachedDoneFocus
            }

            // Outside KIN, keep the service alive to show the big celebratory Congratulations window.
            // Once the user returns to KIN or dismisses it, KIN owns the completion card and this service stops.
            val showDoneOverlay = doneFocus != null && !KinVisibility.resumed.value && !PipVisibility.visible.value && Settings.canDrawOverlays(this)
            if (rest == null && work == null && !showDoneOverlay) {
                completedFocus = null
                canTakeFocusBreak = false
                pausedFocusRemainingMillis = null
                focusPauseRemaining = null
                stopSelf(lastStartId)
                return@withLock
            }
            val nextMode = when {
                rest != null -> "break:${rest.id}"
                work != null -> "focus:${work.id}"
                else -> "done:${doneFocus!!.id}"
            }
            if (nextMode != modeKey) { expanded = false; modeKey = nextMode; ackUntil = 0; layoutKey = ""; timerControlError = null }
            val old = previous
            if (rest != null && old?.id == rest.id && rest.snoozeCount > old.snoozeCount && rest.phase == "RUNNING") {
                ackUntil = SystemClock.elapsedRealtime() + 4_000; expanded = !KinVisibility.resumed.value
            }
            previous = rest; current = rest; focus = work; completedFocus = if (showDoneOverlay) doneFocus else null
            if (rest?.phase == "DUE") {
                val key = "${rest.id}:${rest.revision}"
                if (key != seenDue) { seenDue = key; expanded = true }
            }
            if (showDoneOverlay && doneFocus.id != seenCompletedFocusId) {
                seenCompletedFocusId = doneFocus.id
                expanded = true
                layoutKey = ""
            }
            val ack = rest?.phase == "RUNNING" && SystemClock.elapsedRealtime() < ackUntil
            if (acknowledgment && !ack) expanded = false
            acknowledgment = ack
            remaining = when {
                rest != null -> app.breaks.remaining(rest)
                work != null -> app.repository.remaining(work)
                else -> 0L
            }
            focusPauseRemaining = if (rest == null && work != null && !work.running) app.repository.pauseRemaining(work) else null
            val key = "$nextMode:${rest?.revision}:${rest?.phase}:${work?.running}:${(remaining + 999) / 1000}:${focusPauseRemaining?.let { (it + 999) / 1000 }}:${pref?.snoozeMinutes}:${pref?.snoozeLimit}"
            if (key != notificationKey) {
                try {
                    val notification = when {
                        rest != null -> BreakNotifications.foreground(this, rest, remaining, pref ?: UserPreferences())
                        work != null -> FocusTimerNotifications.foreground(this, work, remaining, focusPauseRemaining)
                        else -> BreakNotifications.foreground(this, null)
                    }
                    getSystemService(NotificationManager::class.java).notify(BreakNotifications.FOREGROUND_ID, notification)
                } catch (_: SecurityException) { }
                notificationKey = key
            }
            val locked = getSystemService(KeyguardManager::class.java).isKeyguardLocked || !getSystemService(PowerManager::class.java).isInteractive
            val activeBreak = rest?.phase in listOf("RUNNING", "PAUSED")
            // A running break stays visible in KIN as well as in other apps.
            // At expiry or focus completion KIN owns its in-app prompt; outside KIN this service owns the large prompt.
            val presentationAllowed = activeBreak || showDoneOverlay || (!KinVisibility.resumed.value && !PipVisibility.visible.value)
            val showFloatingOrModal = options.floatingTimerEnabled || isFullScreenModal()
            val eligible = pref != null && positionLoaded && Settings.canDrawOverlays(this) && !locked &&
                !OverlayPreviewService.visible.value && presentationAllowed && showFloatingOrModal
            if (eligible) show() else hide()
            status.value = BreakTimerStatus(true, attached, when {
                attached && showDoneOverlay -> "Focus complete · congratulations!"
                attached && acknowledgment -> "Snoozed · remember your goal"
                attached && expanded -> "Timer controls are open"
                attached -> "Timer icon is at the screen edge · tap for controls"
                !options.floatingTimerEnabled && !isFullScreenModal() -> "Floating timer bubble is paused · due alerts stay active"
                !Settings.canDrawOverlays(this) -> "Window permission is off · enable it to show the timer icon"
                windowError != null -> windowError!!
                locked -> "Timer saved · window returns after unlock"
                else -> "Timer is active"
            }, expanded)
            if (rest?.phase == "DUE") BreakNotifications.due(app, rest)
        } catch (e: CancellationException) { throw e
        } catch (_: Exception) {
            // A transient read/window failure must not turn off the foreground clock owner.
            hide(); status.value = BreakTimerStatus(true, false, "Recovering the saved timer. You can reopen KIN anytime.")
        }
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
    private fun collapse() { expanded = false; acknowledgment = false; ackUntil = 0; layoutKey = ""; timerControlError = null; scope.launch { tick() } }
    private fun compactSize(metrics: DisplayMetrics): Pair<Int,Int> {
        val scale = resources.configuration.fontScale.coerceAtLeast(1f)
        val width = ((116 + 56 * (scale - 1)) * metrics.density).toInt()
            .coerceAtMost((metrics.widthPixels - 16 * metrics.density).toInt()).coerceAtLeast(1)
        return width to ((64 + 32 * (scale - 1)) * metrics.density).toInt()
    }
    private fun isFullScreenModal(): Boolean =
        completedFocus != null || (expanded && current != null && (current?.phase == "DUE" || acknowledgment))

    private fun show() {
        if (SystemClock.elapsedRealtime() < retryAfter) return
        val settings = pref ?: return
        val metrics = screen()
        val (compactWidth, icon) = compactSize(metrics)
        val fullModal = isFullScreenModal()
        val width = when {
            fullModal -> WindowManager.LayoutParams.MATCH_PARENT
            expanded -> minOf(metrics.widthPixels - (16 * metrics.density).toInt(), (332 * metrics.density).toInt())
            else -> compactWidth
        }
        val margin = (32 * metrics.density).toInt()
        val maxHeight = (metrics.heightPixels / metrics.density - 72).coerceAtLeast(180f)
        bubbleWidthDp = compactWidth / metrics.density
        bubbleHeightDp = icon / metrics.density
        overlayMaxHeightDp = maxHeight
        if (attached && root?.isAttachedToWindow != true) {
            try { root?.let { windows.removeViewImmediate(it) } } catch (_: RuntimeException) { }
            attached = false; root = null; layoutKey = ""
            BreakPromptVisibility.release("break-service"); BreakPromptVisibility.releaseModal("break-service")
        }
        if (root == null) root = object : FrameLayout(this) {
            // ViewGroup may discard ACTION_OUTSIDE before an OnTouchListener sees it.
            // Observe it at dispatch; actual clicks remain with Compose and the other app.
            override fun dispatchTouchEvent(event: MotionEvent): Boolean {
                if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    if (expanded && !isFullScreenModal()) collapse()
                    return false
                }
                return super.dispatchTouchEvent(event)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@BreakTimerService); setViewTreeSavedStateRegistryOwner(this@BreakTimerService)
            addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> constrain() }
            addView(ComposeView(this@BreakTimerService).apply {
                setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool)
                setContent { KinTheme(pref?.darkMode ?: settings.darkMode) {
                    val rest = current; val work = focus; val done = completedFocus; val preference = pref ?: settings
                    if (done != null) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier
                                .fillMaxSize()
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.54f))
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.widthIn(max = 344.dp)) {
                                FocusCompletionOverlayPanel(
                                    session = done,
                                    companionName = preference.name,
                                    stage = stage,
                                    reducedMotion = preference.reducedMotion,
                                    maxHeight = overlayMaxHeightDp,
                                    onBreak = {
                                        scope.launch {
                                            TimerAlerts.cancelFocus(app, done.id)
                                            val open = Intent(this@BreakTimerService, ReminderActivity::class.java)
                                                .putExtra("route", "focus")
                                                .putExtra("completedFocusId", done.id)
                                                .putExtra("chooseBreakAfterFocus", true)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                                            runCatching { startActivity(open) }
                                            dbDirty = true
                                            hide()
                                            stopSelf(lastStartId)
                                        }
                                    },
                                    onStop = {
                                        scope.launch {
                                            app.completions.dismiss(done.id)
                                            TimerAlerts.cancelFocus(app, done.id)
                                            completedFocus = null
                                            cachedDoneFocus = null
                                            dbDirty = true
                                            hide()
                                            stopSelf(lastStartId)
                                        }
                                    }
                                )
                            }
                        }
                    } else if (!expanded) TimerBubble(work != null, rest?.phase == "PAUSED" || work?.running == false,
                        rest?.phase == "DUE", remaining, stage,
                        onTap = { expanded = true; layoutKey = ""; scope.launch { tick() } }, onDrag = ::drag, onDrop = ::dock,
                        widthDp = bubbleWidthDp, heightDp = bubbleHeightDp,
                        pauseRemainingMillis = if (work != null) focusPauseRemaining else null)
                    else if (rest != null && (rest.phase == "DUE" || acknowledgment)) {
                        androidx.compose.foundation.layout.Box(
                            androidx.compose.ui.Modifier
                                .fillMaxSize()
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.58f))
                                .padding(horizontal = 16.dp, vertical = 24.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) {
                            androidx.compose.foundation.layout.Column(
                                androidx.compose.ui.Modifier.widthIn(max = 344.dp),
                                horizontalAlignment = androidx.compose.ui.Alignment.End
                            ) {
                                // Strict-but-gentle: allow Collapse during 4s snooze banner, never when break is DUE.
                                if (acknowledgment && rest.phase != "DUE") {
                                    androidx.compose.material3.Surface(
                                        onClick = { collapse() },
                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                                        color = androidx.compose.ui.graphics.Color(0xFF1A3728).copy(alpha = 0.94f),
                                        contentColor = androidx.compose.ui.graphics.Color(0xFFF8F7F2),
                                        shadowElevation = 4.dp,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            androidx.compose.ui.graphics.Color(0xFF88A98E).copy(alpha = 0.6f)
                                        )
                                    ) {
                                        androidx.compose.material3.Text(
                                            "Collapse",
                                            androidx.compose.ui.Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                            color = androidx.compose.ui.graphics.Color(0xFFF8F7F2)
                                        )
                                    }
                                    androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
                                }
                                BreakPromptPanel(
                                    value = rest,
                                    pref = preference,
                                    stage = stage,
                                    snoozed = acknowledgment,
                                    maxHeight = if (acknowledgment && rest.phase != "DUE") overlayMaxHeightDp - 64 else overlayMaxHeightDp,
                                    pausedFocusRemainingMillis = pausedFocusRemainingMillis,
                                    onStart = {
                                        if (rest.isFocusBreak()) {
                                            scope.launch {
                                                if (app.breaks.resumeFocusFromBreak(rest.id, rest.revision)) {
                                                    openFocusFromBreak()
                                                }
                                                dbDirty = true
                                                tick()
                                            }
                                        } else {
                                            openBreak(rest)
                                        }
                                    },
                                    onSnooze = {
                                        scope.launch {
                                            if (app.breaks.snooze(rest.id, rest.revision)) app.database.dao().breakSession(rest.id)?.let { BreakNotifications.snoozed(app, it) }
                                            dbDirty = true
                                            tick()
                                        }
                                    },
                                    onStop = {
                                        scope.launch {
                                            app.breaks.stop(rest.id, rest.revision, penalizeXp = true)
                                            dbDirty = true
                                            tick()
                                        }
                                    }
                                )
                            }
                        }
                    } else if (rest != null || work != null) TimerControls(
                        focus = work != null,
                        paused = rest?.phase == "PAUSED" || work?.running == false,
                        title = rest?.taskTitle ?: work!!.taskTitle,
                        remaining = remaining,
                        maxHeight = overlayMaxHeightDp,
                        focusDurationMillis = work?.durationMillis ?: 0L,
                        companionName = preference.name,
                        isFocusBreak = rest?.isFocusBreak() == true,
                        canTakeFocusBreak = canTakeFocusBreak,
                        pauseRemainingMillis = if (work != null) focusPauseRemaining else null,
                        onCollapse = { collapse() },
                        onPause = {
                            scope.launch {
                                if (rest != null) { if (rest.phase == "PAUSED") app.breaks.resume(rest.id, rest.revision) else app.breaks.pause(rest.id, rest.revision) }
                                else if (work != null) { if (work.running) app.repository.pauseFocus(work.id) else app.repository.resumeFocus(work.id) }
                                dbDirty = true
                                tick()
                            }
                        },
                        onStart = {
                            rest?.let {
                                if (it.isFocusBreak()) {
                                    scope.launch {
                                        if (app.breaks.resumeFocusFromBreak(it.id, it.revision)) {
                                            openFocusFromBreak()
                                        }
                                        dbDirty = true
                                        tick()
                                    }
                                } else {
                                    openBreak(it)
                                }
                            }
                        },
                        onTakeFocusBreak = { mins ->
                            scope.launch {
                                val workId = focus?.id ?: return@launch
                                val result = runCatching { app.breaks.beginFocusBreak(workId, mins) }
                                if (result.isSuccess) {
                                    timerControlError = null
                                    expanded = false
                                    layoutKey = ""
                                } else {
                                    timerControlError = result.exceptionOrNull()?.message ?: "Could not start scrolling break."
                                }
                                dbDirty = true
                                tick()
                            }
                        },
                        onStop = {
                            scope.launch {
                                if (rest != null) app.breaks.stop(rest.id, rest.revision, penalizeXp = true)
                                else if (work != null) app.repository.stopFocus(work.id, penalizeXp = true)
                                dbDirty = true
                                tick()
                            }
                        },
                        stage = stage,
                        reducedMotion = preference.reducedMotion,
                        errorMessage = timerControlError
                    )
                } }
            })
        }
        val height = when {
            fullModal -> WindowManager.LayoutParams.MATCH_PARENT
            expanded -> WindowManager.LayoutParams.WRAP_CONTENT
            else -> icon
        }
        val key = "$fullModal:$expanded:${metrics.widthPixels}:${metrics.heightPixels}:$compactWidth:$icon:${options.dockRight}:${options.verticalFraction}"
        val flags = if (fullModal) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        }
        @Suppress("RtlHardcoded")
        val layout = WindowManager.LayoutParams(width, height, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags, PixelFormat.TRANSLUCENT).apply {
                if (fullModal) {
                    gravity = Gravity.CENTER
                } else {
                    gravity = Gravity.TOP or Gravity.LEFT
                    x = if (expanded) ((metrics.widthPixels - width) / 2).coerceAtLeast(0) else BubblePosition.x(options.dockRight, metrics.widthPixels, width)
                    val expectedHeight = if (expanded) root?.height?.takeIf { it > icon } ?: (360 * metrics.density).toInt() else icon
                    y = BubblePosition.y(options.verticalFraction, metrics.heightPixels, expectedHeight, margin)
                }
            }
        try {
            if (!attached) {
                windows.addView(root, layout); params = layout; attached = true; layoutKey = key
                BreakPromptVisibility.acquire("break-service")
                if (fullModal) BreakPromptVisibility.acquireModal("break-service") else BreakPromptVisibility.releaseModal("break-service")
            } else if (!dragging && layoutKey != key && root?.isAttachedToWindow == true) {
                windows.updateViewLayout(root, layout); params = layout; layoutKey = key
                if (fullModal) BreakPromptVisibility.acquireModal("break-service") else BreakPromptVisibility.releaseModal("break-service")
            }
            windowError = null
        } catch (_: RuntimeException) {
            hide(); retryAfter = SystemClock.elapsedRealtime() + 1_000L
            windowError = "Android hid the window · retrying without resetting your timer"
        }
    }
    private fun drag(dx: Float, dy: Float) {
        if (expanded || !attached) return
        val view = root ?: return
        if (view.isAttachedToWindow != true) return
        val layout = params ?: return
        val metrics = screen(); dragging = true
        layout.x = (layout.x + dx.toInt()).coerceIn(0, (metrics.widthPixels - layout.width).coerceAtLeast(0))
        layout.y = (layout.y + dy.toInt()).coerceIn(0, (metrics.heightPixels - layout.height).coerceAtLeast(0))
        try { windows.updateViewLayout(view, layout) } catch (_: RuntimeException) {
            dragging = false
            hide()
            retryAfter = SystemClock.elapsedRealtime() + 1_000L
        }
    }
    private fun constrain() {
        if (!attached || dragging || isFullScreenModal()) return
        val view = root ?: return
        if (view.isAttachedToWindow != true) return
        val layout = params ?: return; val metrics = screen()
        val y = BubblePosition.y(options.verticalFraction, metrics.heightPixels, view.height, (32 * metrics.density).toInt())
        if (layout.y != y) {
            layout.y = y
            try { windows.updateViewLayout(view, layout) } catch (_: RuntimeException) {
                hide()
                retryAfter = SystemClock.elapsedRealtime() + 1_000L
            }
        }
    }
    private fun dock() {
        val layout = params ?: return
        val metrics = screen(); val height = compactSize(metrics).second
        val right = BubblePosition.nearestRight(layout.x, metrics.widthPixels, layout.width)
        val fraction = BubblePosition.fraction(layout.y, metrics.heightPixels, height, (32 * metrics.density).toInt())
        options = options.copy(dockRight = right, verticalFraction = fraction); dragging = false; layoutKey = ""
        scope.launch { app.timerPreferences.position(right, fraction); tick() }
    }
    private fun openBreak(value: BreakSession) {
        expanded = false; acknowledgment = false; ackUntil = 0
        try { startActivity(BreakNotifications.intent(this, value, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); hide() }
        catch (_: RuntimeException) { windowError = "Open KIN or its notification to choose focus time." }
    }
    private fun openFocusFromBreak() {
        expanded = false; acknowledgment = false; ackUntil = 0
        runCatching {
            startActivity(Intent(this, MainActivity::class.java)
                .putExtra("route", "focus")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }
    private fun hide() {
        if (attached) try { root?.let { windows.removeView(it) } } catch (_: RuntimeException) { }
        attached = false; root = null; layoutKey = ""
        BreakPromptVisibility.release("break-service")
        BreakPromptVisibility.releaseModal("break-service")
    }
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        dragging = false
        layoutKey = ""
        scope.launch { tick() }
    }
    override fun onDestroy() {
        hide(); scope.cancel()
        if (activated) { registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE); registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP) }
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY); root = null; if (status.value.running) status.value = BreakTimerStatus()
        stopForeground(STOP_FOREGROUND_REMOVE); super.onDestroy()
    }
    override fun onBind(intent: Intent?) = null
    companion object {
        val status = MutableStateFlow(BreakTimerStatus())
        private fun launch(context: Context, intent: Intent) {
            if (status.value.running) {
                try { context.startService(intent); return } catch (_: RuntimeException) { }
            }
            ContextCompat.startForegroundService(context, intent)
        }
        fun reveal(context: Context): Boolean = try {
            launch(context, Intent(context, BreakTimerService::class.java).setAction("app.kin.REVEAL_TIMER")); true
        } catch (_: RuntimeException) { status.value = BreakTimerStatus(message = "Reopen the active timer to recover its window."); false }
        fun start(context: Context): Boolean = try {
            launch(context, Intent(context, BreakTimerService::class.java)); true
        } catch (_: RuntimeException) { status.value = BreakTimerStatus(message = "Android blocked the background timer. Reopen KIN to recover it."); false }
    }
}
