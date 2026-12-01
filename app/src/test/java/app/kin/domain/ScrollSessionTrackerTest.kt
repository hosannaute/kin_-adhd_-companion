package app.kin.domain

import org.junit.Assert.*
import org.junit.Test

class ScrollSessionTrackerTest {
    private val tenMinutes = 10 * 60_000L
    private val ending = setOf("app.kin.companion", "com.android.launcher3")
    private val passthrough = setOf("com.android.systemui", "com.google.android.inputmethod.latin")
    private val ignoredScroll = ending + passthrough

    @Test fun triggersAlertAfterContinuousScrollingPastThreshold() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        for (minute in 0 until 10) {
            assertNull(tracker.onScroll("com.instagram.android", minute * 60_000L, true, emptySet(), ignoredScroll))
        }
        assertNull(tracker.onScroll("com.instagram.android", tenMinutes - 1_000L, true, emptySet(), ignoredScroll))
        val alert = tracker.onScroll("com.instagram.android", tenMinutes, true, emptySet(), ignoredScroll)
        assertNotNull(alert)
        assertEquals("com.instagram.android", alert!!.packageName)
        assertEquals(10, alert.elapsedMinutes)
        assertTrue(alert.scrollCount >= 5)
    }

    @Test fun requiresMinimumScrollEventsSoStaticReadingDoesNotAlert() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        assertNull(tracker.onScroll("com.example.reader", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.example.reader", 100_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.checkAlert(tenMinutes + 5_000L))
    }

    @Test fun respectsSelectedAppsModeWhenAllAppsIsOff() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 3)
        val selected = setOf("com.zhiliaoapp.musically")
        assertNull(tracker.onScroll("com.other.app", 0L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.other.app", 30_000L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.other.app", 70_000L, false, selected, ignoredScroll))

        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 100_000L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 130_000L, false, selected, ignoredScroll))
        val alert = tracker.onScroll("com.zhiliaoapp.musically", 160_000L, false, selected, ignoredScroll)
        assertNotNull(alert)
        assertEquals("com.zhiliaoapp.musically", alert!!.packageName)
    }

    @Test fun respectsExcludedAppsWhenAllAppsIsOn() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        val excluded = setOf("com.amazon.kindle")
        assertNull(tracker.onScroll("com.amazon.kindle", 0L, true, emptySet(), ignoredScroll, excluded))
        assertNull(tracker.onScroll("com.amazon.kindle", 30_000L, true, emptySet(), ignoredScroll, excluded))
        assertNull(tracker.onScroll("com.amazon.kindle", 90_000L, true, emptySet(), ignoredScroll, excluded))
    }

    @Test fun ignoresKinAndSystemPackages() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        assertNull(tracker.onScroll("app.kin.companion", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("app.kin.companion", 70_000L, true, emptySet(), ignoredScroll))
    }

    @Test fun keyboardAndSystemUiPassthroughDoNotResetActiveScrollSession() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        for (minute in 0..8) {
            assertNull(tracker.onScroll("com.instagram.android", minute * 60_000L, true, emptySet(), ignoredScroll))
        }
        // Opening keyboard to comment or pulling down notification shade must not wipe progress.
        tracker.onWindowChanged("com.google.android.inputmethod.latin", 8 * 60_000L + 10_000L, ending, passthrough)
        tracker.onWindowChanged("com.android.systemui", 8 * 60_000L + 20_000L, ending, passthrough)
        assertTrue(tracker.activeElapsedMillis(9 * 60_000L) >= 9 * 60_000L)
        val alert = tracker.onScroll("com.instagram.android", tenMinutes, true, emptySet(), ignoredScroll)
        assertNotNull(alert)
        assertEquals(10, alert!!.elapsedMinutes)
    }

    @Test fun watchingThreeMinuteVideoBetweenSwipesDoesNotResetSession() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 10_000L, true, emptySet(), ignoredScroll))
        // User watches a 3-minute TikTok without swiping, then swipes again.
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 3 * 60_000L + 10_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 6 * 60_000L + 20_000L, true, emptySet(), ignoredScroll))
        val alert = tracker.onScroll("com.zhiliaoapp.musically", tenMinutes, true, emptySet(), ignoredScroll)
        assertNotNull(alert)
        assertEquals(10, alert!!.elapsedMinutes)
    }

    @Test fun switchingAppsOrLauncherOrLongInactivityResetsScrollTimer() {
        val tracker = ScrollSessionTracker(thresholdMillis = 120_000L, minScrollEvents = 3, inactivityResetMillis = 60_000L)
        tracker.onScroll("com.app.a", 0L, true, emptySet(), ignoredScroll)
        tracker.onScroll("com.app.a", 30_000L, true, emptySet(), ignoredScroll)
        tracker.onWindowChanged("com.app.b", 40_000L, ending, passthrough)
        assertEquals(0L, tracker.activeElapsedMillis(45_000L))

        tracker.onScroll("com.app.a", 50_000L, true, emptySet(), ignoredScroll)
        tracker.onWindowChanged("com.android.launcher3", 60_000L, ending, passthrough)
        assertEquals(0L, tracker.activeElapsedMillis(65_000L))

        tracker.onScroll("com.app.a", 100_000L, true, emptySet(), ignoredScroll)
        tracker.onScroll("com.app.a", 130_000L, true, emptySet(), ignoredScroll)
        // Gap > inactivityResetMillis (60s) resets the session.
        assertNull(tracker.onScroll("com.app.a", 250_000L, true, emptySet(), ignoredScroll))
        assertEquals(0L, tracker.activeElapsedMillis(250_000L))
    }

    @Test fun pendingAlertDoesNotDoubleFireUntilDismissedOrSnoozed() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        tracker.onScroll("com.app.feed", 0L, true, emptySet(), ignoredScroll)
        assertNotNull(tracker.onScroll("com.app.feed", 60_000L, true, emptySet(), ignoredScroll))
        // While alert is showing, further events/checks must not double-fire.
        assertNull(tracker.onScroll("com.app.feed", 65_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.checkAlert(70_000L))

        // Dismiss applies a shorter 5-minute grace period.
        tracker.dismiss(70_000L, 5)
        for (min in 2..5) {
            assertNull(tracker.onScroll("com.app.feed", min * 60_000L, true, emptySet(), ignoredScroll))
        }
        assertNull(tracker.onScroll("com.app.feed", 369_000L, true, emptySet(), ignoredScroll))
        assertNotNull(tracker.onScroll("com.app.feed", 370_000L, true, emptySet(), ignoredScroll))
    }

    @Test fun snoozeSuppressesAlertsForTenMinutes() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        tracker.onScroll("com.app.feed", 0L, true, emptySet(), ignoredScroll)
        assertNotNull(tracker.onScroll("com.app.feed", 60_000L, true, emptySet(), ignoredScroll))
        tracker.snooze(60_000L, 10)
        // Continuous scrolling throughout the 10-minute snooze stays suppressed until 660_000ms.
        for (sec in 120..600 step 60) {
            assertNull(tracker.onScroll("com.app.feed", sec * 1_000L, true, emptySet(), ignoredScroll))
        }
        assertNull(tracker.onScroll("com.app.feed", 659_000L, true, emptySet(), ignoredScroll))
        assertNotNull(tracker.onScroll("com.app.feed", 660_000L, true, emptySet(), ignoredScroll))
    }
}
