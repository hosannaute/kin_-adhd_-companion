package app.kin.domain

data class ScrollAlert(
    val packageName: String,
    val elapsedMinutes: Int,
    val scrollCount: Int,
    val elapsedSeconds: Int = elapsedMinutes * 60
)

/**
 * Pure monotonic tracker for offline scroll detection.
 * Measures continuous scrolling duration in monitored apps without storing history or reading screen content.
 */
class ScrollSessionTracker(
    thresholdMillis: Long,
    private val minScrollEvents: Int = 5,
    private val inactivityResetMillis: Long = 5 * 60_000L,
    private val cooldownMillis: Long = 10 * 60_000L,
    private val maxIdleSnoozes: Int = 2
) {
    private var thresholdMillis: Long = thresholdMillis

    init {
        require(thresholdMillis > 0) { "Threshold must be positive." }
        require(minScrollEvents > 0) { "Minimum scroll events must be positive." }
        require(inactivityResetMillis > 0) { "Inactivity reset must be positive." }
    }

    private var activePackage: String? = null
    private var sessionStartElapsed: Long? = null
    private var lastScrollElapsed: Long? = null
    private var scrollEvents: Int = 0
    private var suppressedUntil: Long = 0L
    private var alertPending: Boolean = false
    private var consecutiveSnoozes: Int = 0

    val snoozesUsed: Int get() = consecutiveSnoozes
    fun canSnooze(): Boolean = consecutiveSnoozes < maxIdleSnoozes

    fun setThresholdMillis(newThresholdMillis: Long) {
        require(newThresholdMillis > 0) { "Threshold must be positive." }
        thresholdMillis = newThresholdMillis
    }

    fun clearPending() {
        alertPending = false
    }

    fun reset(nowElapsed: Long) {
        activePackage = null
        sessionStartElapsed = null
        lastScrollElapsed = null
        scrollEvents = 0
        alertPending = false
    }

    fun resetAll(nowElapsed: Long) {
        reset(nowElapsed)
        consecutiveSnoozes = 0
        suppressedUntil = 0L
    }

    /**
     * Handles window state changes:
     * - [passthroughPackages] (keyboards/IMEs, SystemUI shade, permission/share sheets, KIN's own overlay)
     *   leave the active scrolling session untouched.
     * - [sessionEndingPackages] (Home launchers) reset the active scrolling session.
     * - Switching to a different app resets the active scrolling session.
     */
    fun onWindowChanged(
        packageName: String,
        nowElapsed: Long,
        sessionEndingPackages: Set<String> = emptySet(),
        passthroughPackages: Set<String> = emptySet()
    ) {
        if (packageName in passthroughPackages) return
        if (packageName in sessionEndingPackages) {
            if (activePackage != null) reset(nowElapsed)
            return
        }
        if (activePackage != null && activePackage != packageName) {
            reset(nowElapsed)
        }
    }

    fun onScroll(
        packageName: String,
        nowElapsed: Long,
        monitorAllApps: Boolean,
        selectedApps: Set<String>,
        ignoredPackages: Set<String> = emptySet(),
        excludedApps: Set<String> = emptySet()
    ): ScrollAlert? {
        if (packageName in ignoredPackages) return null
        if (monitorAllApps) {
            if (packageName in excludedApps) return null
        } else {
            if (packageName !in selectedApps) return null
        }
        if (alertPending) return null

        val last = lastScrollElapsed
        val isDifferentApp = activePackage != null && activePackage != packageName
        val isStale = last != null && (nowElapsed - last) > inactivityResetMillis

        if (activePackage == null || isDifferentApp || isStale) {
            activePackage = packageName
            sessionStartElapsed = nowElapsed
            lastScrollElapsed = nowElapsed
            scrollEvents = 1
        } else {
            lastScrollElapsed = nowElapsed
            scrollEvents += 1
        }
        return checkAlert(nowElapsed)
    }

    fun checkAlert(nowElapsed: Long): ScrollAlert? {
        if (alertPending) return null
        val pkg = activePackage ?: return null
        val start = sessionStartElapsed ?: return null
        val last = lastScrollElapsed ?: return null
        if ((nowElapsed - last) > inactivityResetMillis) {
            reset(nowElapsed)
            return null
        }
        val elapsed = (nowElapsed - start).coerceAtLeast(0L)
        val requiredEvents = when {
            thresholdMillis < 60_000L -> minScrollEvents
            thresholdMillis <= 2 * 60_000L -> minOf(minScrollEvents, 2)
            else -> minScrollEvents
        }
        if (elapsed < thresholdMillis || scrollEvents < requiredEvents || nowElapsed < suppressedUntil) {
            return null
        }
        val seconds = (elapsed / 1000L).toInt().coerceAtLeast(1)
        val minutes = if (thresholdMillis >= 60_000L) {
            (elapsed / 60_000L).toInt().coerceAtLeast((thresholdMillis / 60_000L).toInt().coerceAtLeast(1))
        } else {
            (elapsed / 60_000L).toInt()
        }
        val count = scrollEvents
        alertPending = true
        return ScrollAlert(pkg, minutes, count, seconds)
    }

    fun snooze(nowElapsed: Long, minutes: Int = 5) {
        val snoozeMs = minutes.coerceIn(1, 60) * 60_000L
        suppressedUntil = maxOf(suppressedUntil, nowElapsed + snoozeMs)
        consecutiveSnoozes += 1
        reset(nowElapsed)
    }

    /** Applied when the alert falls back to a notification and no interactive window is shown. */
    fun fallbackCooldown(nowElapsed: Long) {
        suppressedUntil = maxOf(suppressedUntil, nowElapsed + cooldownMillis)
        reset(nowElapsed)
    }

    fun activeElapsedMillis(nowElapsed: Long): Long {
        val start = sessionStartElapsed ?: return 0L
        val last = lastScrollElapsed ?: return 0L
        if ((nowElapsed - last) > inactivityResetMillis) return 0L
        return (nowElapsed - start).coerceAtLeast(0L)
    }
}

/**
 * Fast, strict-but-gentle scroll guard active during Focus Mode (and paused timers).
 * Catches continuous scrolling after ~12s & 3 scroll events, tracks repeated catches per session,
 * and allows per-session confirmation of legitimate focus work apps.
 */
class FocusScrollGuardTracker {
    companion object {
        const val THRESHOLD_MILLIS = 12_000L
        const val MIN_SCROLL_EVENTS = 3
        const val INACTIVITY_RESET_MILLIS = 45_000L
        const val COOLDOWN_MILLIS = 30_000L
    }

    private val tracker = ScrollSessionTracker(
        thresholdMillis = THRESHOLD_MILLIS,
        minScrollEvents = MIN_SCROLL_EVENTS,
        inactivityResetMillis = INACTIVITY_RESET_MILLIS,
        cooldownMillis = COOLDOWN_MILLIS
    )
    private var boundSessionId: Long? = null
    private var _catchCount: Int = 0
    val catchCount: Int get() = _catchCount
    private val sessionAllowedPackages = mutableSetOf<String>()

    fun bindSession(sessionId: Long?, nowElapsed: Long) {
        if (sessionId != boundSessionId) {
            boundSessionId = sessionId
            _catchCount = 0
            sessionAllowedPackages.clear()
            tracker.resetAll(nowElapsed)
        }
    }

    fun allowAppForSession(packageName: String, nowElapsed: Long) {
        sessionAllowedPackages += packageName
        tracker.reset(nowElapsed)
    }

    fun isAppAllowed(packageName: String): Boolean = packageName in sessionAllowedPackages

    fun clearPending() = tracker.clearPending()

    fun reset(nowElapsed: Long) = tracker.reset(nowElapsed)

    fun cooldownAfterAction(nowElapsed: Long) = tracker.fallbackCooldown(nowElapsed)

    fun onWindowChanged(
        packageName: String,
        nowElapsed: Long,
        sessionEndingPackages: Set<String> = emptySet(),
        passthroughPackages: Set<String> = emptySet()
    ) = tracker.onWindowChanged(packageName, nowElapsed, sessionEndingPackages, passthroughPackages)

    fun onScroll(
        packageName: String,
        nowElapsed: Long,
        ignoredPackages: Set<String> = emptySet(),
        monitorAllApps: Boolean = true,
        selectedApps: Set<String> = emptySet()
    ): ScrollAlert? {
        if (packageName in sessionAllowedPackages) return null
        val alert = tracker.onScroll(
            packageName = packageName,
            nowElapsed = nowElapsed,
            monitorAllApps = monitorAllApps,
            selectedApps = selectedApps,
            ignoredPackages = ignoredPackages,
            excludedApps = sessionAllowedPackages
        )
        if (alert != null) _catchCount += 1
        return alert
    }

    fun checkAlert(nowElapsed: Long): ScrollAlert? {
        val alert = tracker.checkAlert(nowElapsed)
        if (alert != null) _catchCount += 1
        return alert
    }
}
