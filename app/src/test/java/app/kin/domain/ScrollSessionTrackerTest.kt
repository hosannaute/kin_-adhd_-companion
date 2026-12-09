package app.kin.domain

import org.junit.Assert.*
import org.junit.Test

class ScrollSessionTrackerTest {
    private val tenMinutes = 10 * 60_000L
    private val ending = setOf("com.android.launcher3")
    private val passthrough = setOf("app.kin.companion", "com.android.systemui", "com.google.android.inputmethod.latin")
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

    @Test fun requiresMinimumScrollEventsForLongLimitsSoStaticReadingDoesNotAlert() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        assertNull(tracker.onScroll("com.example.reader", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.example.reader", 100_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.checkAlert(tenMinutes + 5_000L))
    }

    @Test fun shortOneMinuteLimitTriggersWithJustTwoSwipes() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 5)
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 30_000L, true, emptySet(), ignoredScroll))
        val alert = tracker.checkAlert(60_000L)
        assertNotNull(alert)
        assertEquals(1, alert!!.elapsedMinutes)
    }

    @Test fun respectsSelectedAppsModeWhenAllAppsIsOff() {
        val tracker = ScrollSessionTracker(thresholdMillis = 180_000L, minScrollEvents = 3)
        val selected = setOf("com.zhiliaoapp.musically")
        assertNull(tracker.onScroll("com.other.app", 0L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.other.app", 60_000L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.other.app", 190_000L, false, selected, ignoredScroll))

        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 200_000L, false, selected, ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 290_000L, false, selected, ignoredScroll))
        val alert = tracker.onScroll("com.zhiliaoapp.musically", 380_000L, false, selected, ignoredScroll)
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

    @Test fun ignoresKinAndSystemPackagesOnScroll() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        assertNull(tracker.onScroll("app.kin.companion", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("app.kin.companion", 70_000L, true, emptySet(), ignoredScroll))
    }

    @Test fun kinOverlayKeyboardAndSystemUiWindowEventsNeverResetActiveScrollSession() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 5)
        for (minute in 0..8) {
            assertNull(tracker.onScroll("com.instagram.android", minute * 60_000L, true, emptySet(), ignoredScroll))
        }
        // KIN overlay window events, keyboard comments, and notification shade must not wipe progress.
        tracker.onWindowChanged("app.kin.companion", 8 * 60_000L + 5_000L, ending, passthrough)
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
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 3 * 60_000L + 10_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.zhiliaoapp.musically", 6 * 60_000L + 20_000L, true, emptySet(), ignoredScroll))
        val alert = tracker.onScroll("com.zhiliaoapp.musically", tenMinutes, true, emptySet(), ignoredScroll)
        assertNotNull(alert)
        assertEquals(10, alert!!.elapsedMinutes)
    }

    @Test fun updatingThresholdInPlacePreservesActiveSession() {
        val tracker = ScrollSessionTracker(thresholdMillis = tenMinutes, minScrollEvents = 3)
        assertNull(tracker.onScroll("com.instagram.android", 0L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.instagram.android", 60_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.instagram.android", 120_000L, true, emptySet(), ignoredScroll))
        tracker.setThresholdMillis(5 * 60_000L)
        val alert = tracker.checkAlert(5 * 60_000L)
        assertNotNull(alert)
        assertEquals(5, alert!!.elapsedMinutes)
    }

    @Test fun switchingAppsOrLauncherOrLongInactivityResetsScrollTimer() {
        val tracker = ScrollSessionTracker(thresholdMillis = 180_000L, minScrollEvents = 3, inactivityResetMillis = 60_000L)
        tracker.onScroll("com.app.a", 0L, true, emptySet(), ignoredScroll)
        tracker.onScroll("com.app.a", 30_000L, true, emptySet(), ignoredScroll)
        tracker.onWindowChanged("com.app.b", 40_000L, ending, passthrough)
        assertEquals(0L, tracker.activeElapsedMillis(45_000L))

        tracker.onScroll("com.app.a", 50_000L, true, emptySet(), ignoredScroll)
        tracker.onWindowChanged("com.android.launcher3", 60_000L, ending, passthrough)
        assertEquals(0L, tracker.activeElapsedMillis(65_000L))

        tracker.onScroll("com.app.a", 100_000L, true, emptySet(), ignoredScroll)
        tracker.onScroll("com.app.a", 130_000L, true, emptySet(), ignoredScroll)
        assertNull(tracker.onScroll("com.app.a", 250_000L, true, emptySet(), ignoredScroll))
        assertEquals(0L, tracker.activeElapsedMillis(250_000L))
    }

    @Test fun pendingAlertStaysLockedUntilUserSnoozesOrResets() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2)
        tracker.onScroll("com.app.feed", 0L, true, emptySet(), ignoredScroll)
        assertNotNull(tracker.onScroll("com.app.feed", 60_000L, true, emptySet(), ignoredScroll))
        // While alert is showing, further events/checks must not double-fire.
        assertNull(tracker.onScroll("com.app.feed", 65_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.checkAlert(70_000L))

        // Snooze suppresses for 5 minutes, then fires again after 5 minutes of scrolling.
        tracker.snooze(70_000L, 5)
        for (min in 2..5) {
            assertNull(tracker.onScroll("com.app.feed", min * 60_000L, true, emptySet(), ignoredScroll))
        }
        assertNull(tracker.onScroll("com.app.feed", 369_000L, true, emptySet(), ignoredScroll))
        assertNotNull(tracker.onScroll("com.app.feed", 370_000L, true, emptySet(), ignoredScroll))
    }

    @Test fun idleTrackerEnforcesTwoSnoozeLimitUntilResetAll() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2, maxIdleSnoozes = 2)
        assertTrue(tracker.canSnooze())
        tracker.snooze(10_000L, 5)
        assertTrue(tracker.canSnooze())
        assertEquals(1, tracker.snoozesUsed)
        tracker.snooze(400_000L, 5)
        assertFalse(tracker.canSnooze())
        assertEquals(2, tracker.snoozesUsed)
        tracker.resetAll(500_000L)
        assertTrue(tracker.canSnooze())
        assertEquals(0, tracker.snoozesUsed)
    }

    @Test fun resetClearsActiveStreakWithoutResettingSnoozeCount() {
        val tracker = ScrollSessionTracker(thresholdMillis = 60_000L, minScrollEvents = 2, maxIdleSnoozes = 2)
        tracker.snooze(10_000L, 5)
        assertEquals(1, tracker.snoozesUsed)
        tracker.reset(20_000L)
        assertEquals(1, tracker.snoozesUsed)
        assertNull(tracker.onScroll("com.instagram.android", 30_000L, true, emptySet(), ignoredScroll))
        assertNull(tracker.onScroll("com.instagram.android", 95_000L, true, emptySet(), ignoredScroll))
        tracker.resetAll(100_000L)
        assertEquals(0, tracker.snoozesUsed)
        assertTrue(tracker.canSnooze())
    }

    @Test fun focusGuardTriggersAfterTwelveSecondsAndThreeScrollEvents() {
        val guard = FocusScrollGuardTracker()
        guard.bindSession(1L, 0L)
        assertNull(guard.onScroll("com.instagram.android", 0L, ignoredScroll))
        assertNull(guard.onScroll("com.instagram.android", 6_000L, ignoredScroll))
        assertNull(guard.onScroll("com.instagram.android", 11_999L, ignoredScroll))
        val alert = guard.onScroll("com.instagram.android", 12_000L, ignoredScroll)
        assertNotNull(alert)
        assertEquals("com.instagram.android", alert!!.packageName)
        assertTrue(alert.elapsedSeconds >= 12)
        assertEquals(1, guard.catchCount)
    }

    @Test fun focusGuardDoesNotTriggerWithFewerThanThreeScrollEvents() {
        val guard = FocusScrollGuardTracker()
        guard.bindSession(1L, 0L)
        assertNull(guard.onScroll("com.example.reader", 0L, ignoredScroll))
        assertNull(guard.onScroll("com.example.reader", 5_000L, ignoredScroll))
        assertNull(guard.checkAlert(20_000L))
        assertEquals(0, guard.catchCount)
    }

    @Test fun focusGuardSessionAllowlistSuppressesUntilNewFocusSession() {
        val guard = FocusScrollGuardTracker()
        guard.bindSession(10L, 0L)
        guard.allowAppForSession("com.docs.app", 1_000L)
        assertTrue(guard.isAppAllowed("com.docs.app"))
        assertNull(guard.onScroll("com.docs.app", 2_000L, ignoredScroll))
        assertNull(guard.onScroll("com.docs.app", 10_000L, ignoredScroll))
        assertNull(guard.onScroll("com.docs.app", 20_000L, ignoredScroll))

        guard.bindSession(11L, 30_000L)
        assertFalse(guard.isAppAllowed("com.docs.app"))
        assertNull(guard.onScroll("com.docs.app", 30_000L, ignoredScroll))
        assertNull(guard.onScroll("com.docs.app", 36_000L, ignoredScroll))
        val alert = guard.onScroll("com.docs.app", 42_500L, ignoredScroll)
        assertNotNull(alert)
        assertEquals(1, guard.catchCount)
    }

    @Test fun focusGuardIncrementsCatchCountAndAppliesThirtySecondCooldown() {
        val guard = FocusScrollGuardTracker()
        guard.bindSession(2L, 0L)
        guard.onScroll("com.reddit.frontpage", 0L, ignoredScroll)
        guard.onScroll("com.reddit.frontpage", 6_000L, ignoredScroll)
        assertNotNull(guard.onScroll("com.reddit.frontpage", 12_500L, ignoredScroll))
        assertEquals(1, guard.catchCount)

        guard.cooldownAfterAction(13_000L)
        guard.onScroll("com.reddit.frontpage", 20_000L, ignoredScroll)
        guard.onScroll("com.reddit.frontpage", 28_000L, ignoredScroll)
        assertNull(guard.onScroll("com.reddit.frontpage", 42_999L, ignoredScroll))

        val secondCatch = guard.onScroll("com.reddit.frontpage", 43_000L, ignoredScroll)
        assertNotNull(secondCatch)
        assertEquals(2, guard.catchCount)
    }

    @Test fun focusGuardRespectsSelectedAppsWhenMonitorAllAppsIsFalse() {
        val guard = FocusScrollGuardTracker()
        val selected = setOf("com.instagram.android")
        guard.bindSession(5L, 0L)
        assertNull(guard.onScroll("com.example.docs", 0L, ignoredScroll, monitorAllApps = false, selectedApps = selected))
        assertNull(guard.onScroll("com.example.docs", 6_000L, ignoredScroll, monitorAllApps = false, selectedApps = selected))
        assertNull(guard.onScroll("com.example.docs", 15_000L, ignoredScroll, monitorAllApps = false, selectedApps = selected))
        assertNull(guard.checkAlert(20_000L))
        assertEquals(0, guard.catchCount)

        assertNull(guard.onScroll("com.instagram.android", 21_000L, ignoredScroll, monitorAllApps = false, selectedApps = selected))
        assertNull(guard.onScroll("com.instagram.android", 27_000L, ignoredScroll, monitorAllApps = false, selectedApps = selected))
        val alert = guard.onScroll("com.instagram.android", 34_000L, ignoredScroll, monitorAllApps = false, selectedApps = selected)
        assertNotNull(alert)
        assertEquals("com.instagram.android", alert!!.packageName)
        assertEquals(1, guard.catchCount)
    }

    @Test fun focusGuardDeactivatesAndResetsWhenFocusSessionUnbinds() {
        val guard = FocusScrollGuardTracker()
        guard.bindSession(9L, 0L)
        guard.onScroll("com.instagram.android", 0L, ignoredScroll)
        guard.onScroll("com.instagram.android", 6_000L, ignoredScroll)
        assertNotNull(guard.onScroll("com.instagram.android", 12_500L, ignoredScroll))
        assertEquals(1, guard.catchCount)

        guard.bindSession(null, 20_000L)
        assertEquals(0, guard.catchCount)
        assertNull(guard.checkAlert(35_000L))
    }
}
