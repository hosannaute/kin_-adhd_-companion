package app.kin.data

import android.content.Context
import android.os.SystemClock
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.kin.services.Scheduler
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BreakPersistenceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val name = "kin-break-persistence.db"
    private lateinit var db: KinDatabase
    private lateinit var repo: KinRepository
    private lateinit var breaks: BreakRepository
    private val scheduler = Scheduler(context)
    private var wall = 2_000_000L
    private var elapsed = 10_000L
    private var boot = 7
    private val ids = mutableSetOf<Long>()
    private val focusIds = mutableSetOf<Long>()
    private fun open() {
        db = Room.databaseBuilder(context, KinDatabase::class.java, name).build()
        repo = KinRepository(context, db, scheduler)
        breaks = BreakRepository(context, db, scheduler, repo, { wall }, { elapsed }, boot)
    }
    @Before fun setup() { context.deleteDatabase(name); open() }
    @After fun cleanup() = runBlocking<Unit> {
        ids.forEach(scheduler::cancelBreak)
        focusIds.forEach {
            scheduler.cancelFocus(it)
            scheduler.cancelFocusPause(it)
        }
        db.dao().currentFocus()?.let {
            scheduler.cancelFocus(it.id)
            scheduler.cancelFocusPause(it.id)
        }
        db.close(); context.deleteDatabase(name)
    }
    private suspend fun begin(): BreakSession {
        repo.saveGoal(PersonalGoal(title = "Graduate", why = "A future I choose"))
        val goal = db.dao().goals().first().single()
        repo.saveTask(Task(title = "Open notes", goalId = goal.id))
        val task = db.dao().allTasks().single()
        return breaks.begin(task.id, goal.id, 120).also { ids += it.id }
    }
    @Test fun pausedBreakAndGoalSurviveDatabaseReopen() = runBlocking {
        val value = begin(); elapsed += 12_000; wall += 12_000
        assertTrue(breaks.pause(value.id, value.revision))
        val paused = db.dao().breakSession(value.id)!!
        db.close(); open()
        val restored = db.dao().currentBreak()!!
        assertEquals("Graduate", restored.goalTitle); assertEquals("Open notes", restored.taskTitle)
        assertEquals("PAUSED", restored.phase); assertEquals(paused.remainingMillis, breaks.remaining(restored))
        elapsed += 300_000; wall += 300_000
        assertEquals(paused.remainingMillis, breaks.remaining(restored))
        assertTrue(breaks.resume(restored.id, restored.revision))
        assertEquals(paused.remainingMillis, breaks.remaining(db.dao().currentBreak()!!))
    }
    @Test fun expiryAndRepeatedSnoozeActionsCannotExtendTheBreakTwice() = runBlocking {
        val value = begin(); elapsed += value.durationMillis; wall += value.durationMillis
        val due = breaks.refresh(value.id)!!
        assertEquals("DUE", due.phase)
        val results = coroutineScope { List(8) { async { breaks.snooze(due.id, due.revision) } }.awaitAll() }
        assertEquals(1, results.count { it })
        val snoozed = db.dao().currentBreak()!!
        assertEquals(1, snoozed.snoozeCount); assertEquals(300_000L, breaks.remaining(snoozed))
        assertFalse(breaks.stop(due.id, due.revision))
        assertNull(db.dao().companion().first())
    }
    @Test fun concurrentStartsCreateOnlyOneBreak() = runBlocking {
        repo.saveTask(Task(title = "Read")); val task = db.dao().allTasks().single()
        val results = coroutineScope { List(8) { async { runCatching { breaks.begin(task.id, null, 120) } } }.awaitAll() }
        assertEquals(1, results.count { it.isSuccess })
        results.mapNotNull { it.getOrNull() }.forEach { ids += it.id }
        assertNotNull(db.dao().currentBreak())
    }
    @Test fun chosenFocusDurationTransitionsAtomicallyAndRewardsOnlyOnce() = runBlocking {
        val value = begin()
        val results = coroutineScope { List(8) { async { runCatching { breaks.startFocus(value.id, value.revision, 5) } } }.awaitAll() }
        assertEquals(1, results.count { it.isSuccess })
        val id = results.first { it.isSuccess }.getOrThrow()
        focusIds += id
        val session = db.dao().session(id)!!
        assertEquals(300_000L, session.durationMillis)
        assertEquals("FOCUSING", db.dao().breakSession(value.id)!!.phase)
        assertEquals(id, db.dao().breakSession(value.id)!!.focusSessionId)
        assertFalse(breaks.snooze(value.id, value.revision))
        db.dao().updateSession(session.copy(remainingMillis = 1, startedElapsed = SystemClock.elapsedRealtime() - 100))
        coroutineScope { List(8) { async { repo.refreshFocus(id) } }.awaitAll() }
        assertEquals(15, db.dao().companion().first()!!.xp)
        assertEquals(1, db.dao().sessionCount().first())
        assertEquals("COMPLETED", db.dao().breakSession(value.id)!!.phase)
        assertTrue(db.dao().task(value.taskId!!)!!.completed)
    }
    @Test fun earlyFinishAndStopNeverRewardTheBreak() = runBlocking {
        val value = begin(); val id = breaks.startFocus(value.id, value.revision, 5); focusIds += id
        repo.stopFocus(id)
        assertEquals("STOPPED", db.dao().breakSession(value.id)!!.phase)
        assertNull(db.dao().companion().first())
        assertFalse(db.dao().session(id)!!.completed)
    }
    @Test fun rebootRestoresRemainingAndThenBecomesDue() = runBlocking {
        val value = begin(); wall += value.durationMillis / 2; elapsed = 1_000; boot = 8
        db.close(); open()
        val restored = breaks.refresh(value.id)!!
        assertEquals(8, restored.bootCount)
        assertEquals(value.durationMillis / 2, breaks.remaining(restored))
        wall += value.durationMillis; elapsed += value.durationMillis
        assertEquals("DUE", breaks.refresh(value.id)!!.phase)
    }
    @Test fun deletedTaskStopsItsBreakAndCannotStartFocus() = runBlocking {
        val value = begin()
        repo.deleteTask(value.taskId!!)
        assertEquals("STOPPED", breaks.refresh(value.id)!!.phase)
        assertTrue(runCatching { breaks.startFocus(value.id, value.revision, 5) }.isFailure)
        assertNull(db.dao().currentFocus())
    }
    @Test fun aReminderIsClaimedOnlyOncePerSnoozeRevision() = runBlocking {
        val value = begin(); elapsed += value.durationMillis; wall += value.durationMillis
        val due = breaks.refresh(value.id)!!
        val claims = coroutineScope { List(8) { async { breaks.claimReminder(due.id, due.revision) } }.awaitAll() }
        assertEquals(1, claims.count { it })
        assertTrue(breaks.snooze(due.id, due.revision))
        elapsed += 300_000; wall += 300_000
        val next = breaks.refresh(value.id)!!
        assertTrue(breaks.claimReminder(next.id, next.revision))
    }
    @Test fun stopWithPenaltyReducesCompanionXpAtomically() = runBlocking {
        db.dao().initCompanion(CompanionState(xp = 25))
        val value = begin()
        assertTrue(breaks.stop(value.id, value.revision, penalizeXp = true))
        assertFalse(breaks.stop(value.id, value.revision, penalizeXp = true))
        assertEquals(15, db.dao().companion().first()!!.xp)
    }

    @Test fun midFocusBreakPausesFocusEnforcesMaxTenMinutesAndOnePerSession() = runBlocking {
        repo.saveTask(Task(title = "Write essay"))
        val task = db.dao().allTasks().single()
        val focusId = repo.startFocus(25, task).also { focusIds += it }
        val started = db.dao().session(focusId)!!
        db.dao().updateSession(started.copy(startedElapsed = SystemClock.elapsedRealtime() - 60_000L))

        assertTrue(runCatching { breaks.beginFocusBreak(focusId, 11) }.isFailure)

        val focusBreak = breaks.beginFocusBreak(focusId, 10).also { ids += it.id }
        assertTrue(focusBreak.isFocusBreak())
        assertEquals(focusId, focusBreak.focusSessionId)
        assertEquals(600_000L, focusBreak.durationMillis)
        assertFalse(breaks.pause(focusBreak.id, focusBreak.revision))
        assertEquals("RUNNING", db.dao().breakSession(focusBreak.id)!!.phase)
        assertFalse(db.dao().session(focusId)!!.running)
        assertTrue(repo.remaining(db.dao().session(focusId)!!) in (23 * 60_000L + 50_000L)..(24 * 60_000L + 5_000L))
        assertEquals(1, db.dao().focusBreakCount(focusId))

        assertTrue(breaks.resumeFocusFromBreak(focusBreak.id, focusBreak.revision))
        assertTrue(db.dao().session(focusId)!!.running)
        assertTrue(runCatching { breaks.beginFocusBreak(focusId, 5) }.isFailure)
    }

    @Test fun resumingFocusDirectlyCompletesActiveMidFocusBreakWithoutDualTimers() = runBlocking {
        val focusId = repo.startFocus(15, null).also { focusIds += it }
        val focusBreak = breaks.beginFocusBreak(focusId, 5).also { ids += it.id }
        assertEquals("RUNNING", db.dao().breakSession(focusBreak.id)!!.phase)
        assertFalse(db.dao().session(focusId)!!.running)

        repo.resumeFocus(focusId)
        assertEquals("COMPLETED", db.dao().breakSession(focusBreak.id)!!.phase)
        assertNull(db.dao().currentBreak())
        assertTrue(db.dao().session(focusId)!!.running)
    }

    @Test fun pausedFocusStartedFromBreakResumesCleanlyDespiteFocusingBreakRow() = runBlocking {
        val started = begin()
        val focusId = breaks.startFocus(started.id, started.revision, 15).also { focusIds += it }
        assertEquals("FOCUSING", db.dao().breakSession(started.id)!!.phase)
        repo.pauseFocus(focusId)
        assertFalse(db.dao().session(focusId)!!.running)

        repo.resumeFocus(focusId)
        assertTrue(db.dao().session(focusId)!!.running)
        assertEquals("FOCUSING", db.dao().breakSession(started.id)!!.phase)
    }

    @Test fun midFocusBreakCannotBeSnoozedAndResumesExactFocusRemainingTime() = runBlocking {
        val focusId = repo.startFocus(20, null).also { focusIds += it }
        val started = db.dao().session(focusId)!!
        db.dao().updateSession(started.copy(startedElapsed = SystemClock.elapsedRealtime() - 120_000L))
        val expectedRange = (17 * 60_000L + 50_000L)..(18 * 60_000L + 5_000L)
        assertTrue(repo.remaining(db.dao().session(focusId)!!) in expectedRange)

        val focusBreak = breaks.beginFocusBreak(focusId, 5).also { ids += it.id }
        val pausedRemaining = db.dao().session(focusId)!!.remainingMillis
        assertTrue(pausedRemaining in expectedRange)
        elapsed += focusBreak.durationMillis; wall += focusBreak.durationMillis
        val due = breaks.refresh(focusBreak.id)!!
        assertEquals("DUE", due.phase)
        assertFalse(breaks.snooze(due.id, due.revision))

        assertTrue(breaks.resumeFocusFromBreak(due.id, due.revision))
        val resumedSession = db.dao().session(focusId)!!
        assertTrue(resumedSession.running)
        assertEquals(pausedRemaining, resumedSession.remainingMillis)
        assertEquals("COMPLETED", db.dao().breakSession(due.id)!!.phase)
    }

    @Test fun stoppingMidFocusBreakAbandonsFocusAndAppliesPenalty() = runBlocking {
        db.dao().initCompanion(CompanionState(xp = 30))
        val focusId = repo.startFocus(15, null).also { focusIds += it }
        val focusBreak = breaks.beginFocusBreak(focusId, 5).also { ids += it.id }

        assertTrue(breaks.stop(focusBreak.id, focusBreak.revision, penalizeXp = true))
        val endedSession = db.dao().session(focusId)!!
        assertTrue(endedSession.ended)
        assertFalse(endedSession.running)
        assertFalse(endedSession.completed)
        assertEquals("STOPPED", db.dao().breakSession(focusBreak.id)!!.phase)
        assertEquals(20, db.dao().companion().first()!!.xp)
    }

    @Test fun midFocusBreakWorksWithoutLinkedTask() = runBlocking {
        val focusId = repo.startFocus(10, null).also { focusIds += it }
        val focusBreak = breaks.beginFocusBreak(focusId, 3).also { ids += it.id }
        assertNull(focusBreak.taskId)
        assertEquals("A little time for you", focusBreak.taskTitle)

        elapsed += 180_000L; wall += 180_000L
        val refreshed = breaks.refresh(focusBreak.id)!!
        assertEquals("DUE", refreshed.phase)
    }

    @Test fun stopFocusWithPenaltyAndScrollDriftReduceCompanionXp() = runBlocking {
        db.dao().initCompanion(CompanionState(xp = 40))
        repo.saveTask(Task(title = "Study chapter"))
        val task = db.dao().allTasks().single()
        val focusId = repo.startFocus(15, task).also { focusIds += it }

        assertTrue(repo.penalizeScrollDrift(focusId))
        assertEquals(30, db.dao().companion().first()!!.xp)

        repo.stopFocus(focusId, penalizeXp = true)
        val stopped = db.dao().session(focusId)!!
        assertTrue(stopped.ended)
        assertFalse(stopped.completed)
        assertEquals(20, db.dao().companion().first()!!.xp)
        assertFalse(repo.penalizeScrollDrift(focusId))
    }

    @Test fun manualFocusPauseCapsAtTenMinutesAndAutoResumesPreservingRemainingTime() = runBlocking {
        var clockNow = 10_000L
        val clockRepo = KinRepository(context, db, scheduler, elapsedMillis = { clockNow })
        val focusId = clockRepo.startFocus(15, null).also { focusIds += it }

        clockNow += 120_000L
        clockRepo.pauseFocus(focusId)
        val paused = db.dao().session(focusId)!!
        assertFalse(paused.running)
        assertEquals(13 * 60_000L, paused.remainingMillis)
        assertEquals(app.kin.domain.FocusClock.MAX_PAUSE_MILLIS, clockRepo.pauseRemaining(paused))

        clockNow += 300_000L
        assertFalse(clockRepo.refreshFocus(focusId))
        val stillPaused = db.dao().session(focusId)!!
        assertFalse(stillPaused.running)
        assertEquals(300_000L, clockRepo.pauseRemaining(stillPaused))

        clockNow += 300_000L
        assertFalse(clockRepo.refreshFocus(focusId))
        val autoResumed = db.dao().session(focusId)!!
        assertTrue(autoResumed.running)
        assertFalse(autoResumed.ended)
        assertEquals(13 * 60_000L, autoResumed.remainingMillis)
        assertEquals(13 * 60_000L, clockRepo.remaining(autoResumed))
    }

    @Test fun midFocusScrollingBreakDoesNotTriggerTenMinuteErrandPauseAutoResume() = runBlocking {
        var clockNow = 10_000L
        val clockRepo = KinRepository(context, db, scheduler, elapsedMillis = { clockNow })
        val clockBreaks = BreakRepository(context, db, scheduler, clockRepo, { wall }, { clockNow }, boot)
        val focusId = clockRepo.startFocus(20, null).also { focusIds += it }

        clockNow += 60_000L
        val focusBreak = clockBreaks.beginFocusBreak(focusId, 5).also { ids += it.id }
        assertFalse(db.dao().session(focusId)!!.running)

        clockNow += 15 * 60_000L
        assertFalse(clockRepo.refreshFocus(focusId))
        assertEquals("DUE", clockBreaks.refresh(focusBreak.id)!!.phase)
        assertFalse(db.dao().session(focusId)!!.running)

        assertTrue(clockBreaks.resumeFocusFromBreak(focusBreak.id, focusBreak.revision))
        val resumed = db.dao().session(focusId)!!
        assertTrue(resumed.running)
        assertEquals(19 * 60_000L, resumed.remainingMillis)
    }
}
