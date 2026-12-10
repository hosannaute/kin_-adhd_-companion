package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.domain.FocusClock
import app.kin.domain.Rewards
import app.kin.services.BreakNotifications

@Composable
fun TimerBubble(
    focus: Boolean,
    paused: Boolean,
    due: Boolean,
    remaining: Long,
    stage: Evolution,
    onTap: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onDrop: () -> Unit,
    widthDp: Float = 116f,
    heightDp: Float = 64f,
    pauseRemainingMillis: Long? = null
) {
    val bgBrush = when {
        due -> Brush.horizontalGradient(listOf(Color(0xFF5C2B29), Color(0xFF3A1A18)))
        focus -> Brush.horizontalGradient(listOf(Color(0xFF214231), Color(0xFF13281D)))
        else -> Brush.horizontalGradient(listOf(Color(0xFF4D3922), Color(0xFF2C2014)))
    }
    val borderColor = when {
        due -> Color(0xFFE0978E)
        focus -> Color(0xFF88A98E)
        else -> Color(0xFFE0BE75)
    }
    val pillShape = RoundedCornerShape(24.dp)
    Surface(
        Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(pillShape)
            .background(bgBrush, pillShape)
            .semantics {
                contentDescription = if (focus) "Open focus timer" else "Open break timer"
                stateDescription = if (due) "Break over" else "${BreakNotifications.format(remaining)}${
                    if (paused) pauseRemainingMillis?.let { ", paused, auto-resumes in ${BreakNotifications.format(it)}" } ?: ", paused"
                    else ""
                }"
            }
            .clickable(onClick = onTap)
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = onDrop, onDragCancel = onDrop) { change, amount ->
                    change.consume()
                    onDrag(amount.x, amount.y)
                }
            },
        shape = pillShape,
        color = Color.Transparent,
        shadowElevation = 8.dp,
        border = BorderStroke(1.3.dp, borderColor.copy(alpha = 0.78f))
    ) {
        Row(
            Modifier.clearAndSetSemantics { }.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            CompanionArt(stage, true, Modifier.size(38.dp), if (focus) CreatureMood.SLEEPING else CreatureMood.WAVING)
            Column {
                Text(
                    if (due) "RETURN" else if (paused) "PAUSED" else if (focus) "FOCUS" else "BREAK",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (due) Color(0xFFF5C8C2) else Color(0xFFD6E3D7)
                )
                Text(
                    if (due) "00:00" else BreakNotifications.format(remaining),
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    color = if (due) Color(0xFFFFD8D3) else Color(0xFFF8F7F2),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private enum class TimerControlStep { MAIN, CONFIRM_STOP_BREAK, CONFIRM_FINISH_FOCUS, PICK_FOCUS_BREAK }

@Composable
fun TimerControls(
    focus: Boolean,
    paused: Boolean,
    title: String,
    remaining: Long,
    maxHeight: Float,
    focusDurationMillis: Long = 0L,
    companionName: String = "Lumi",
    isFocusBreak: Boolean = false,
    canTakeFocusBreak: Boolean = false,
    pauseRemainingMillis: Long? = null,
    onCollapse: () -> Unit,
    onPause: () -> Unit,
    onStart: () -> Unit,
    onTakeFocusBreak: (Int) -> Unit = {},
    onStop: () -> Unit,
    stage: Evolution = Evolution.CURIOUS,
    reducedMotion: Boolean = false,
    errorMessage: String? = null
) {
    var step by remember(focus, title, isFocusBreak) { mutableStateOf(TimerControlStep.MAIN) }
    var selectedBreakMinutes by remember(focus, title) { mutableIntStateOf(5) }

    val tone = when (step) {
        TimerControlStep.CONFIRM_STOP_BREAK, TimerControlStep.CONFIRM_FINISH_FOCUS -> SanctuaryWindowTone.TERRACOTTA
        TimerControlStep.PICK_FOCUS_BREAK -> SanctuaryWindowTone.AMBER
        TimerControlStep.MAIN -> if (focus) SanctuaryWindowTone.FOREST else SanctuaryWindowTone.AMBER
    }
    val windowTitle = when (step) {
        TimerControlStep.CONFIRM_STOP_BREAK, TimerControlStep.CONFIRM_FINISH_FOCUS -> "Are you sure?"
        TimerControlStep.PICK_FOCUS_BREAK -> "Mid-focus scrolling break"
        TimerControlStep.MAIN -> when {
            focus -> "Focus timer"
            isFocusBreak -> "Mid-focus break"
            else -> "Scrolling break"
        }
    }
    val badge = when (step) {
        TimerControlStep.CONFIRM_STOP_BREAK -> "-${Rewards.BREAK_STOP_PENALTY} XP CHECK IN"
        TimerControlStep.CONFIRM_FINISH_FOCUS -> "-${Rewards.FOCUS_CANCEL_PENALTY} XP CHECK IN"
        TimerControlStep.PICK_FOCUS_BREAK -> "MAX ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} MIN · 1 PER SESSION"
        TimerControlStep.MAIN -> when {
            paused && focus -> "PAUSED · MAX ${FocusClock.MAX_PAUSE_MINUTES}M"
            paused -> "BREAK PAUSED"
            focus -> "FOCUS ACTIVE"
            isFocusBreak -> "MID-FOCUS REST"
            else -> "TIMED BREAK"
        }
    }
    val mood = when (step) {
        TimerControlStep.CONFIRM_STOP_BREAK, TimerControlStep.CONFIRM_FINISH_FOCUS -> CreatureMood.THINKING
        TimerControlStep.PICK_FOCUS_BREAK -> CreatureMood.WAVING
        TimerControlStep.MAIN -> if (focus) CreatureMood.SLEEPING else CreatureMood.WAVING
    }

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight.dp)
            .verticalScroll(rememberScrollState())
    ) {
        SanctuaryOverlayWindow(
            title = windowTitle,
            subtitle = if (step == TimerControlStep.MAIN) title else null,
            badge = badge,
            tone = tone,
            stage = stage,
            reducedMotion = reducedMotion,
            mood = mood,
            companionSize = 56.dp,
            headerAction = if (step == TimerControlStep.MAIN) {
                {
                    TextButton(onClick = onCollapse) {
                        Text("Collapse", color = Color(0xFFF8F7F2), fontWeight = FontWeight.SemiBold)
                    }
                }
            } else null
        ) {
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            when (step) {
                TimerControlStep.CONFIRM_STOP_BREAK -> {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        XpBadge("-${Rewards.BREAK_STOP_PENALTY} XP to $companionName", positive = false)
                        Text(
                            if (isFocusBreak) {
                                "Ending this mid-focus break will also abandon your paused focus for \"$title\" and reduce $companionName's XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                            } else {
                                "Ending this break without starting \"$title\" will reduce $companionName's XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        ForestPrimaryButton(
                            label = if (isFocusBreak) "Protect XP · Return to focus" else "Protect XP · Start task",
                            onClick = { step = TimerControlStep.MAIN; onStart() }
                        )
                        Button(
                            onClick = { step = TimerControlStep.MAIN; onStop() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Yes, stop break (-${Rewards.BREAK_STOP_PENALTY} XP)")
                        }
                        TextButton(onClick = { step = TimerControlStep.MAIN }) { Text("Go back") }
                    }
                }

                TimerControlStep.CONFIRM_FINISH_FOCUS -> {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        XpBadge("-${Rewards.FOCUS_CANCEL_PENALTY} XP to $companionName", positive = false)
                        Text(
                            "Cancelling \"$title\" early stops the session and reduces $companionName's XP by ${Rewards.FOCUS_CANCEL_PENALTY} XP. Pause briefly or keep focusing to protect and grow your XP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        ForestPrimaryButton(
                            label = "Keep focusing",
                            onClick = { step = TimerControlStep.MAIN }
                        )
                        SanctuaryOutlinedButton(
                            label = "Yes, finish early (-${Rewards.FOCUS_CANCEL_PENALTY} XP)",
                            destructive = true,
                            onClick = { step = TimerControlStep.MAIN; onStop() }
                        )
                        TextButton(onClick = { step = TimerControlStep.MAIN }) { Text("Go back") }
                    }
                }

                TimerControlStep.PICK_FOCUS_BREAK -> {
                    Text(
                        "Max ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} min · 1 per session · no snooze. Your focus session pauses until this break ends.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SanctuarySegmentedTabs(
                        options = listOf(3 to "3m", 5 to "5m", 10 to "10m"),
                        selectedOption = selectedBreakMinutes,
                        onSelect = { selectedBreakMinutes = it }
                    )
                    ForestPrimaryButton(
                        label = "Start ${selectedBreakMinutes}m break",
                        leadingIcon = Icons.Outlined.Coffee,
                        onClick = {
                            step = TimerControlStep.MAIN
                            onTakeFocusBreak(selectedBreakMinutes)
                        }
                    )
                    TextButton(onClick = { step = TimerControlStep.MAIN }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Go back")
                    }
                }

                TimerControlStep.MAIN -> {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            BreakNotifications.format(remaining),
                            style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (focus && focusDurationMillis > 0L) {
                            XpBadge("+${Rewards.focusForMillis(focusDurationMillis)} XP")
                        }
                    }
                    if (paused) {
                        Text(
                            when {
                                focus && pauseRemainingMillis != null ->
                                    "Quick errand pause · auto-resumes in ${BreakNotifications.format(pauseRemainingMillis)}"
                                focus -> "Focus paused (max ${FocusClock.MAX_PAUSE_MINUTES}m)"
                                else -> "Break paused"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (focus) {
                            Text(
                                "Auto scroll detection stays active while paused. Use Scrolling break to pause scroll detection.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!focus && isFocusBreak) {
                        ForestPrimaryButton(
                            label = "Return to focus",
                            leadingIcon = Icons.Filled.PlayArrow,
                            onClick = onStart,
                            height = 48.dp
                        )
                    } else {
                        ForestPrimaryButton(
                            label = if (paused) "Resume" else "Pause",
                            leadingIcon = if (paused) Icons.Filled.PlayArrow else Icons.Outlined.Pause,
                            onClick = onPause,
                            height = 48.dp
                        )
                    }
                    if (focus && canTakeFocusBreak) {
                        SandSecondaryButton(
                            label = "Take a scrolling break (max 10m)",
                            leadingIcon = Icons.Outlined.Coffee,
                            onClick = { step = TimerControlStep.PICK_FOCUS_BREAK },
                            height = 46.dp
                        )
                    }
                    if (!focus && !isFocusBreak) {
                        SanctuaryOutlinedButton(
                            label = "Start task",
                            onClick = onStart,
                            height = 46.dp
                        )
                    }
                    TextButton(
                        onClick = { step = if (focus) TimerControlStep.CONFIRM_FINISH_FOCUS else TimerControlStep.CONFIRM_STOP_BREAK },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(if (focus) "Finish early" else "End break", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}
