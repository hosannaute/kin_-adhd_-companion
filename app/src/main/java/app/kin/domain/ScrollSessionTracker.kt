package app.kin.domain

data class ScrollAlert(
    val packageName: String,
    val elapsedMinutes: Int,
    val scrollCount: Int
)

/**
 * Pure monotonic tracker for offline scroll detection.
 * Measures continuous scrolling duration in monitored apps without storing history or reading screen content.
 */
class ScrollSessionTracker(
    private val thresholdMillis: Long,
    private val minScrollEvents: Int = 5,
    private val inactivityResetMillis: Long = 5 * 60_000L,
    private val cooldownMillis: Long = 10 * 60_000L
) {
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

    fun reset(nowElapsed: Long) {
        activePackage = null
        sessionStartElapsed = null
        lastScrollElapsed = null
        scrollEvents = 0
        alertPending = false
    }

    /**
     * Handles window state changes:
     * - [passthroughPackages] (keyboards/IMEs, SystemUI shade, permission/share sheets) leave the active
     *   scrolling session untouched so replying to a comment or adjusting volume doesn't wipe the timer.
     * - [sessionEndingPackages] (KIN itself, Home launchers) reset the active scrolling session.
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
        if (elapsed < thresholdMillis || scrollEvents < minScrollEvents || nowElapsed < suppressedUntil) {
            return null
        }
        val minutes = (elapsed / 60_000L).toInt().coerceAtLeast((thresholdMillis / 60_000L).toInt().coerceAtLeast(1))
        val count = scrollEvents
        // Mark pending so we never double-fire while the window is visible, and let the user's
        // explicit button choice (Snooze vs Dismiss vs Exclude) determine the cooldown duration.
        alertPending = true
        return ScrollAlert(pkg, minutes, count)
    }

    fun snooze(nowElapsed: Long, minutes: Int = 10) {
        val snoozeMs = minutes.coerceIn(1, 60) * 60_000L
        suppressedUntil = maxOf(suppressedUntil, nowElapsed + snoozeMs)
        reset(nowElapsed)
    }

    /** Shorter grace period when the user dismisses without choosing a full snooze. */
    fun dismiss(nowElapsed: Long, minutes: Int = 5) {
        val graceMs = minutes.coerceIn(1, 60) * 60_000L
        suppressedUntil = maxOf(suppressedUntil, nowElapsed + graceMs)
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
