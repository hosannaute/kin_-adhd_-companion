package app.kin.domain

enum class BreakPhase { RUNNING, PAUSED, DUE, FOCUSING, COMPLETED, STOPPED }

object BreakPolicy {
    const val MAX_FOCUS_BREAK_MINUTES = 10
    const val MAX_FOCUS_BREAKS_PER_SESSION = 1

    fun remaining(remaining: Long, startedElapsed: Long, boot: Int, deadline: Long,
                  nowElapsed: Long, nowWall: Long, currentBoot: Int): Long =
        if (boot == currentBoot) FocusClock.remaining(remaining, startedElapsed, nowElapsed)
        else (deadline - nowWall).coerceIn(0, remaining.coerceAtLeast(0))

    fun message(task: String, goal: String, snoozes: Int, style: ReminderStyle = ReminderStyle.FIRM): String = when {
        snoozes > 0 && style == ReminderStyle.GENTLE -> if (goal.isBlank())
            "A small step on $task is still available. Take a breath and begin when you’re ready."
            else "Your goal, $goal, still matters. Return to $task with one small step when you’re ready."
        snoozes == 0 -> "Your break is over. Let's return to $task, one small step at a time."
        goal.isBlank() -> "Still want to make progress on $task? Let's give it five focused minutes when this break ends."
        snoozes == 1 -> "You said $goal matters to you. One small step on $task can move you closer."
        else -> "Still want to achieve $goal? Another snooze delays that next step. Let's start small with $task."
    }

    fun focusBreakOverMessage(task: String, remainingFocusMinutes: Int): String =
        "Your scrolling break is over. ${remainingFocusMinutes.coerceAtLeast(1)} min left on $task — let's jump right back in and protect your focus XP."

    fun focusScrollGuardMessage(task: String, appLabel: String, catches: Int, isPaused: Boolean): String {
        val where = if (appLabel.isBlank()) "another app" else appLabel
        return when {
            catches >= 3 && isPaused -> "You kept scrolling in $where while $task is paused, so -${Rewards.SCROLL_DRIFT_PENALTY} XP was deducted. Quick pause is for errands (max ${FocusClock.MAX_PAUSE_MINUTES} min), not scrolling — go back to work now to protect the rest of your XP."
            catches >= 3 -> "You kept scrolling in $where while $task is waiting, so -${Rewards.SCROLL_DRIFT_PENALTY} XP was deducted. Go back to work now to protect the rest of your XP."
            isPaused -> "Your timer for $task is paused for quick errands (max ${FocusClock.MAX_PAUSE_MINUTES} min), not scrolling in $where. Go back to work now or you'll lose ${Rewards.FOCUS_CANCEL_PENALTY} XP if you continue scrolling or cancel — or take a capped 10-minute scrolling break."
            catches <= 1 -> "You're scrolling in $where instead of working on $task. Go back to work now or you'll lose ${Rewards.FOCUS_CANCEL_PENALTY} XP if you continue scrolling or cancel — or take a timed break (max 10 min)."
            else -> "Gentle check-in #2: you're scrolling in $where again instead of $task. Return to work now — continuing to scroll or cancelling will cost you ${Rewards.FOCUS_CANCEL_PENALTY} XP."
        }
    }

    fun pausedBreakScrollMessage(task: String): String =
        "Your break timer is paused while scrolling. Resume your break timer so time stays honest, or return to $task now."
}
