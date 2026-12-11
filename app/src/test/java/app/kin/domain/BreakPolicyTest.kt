package app.kin.domain

import org.junit.Test
import org.junit.Assert.*

class BreakPolicyTest {
    @Test fun sameBootUsesElapsedTimeInsteadOfWallClock() {
        assertEquals(40_000L, BreakPolicy.remaining(60_000, 10_000, 2, 100_000, 30_000, 900_000, 2))
    }
    @Test fun elapsedExpiryClampsToZero() {
        assertEquals(0L, BreakPolicy.remaining(60_000, 10_000, 2, 100_000, 90_000, 1, 2))
    }
    @Test fun rebootRestoresTimeFromPersistedDeadline() {
        assertEquals(25_000L, BreakPolicy.remaining(60_000, 900_000, 2, 100_000, 1_000, 75_000, 3))
    }
    @Test fun rebootCannotExtendBreakPastItsSavedRemainingTime() {
        assertEquals(60_000L, BreakPolicy.remaining(60_000, 900_000, 2, 100_000, 1_000, 1, 3))
        assertEquals(0L, BreakPolicy.remaining(60_000, 900_000, 2, 100_000, 1_000, 120_000, 3))
    }
    @Test fun firstReminderNamesTheTaskAndSnoozingNamesTheGoal() {
        assertTrue(BreakPolicy.message("Open notes", "Graduate", 0).contains("Open notes"))
        assertTrue(BreakPolicy.message("Open notes", "Graduate", 1).contains("Graduate"))
        assertTrue(BreakPolicy.message("Open notes", "Graduate", 2).contains("Still want to achieve Graduate"))
        assertNotEquals(BreakPolicy.message("Open notes", "Graduate", 0), BreakPolicy.message("Open notes", "Graduate", 1))
    }
    @Test fun remindersStillWorkWithoutAPersonalGoal() {
        val text = BreakPolicy.message("Read one page", "", 3)
        assertTrue(text.contains("Read one page")); assertFalse(text.contains("null")); assertFalse(text.contains("achieve ?"))
    }
    @Test fun midFocusBreakConstantsAndFocusGuardMessagesWorkCorrectly() {
        assertEquals(10, BreakPolicy.MAX_FOCUS_BREAK_MINUTES)
        assertEquals(1, BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION)
        val over = BreakPolicy.focusBreakOverMessage("Study notes", 18)
        assertTrue(over.contains("Study notes"))
        assertTrue(over.contains("18 min"))

        val activeFirst = BreakPolicy.focusScrollGuardMessage("Study notes", "Reddit", 1, isPaused = false)
        assertTrue(activeFirst.contains("Study notes"))
        assertTrue(activeFirst.contains("Reddit"))
        assertTrue(activeFirst.contains("10 XP"))
        val activeSecond = BreakPolicy.focusScrollGuardMessage("Study notes", "Reddit", 2, isPaused = false)
        assertTrue(activeSecond.contains("#2"))
        assertTrue(activeSecond.contains("10 XP"))
        val activeThird = BreakPolicy.focusScrollGuardMessage("Study notes", "Reddit", 3, isPaused = false)
        assertTrue(activeThird.contains("-10 XP"))
        assertTrue(activeThird.contains("deducted"))
        val paused = BreakPolicy.focusScrollGuardMessage("Study notes", "", 1, isPaused = true)
        assertTrue(paused.contains("paused"))
        assertTrue(paused.contains("another app"))
        assertTrue(paused.contains("10 XP"))
        val pausedDrift = BreakPolicy.focusScrollGuardMessage("Study notes", "Instagram", 3, isPaused = true)
        assertTrue(pausedDrift.contains("paused"))
        assertTrue(pausedDrift.contains("-10 XP"))
        assertTrue(pausedDrift.contains("deducted"))
        val breakPaused = BreakPolicy.pausedBreakScrollMessage("Study notes")
        assertTrue(breakPaused.contains("Study notes"))
    }
}
