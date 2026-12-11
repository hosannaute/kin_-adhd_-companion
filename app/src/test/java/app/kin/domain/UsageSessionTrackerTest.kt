package app.kin.domain

import org.junit.Assert.*
import org.junit.Test

class UsageSessionTrackerTest {
    private val selected = setOf("selected")
    @Test fun onlySelectedForegroundTimeTriggersACheckIn() {
        val t = UsageSessionTracker(60_000)
        t.foreground("other", 0)
        assertNull(t.prompt(120_000, selected))
        t.foreground("selected", 120_000)
        assertNull(t.prompt(179_999, selected))
        assertEquals("selected", t.prompt(180_000, selected))
    }
    @Test fun switchingAppsStartsANewSession() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.foreground("other", 50_000)
        t.foreground("selected", 100_000)
        assertNull(t.prompt(150_000, selected))
        assertEquals("selected", t.prompt(160_000, selected))
    }
    @Test fun sameAppActivityTransitionDoesNotResetProgress() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.background("selected", 40_000)
        t.foreground("selected", 40_100)
        assertNull(t.prompt(60_000, selected))
        assertEquals("selected", t.prompt(60_100, selected))
    }
    @Test fun backgroundTimeIsNotCounted() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.background("selected", 30_000)
        assertNull(t.prompt(3_600_000, selected))
        t.foreground("selected", 3_600_000)
        assertNull(t.prompt(3_630_000, selected))
    }
    @Test fun stalePauseFromAnotherAppDoesNotClearTheCurrentApp() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.background("previous", 1000)
        assertEquals("selected", t.prompt(60_000, selected))
    }
    @Test fun checkInsCannotRepeatDuringTheCooldown() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0)
        assertNotNull(t.prompt(60_000, selected))
        assertNull(t.prompt(120_000, selected))
        assertNull(t.prompt(659_999, selected))
        assertNotNull(t.prompt(660_000, selected))
    }
    @Test fun takingABreakSnoozesButKeepsTrackingTheCurrentApp() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.prompt(60_000, selected)
        t.takeBreak(60_000, 10)
        assertNull(t.prompt(659_999, selected))
        assertEquals("selected", t.prompt(660_000, selected))
    }
    @Test fun screenOffAndQuietHourResetDiscardUnobservedTime() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.reset(30_000)
        assertNull(t.prompt(3_600_000, selected))
        t.foreground("selected", 3_600_000)
        assertNull(t.prompt(3_659_999, selected))
    }
    @Test fun aShorterSnoozeCannotShortenTheGlobalCooldown() {
        val t = UsageSessionTracker(60_000)
        t.foreground("selected", 0); t.prompt(60_000, selected)
        t.takeBreak(60_000, 5)
        assertNull(t.prompt(360_000, selected))
        assertNotNull(t.prompt(660_000, selected))
    }
    @Test fun monitoringRequiresAPositiveThreshold() {
        assertThrows(IllegalArgumentException::class.java) { UsageSessionTracker(0) }
    }

    @Test fun cursorCatchesEventsStampedBehindWallClockWithoutDoubleCounting() {
        val tracker = UsageSessionTracker(60_000L)
        val cursor = UsageEventCursor(overlapMillis = 10_000L)
        val t0 = 1_000_000L
        val e0 = 10_000L

        val (b1, init1) = cursor.queryWindow(t0, e0, tracker)
        val kinFg = UsageEventRecord(t0 - 5_000L, true, "kin")
        cursor.consume(listOf(kinFg), t0, e0, b1, init1, tracker)
        assertNull(tracker.prompt(e0, selected))

        // App launches right after Poll 1, but Android 8 stamps event at t0 - 1800ms.
        val t2 = t0 + 15_000L
        val e2 = e0 + 15_000L
        val (b2, init2) = cursor.queryWindow(t2, e2, tracker)
        val selectedFg = UsageEventRecord(t0 - 1_800L, true, "selected")
        cursor.consume(listOf(kinFg, selectedFg), t2, e2, b2, init2, tracker)
        assertNull(tracker.prompt(e2, selected))

        // Subsequent polls return null (empty queryEvents on API 26); time continues accumulating.
        for (step in 2..4) {
            val tw = t0 + step * 15_000L
            val te = e0 + step * 15_000L
            val (b, init) = cursor.queryWindow(tw, te, tracker)
            cursor.consume(null, tw, te, b, init, tracker)
        }
        assertEquals("selected", tracker.prompt(e0 + 60_000L, selected))
    }

    @Test fun cursorSkipsAlreadyProcessedEventsInOverlapWindow() {
        val tracker = UsageSessionTracker(60_000L)
        val cursor = UsageEventCursor(overlapMillis = 10_000L)
        val t0 = 2_000_000L
        val e0 = 20_000L

        val evFg = UsageEventRecord(t0 - 2_000L, true, "selected")
        val evBg = UsageEventRecord(t0 - 1_000L, false, "selected")
        val (b1, init1) = cursor.queryWindow(t0, e0, tracker)
        cursor.consume(listOf(evFg, evBg), t0, e0, b1, init1, tracker)

        // Next poll 5s later still falls inside 10s overlap; already-seen bg must not clear a newer fg,
        // and already-seen fg alone must not re-select backgrounded app.
        val t2 = t0 + 5_000L
        val e2 = e0 + 5_000L
        val (b2, init2) = cursor.queryWindow(t2, e2, tracker)
        cursor.consume(listOf(evFg, evBg), t2, e2, b2, init2, tracker)
        assertNull(tracker.prompt(e0 + 70_000L, selected))
    }
}
