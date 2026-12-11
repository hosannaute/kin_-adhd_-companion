package app.kin.domain

/** Monotonic, foreground-only accounting. No app history is retained on disk. */
class UsageSessionTracker(private val thresholdMillis: Long) {
    init { require(thresholdMillis > 0) }
    private var foreground: String? = null
    private var sessionPackage: String? = null
    private var spent = 0L
    private var lastAt: Long? = null
    private var pausedAt = 0L
    private var suppressedUntil = 0L

    fun reset(now: Long) {
        foreground = null; sessionPackage = null; spent = 0; lastAt = now; pausedAt = now
    }
    fun foreground(packageName: String, now: Long) {
        advance(now)
        // Activity transitions within one app can briefly emit PAUSED then RESUMED.
        if (packageName != sessionPackage || (foreground == null && now - pausedAt > 2000)) spent = 0
        foreground = packageName; sessionPackage = packageName
    }
    fun background(packageName: String, now: Long) {
        advance(now)
        if (foreground == packageName) { foreground = null; pausedAt = now }
    }
    private fun advance(now: Long) {
        val previous = lastAt
        if (previous != null && foreground != null) spent += (now - previous).coerceAtLeast(0)
        lastAt = now
    }
    fun prompt(now: Long, selected: Set<String>): String? {
        advance(now)
        val app = foreground ?: return null
        if (app !in selected || spent < thresholdMillis || now < suppressedUntil) return null
        spent = 0
        suppressedUntil = now + 10 * 60_000L
        return app
    }
    fun takeBreak(now: Long, minutes: Int) {
        suppressedUntil = maxOf(suppressedUntil, now + minutes.coerceIn(1, 60) * 60_000L)
        spent = 0; lastAt = now
    }
}

data class UsageEventRecord(
    val timeStamp: Long,
    val isForeground: Boolean,
    val packageName: String,
    val className: String? = null
)

/**
 * Tracks a sliding overlap window over UsageStatsManager.queryEvents so events stamped slightly
 * behind System.currentTimeMillis() (e.g. Android 8 UserUsageStatsService mSystemTimeSnapshot drift)
 * are still observed without replaying already-processed events or wiping state on null/empty queries.
 */
class UsageEventCursor(private val overlapMillis: Long = 10_000L) {
    private var wall: Long? = null
    private var elapsed: Long? = null
    private val seenTail = mutableMapOf<UsageEventRecord, Int>()

    fun reset(nowElapsed: Long, tracker: UsageSessionTracker) {
        wall = null
        elapsed = null
        seenTail.clear()
        tracker.reset(nowElapsed)
    }

    fun queryWindow(nowWall: Long, nowElapsed: Long, tracker: UsageSessionTracker): Pair<Long, Boolean> {
        val oldWall = wall
        val oldElapsed = elapsed
        val clockChanged = oldWall != null && oldElapsed != null &&
            kotlin.math.abs((nowWall - oldWall) - (nowElapsed - oldElapsed)) > 5_000L
        if (clockChanged) reset(nowElapsed, tracker)
        val prevWall = wall
        val initial = prevWall == null
        val begin = if (prevWall != null) (prevWall - overlapMillis).coerceAtLeast(0L)
            else (nowWall - 24 * 60 * 60_000L).coerceAtLeast(0L)
        return begin to initial
    }

    fun consume(
        events: List<UsageEventRecord>?,
        nowWall: Long,
        nowElapsed: Long,
        begin: Long,
        initial: Boolean,
        tracker: UsageSessionTracker
    ) {
        val prevElapsed = elapsed
        val cutoff = nowWall - overlapMillis
        if (events != null) {
            val alreadySeen = seenTail.toMutableMap()
            val nextTail = mutableMapOf<UsageEventRecord, Int>()
            val windowSpan = (nowWall - begin).coerceAtLeast(0L)
            for (ev in events) {
                if (ev.timeStamp >= cutoff) {
                    nextTail[ev] = (nextTail[ev] ?: 0) + 1
                }
                val remaining = alreadySeen[ev] ?: 0
                if (remaining > 0) {
                    alreadySeen[ev] = remaining - 1
                    continue
                }
                val at = if (initial) {
                    nowElapsed
                } else {
                    val raw = nowElapsed - (nowWall - ev.timeStamp).coerceIn(0L, windowSpan)
                    if (prevElapsed != null) raw.coerceIn(prevElapsed, nowElapsed) else raw
                }
                if (ev.isForeground) tracker.foreground(ev.packageName, at)
                else tracker.background(ev.packageName, at)
            }
            seenTail.clear()
            seenTail.putAll(nextTail)
        } else {
            seenTail.entries.removeAll { it.key.timeStamp < cutoff }
        }
        wall = nowWall
        elapsed = nowElapsed
    }
}
