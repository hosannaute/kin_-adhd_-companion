package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kin.data.*
import app.kin.domain.*
import app.kin.services.BreakNotifications

private enum class BreakConfirmStep { NONE, SNOOZE, STOP }

@Composable
fun BreakPromptPanel(
    value: BreakSession,
    pref: UserPreferences,
    stage: Evolution,
    snoozed: Boolean = false,
    maxHeight: Float = 560f,
    pausedFocusRemainingMillis: Long? = null,
    onStart: () -> Unit,
    onSnooze: () -> Unit,
    onStop: () -> Unit
) {
    var confirmStep by remember(value.id, value.revision, snoozed) { mutableStateOf(BreakConfirmStep.NONE) }
    val isFocusBreak = value.isFocusBreak()

    val tone = when (confirmStep) {
        BreakConfirmStep.STOP -> SanctuaryWindowTone.TERRACOTTA
        BreakConfirmStep.SNOOZE -> SanctuaryWindowTone.AMBER
        BreakConfirmStep.NONE -> if (snoozed) SanctuaryWindowTone.AMBER else SanctuaryWindowTone.FOREST
    }
    val badge = when (confirmStep) {
        BreakConfirmStep.STOP -> "-${Rewards.BREAK_STOP_PENALTY} XP TO ${pref.name.uppercase()}"
        BreakConfirmStep.SNOOZE -> "CHECK IN"
        BreakConfirmStep.NONE -> when {
            isFocusBreak -> "FOCUS BREAK COMPLETE"
            snoozed -> "SNOOZED"
            else -> "BREAK COMPLETE"
        }
    }
    val headline = when (confirmStep) {
        BreakConfirmStep.STOP, BreakConfirmStep.SNOOZE -> "Are you sure?"
        BreakConfirmStep.NONE -> when {
            isFocusBreak -> "Time to return to focus"
            snoozed -> if (value.remainingMillis / 60_000 == 5L) "Five more minutes" else "${value.remainingMillis / 60_000} more minutes"
            else -> "Your break is over"
        }
    }
    val mood = when (confirmStep) {
        BreakConfirmStep.STOP, BreakConfirmStep.SNOOZE -> CreatureMood.THINKING
        BreakConfirmStep.NONE -> CreatureMood.WAVING
    }

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight.dp)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        SanctuaryOverlayWindow(
            title = headline,
            badge = badge,
            tone = tone,
            stage = stage,
            reducedMotion = pref.reducedMotion,
            mood = mood,
            companionSize = if (confirmStep == BreakConfirmStep.NONE) 66.dp else 56.dp
        ) {
            when (confirmStep) {
                BreakConfirmStep.NONE -> {
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, KinPalette.current.cardBorder.copy(alpha = 0.65f))
                    ) {
                        Column(
                            Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                if (isFocusBreak) "PAUSED FOCUS SESSION" else "NEXT ADVENTURE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                value.taskTitle,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                            if (isFocusBreak && pausedFocusRemainingMillis != null) {
                                Text(
                                    "${BreakNotifications.format(pausedFocusRemainingMillis)} remaining in focus",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else if (value.goalTitle.isNotBlank()) {
                                Text(
                                    value.goalTitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                    Text(
                        if (isFocusBreak) {
                            val remMins = ((pausedFocusRemainingMillis ?: 60_000L) / 60_000L).toInt().coerceAtLeast(1)
                            BreakPolicy.focusBreakOverMessage(value.taskTitle, remMins)
                        } else {
                            BreakPolicy.message(value.taskTitle, value.goalTitle, value.snoozeCount, pref.reminderStyle)
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ForestPrimaryButton(
                        label = if (isFocusBreak) "Return to focus" else "Start task",
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = onStart
                    )
                    if (isFocusBreak) {
                        Text(
                            "Mid-focus breaks can't be snoozed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (!snoozed && AlertPolicy.canSnooze(value.snoozeCount, pref.snoozeLimit)) {
                        SanctuaryOutlinedButton(
                            label = "Snooze ${pref.snoozeMinutes} min",
                            onClick = { confirmStep = BreakConfirmStep.SNOOZE },
                            height = 46.dp
                        )
                    } else if (!snoozed && !AlertPolicy.canSnooze(value.snoozeCount, pref.snoozeLimit)) {
                        Text(
                            "Your snooze limit is reached. Choose a focus duration or end the break.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TextButton(
                        onClick = { confirmStep = BreakConfirmStep.STOP },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Stop break", color = MaterialTheme.colorScheme.error)
                    }
                }

                BreakConfirmStep.SNOOZE -> {
                    Text(
                        "Snoozing adds ${pref.snoozeMinutes} more minutes before returning to \"${value.taskTitle}\". Ready to start one tiny step instead?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ForestPrimaryButton(
                        label = "Start task instead",
                        onClick = onStart
                    )
                    SanctuaryOutlinedButton(
                        label = "Yes, snooze ${pref.snoozeMinutes} min",
                        onClick = { confirmStep = BreakConfirmStep.NONE; onSnooze() },
                        height = 46.dp
                    )
                    TextButton(
                        onClick = { confirmStep = BreakConfirmStep.NONE },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Go back")
                    }
                }

                BreakConfirmStep.STOP -> {
                    XpBadge("-${Rewards.BREAK_STOP_PENALTY} XP to ${pref.name}", positive = false, modifier = Modifier.align(Alignment.CenterHorizontally))
                    Text(
                        if (isFocusBreak) {
                            "Stopping this mid-focus break will also end your paused focus session for \"${value.taskTitle}\" and reduce ${pref.name}'s XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                        } else {
                            "Stopping this break without starting your task will reduce ${pref.name}'s XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ForestPrimaryButton(
                        label = if (isFocusBreak) "Protect XP · Return to focus" else "Protect XP · Start task",
                        onClick = onStart
                    )
                    Button(
                        onClick = { confirmStep = BreakConfirmStep.NONE; onStop() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    ) {
                        Text("Yes, stop break (-${Rewards.BREAK_STOP_PENALTY} XP)")
                    }
                    TextButton(
                        onClick = { confirmStep = BreakConfirmStep.NONE },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Go back")
                    }
                }
            }
        }
    }
}

@Composable
fun BreakCountdownPanel(
    value: BreakSession,
    left: Long,
    pref: UserPreferences,
    stage: Evolution,
    onOpen: () -> Unit,
    onPause: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        shadowElevation = 10.dp,
        border = BorderStroke(1.2.dp, Color(0xFFE0BE75).copy(alpha = 0.65f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompanionMedallion(stage, pref.reducedMotion, size = 48.dp, mood = CreatureMood.WAVING)
                Column {
                    Text(
                        when {
                            value.phase == "PAUSED" -> "Break paused"
                            value.isFocusBreak() -> "Mid-focus break"
                            else -> "Scrolling break"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        BreakNotifications.format(left),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!value.isFocusBreak()) {
                    SanctuaryOutlinedButton(
                        label = if (value.phase == "PAUSED") "Resume" else "Pause",
                        onClick = onPause,
                        modifier = Modifier.weight(1f),
                        height = 40.dp
                    )
                }
                ForestPrimaryButton(
                    label = "Open KIN",
                    onClick = onOpen,
                    modifier = Modifier.weight(1f),
                    height = 40.dp
                )
            }
        }
    }
}
