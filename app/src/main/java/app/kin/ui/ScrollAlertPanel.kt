package app.kin.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.domain.Rewards
import app.kin.services.BreakNotifications

enum class ScrollAlertKind {
    IDLE,
    FOCUS_ACTIVE,
    FOCUS_PAUSED,
    BREAK_PAUSED,
    BREAK_DUE
}

private enum class FocusGuardSubStep {
    MAIN,
    PICK_BREAK,
    CONFIRM_WORK_APP,
    CONFIRM_CANCEL_FOCUS
}

@Composable
fun ScrollAlertPanel(
    companionName: String,
    appLabel: String,
    minutes: Int,
    seconds: Int = minutes * 60,
    stage: Evolution,
    reducedMotion: Boolean,
    isPreview: Boolean = false,
    maxHeight: Float = 560f,
    alertKind: ScrollAlertKind = ScrollAlertKind.IDLE,
    focusTaskTitle: String = "",
    focusRemainingMillis: Long = 0L,
    focusPauseRemainingMillis: Long? = null,
    focusCatchCount: Int = 0,
    canTakeFocusBreak: Boolean = false,
    canSnoozeIdle: Boolean = true,
    canAllowFocusWorkApp: Boolean = false,
    errorMessage: String? = null,
    onSetFocus: () -> Unit,
    onGoals: () -> Unit,
    onSnooze: () -> Unit,
    onClosePreview: () -> Unit = onSnooze,
    onExcludeApp: (() -> Unit)? = null,
    onReturnToFocus: () -> Unit = {},
    onTakeFocusBreak: (Int) -> Unit = {},
    onAllowFocusWorkApp: () -> Unit = {},
    onCancelFocus: () -> Unit = {},
    onResumePausedBreak: () -> Unit = {}
) {
    var confirmSnooze by remember(appLabel, minutes, seconds, isPreview, alertKind) { mutableStateOf(false) }
    var focusSubStep by remember(alertKind, appLabel, focusCatchCount, isPreview) { mutableStateOf(FocusGuardSubStep.MAIN) }
    var selectedBreakMinutes by remember(alertKind, focusCatchCount, isPreview) { mutableIntStateOf(5) }
    val palette = KinPalette.current

    val tone = when (alertKind) {
        ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
            FocusGuardSubStep.PICK_BREAK -> SanctuaryWindowTone.FOREST
            FocusGuardSubStep.CONFIRM_WORK_APP -> SanctuaryWindowTone.AMBER
            FocusGuardSubStep.MAIN, FocusGuardSubStep.CONFIRM_CANCEL_FOCUS -> SanctuaryWindowTone.TERRACOTTA
        }
        ScrollAlertKind.BREAK_DUE -> SanctuaryWindowTone.FOREST
        ScrollAlertKind.BREAK_PAUSED, ScrollAlertKind.IDLE -> SanctuaryWindowTone.AMBER
    }
    val badgeText = when {
        confirmSnooze -> "CHECK IN"
        alertKind == ScrollAlertKind.FOCUS_ACTIVE -> when (focusSubStep) {
            FocusGuardSubStep.PICK_BREAK -> "MID-FOCUS REST"
            FocusGuardSubStep.CONFIRM_WORK_APP -> "SESSION EXCEPTION"
            FocusGuardSubStep.CONFIRM_CANCEL_FOCUS -> "-${Rewards.FOCUS_CANCEL_PENALTY} XP CHECK IN"
            FocusGuardSubStep.MAIN -> "FOCUS GUARD"
        }
        alertKind == ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
            FocusGuardSubStep.PICK_BREAK -> "MID-FOCUS REST"
            FocusGuardSubStep.CONFIRM_WORK_APP -> "SESSION EXCEPTION"
            FocusGuardSubStep.CONFIRM_CANCEL_FOCUS -> "-${Rewards.FOCUS_CANCEL_PENALTY} XP CHECK IN"
            FocusGuardSubStep.MAIN -> "FOCUS PAUSED · SCROLL GUARD"
        }
        alertKind == ScrollAlertKind.BREAK_PAUSED -> "BREAK PAUSED · SCROLL GUARD"
        alertKind == ScrollAlertKind.BREAK_DUE -> "BREAK COMPLETE"
        else -> "SCROLL INTERRUPTED"
    }
    val headline = when {
        alertKind == ScrollAlertKind.FOCUS_ACTIVE || alertKind == ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
            FocusGuardSubStep.MAIN -> if (alertKind == ScrollAlertKind.FOCUS_PAUSED) "Your timer is paused — go back to work" else "You're scrolling instead of focusing"
            FocusGuardSubStep.PICK_BREAK -> "Take a quick scrolling break"
            FocusGuardSubStep.CONFIRM_WORK_APP -> if (appLabel.isNotBlank()) "Using $appLabel for focus?" else "Using this app for focus?"
            FocusGuardSubStep.CONFIRM_CANCEL_FOCUS -> "Cancel this session?"
        }
        alertKind == ScrollAlertKind.BREAK_PAUSED -> "Your break timer is paused"
        alertKind == ScrollAlertKind.BREAK_DUE -> "Your break is over"
        confirmSnooze -> "Are you sure?"
        minutes > 0 -> "You've been scrolling for more than $minutes min"
        else -> "You've been scrolling for ${seconds}s"
    }
    val mood = when {
        confirmSnooze || alertKind != ScrollAlertKind.IDLE -> CreatureMood.THINKING
        else -> CreatureMood.WAVING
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
            badge = badgeText,
            tone = tone,
            stage = stage,
            reducedMotion = reducedMotion,
            mood = mood,
            companionSize = if (confirmSnooze || focusSubStep != FocusGuardSubStep.MAIN) 56.dp else 64.dp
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
            when (alertKind) {
                ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
                    FocusGuardSubStep.MAIN -> {
                        val taskDisplay = focusTaskTitle.ifBlank { "Your focus session" }
                        val remDisplay = BreakNotifications.format(focusRemainingMillis)
                        val pauseMeta = if (alertKind == ScrollAlertKind.FOCUS_PAUSED && focusPauseRemainingMillis != null) {
                            " · pause left ${BreakNotifications.format(focusPauseRemainingMillis)}"
                        } else ""
                        val meta = if (appLabel.isNotBlank()) "$taskDisplay · $remDisplay left$pauseMeta · in $appLabel" else "$taskDisplay · $remDisplay left$pauseMeta"
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f)),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                meta,
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            XpBadge(
                                text = if (focusCatchCount >= 3) "-${Rewards.SCROLL_DRIFT_PENALTY} XP deducted · continued scrolling"
                                else "-${Rewards.FOCUS_CANCEL_PENALTY} XP if you keep scrolling or cancel",
                                positive = false
                            )
                        }
                        Text(
                            BreakPolicy.focusScrollGuardMessage(
                                focusTaskTitle,
                                appLabel,
                                focusCatchCount,
                                isPaused = alertKind == ScrollAlertKind.FOCUS_PAUSED
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForestPrimaryButton(
                            label = if (alertKind == ScrollAlertKind.FOCUS_PAUSED) "Resume work" else "Return to work",
                            leadingIcon = Icons.Filled.PlayArrow,
                            onClick = onReturnToFocus
                        )
                        if (canTakeFocusBreak) {
                            SandSecondaryButton(
                                label = "Take a scrolling break (max 10m)",
                                leadingIcon = Icons.Outlined.Coffee,
                                onClick = { focusSubStep = FocusGuardSubStep.PICK_BREAK }
                            )
                        } else {
                            Text(
                                "Scrolling break already used for this focus session (1/1). Finish this focus block first.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (isPreview) {
                            SanctuaryOutlinedButton(
                                label = "Close preview",
                                onClick = onClosePreview,
                                height = 44.dp
                            )
                        } else {
                            if (canAllowFocusWorkApp && appLabel.isNotBlank()) {
                                TextButton(
                                    onClick = { focusSubStep = FocusGuardSubStep.CONFIRM_WORK_APP },
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                ) {
                                    Text("This app is for my focus work", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            TextButton(
                                onClick = { focusSubStep = FocusGuardSubStep.CONFIRM_CANCEL_FOCUS },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    "Cancel session (-${Rewards.FOCUS_CANCEL_PENALTY} XP)",
                                    color = MaterialTheme.colorScheme.error,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    FocusGuardSubStep.PICK_BREAK -> {
                        Text(
                            "Your focus timer pauses while you rest. Max ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} minutes, ${BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION} break per focus session, with no snooze.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SanctuarySegmentedTabs(
                            options = listOf(3 to "3m", 5 to "5m", 10 to "10m"),
                            selectedOption = selectedBreakMinutes,
                            onSelect = { selectedBreakMinutes = it }
                        )
                        ForestPrimaryButton(
                            label = "Start ${selectedBreakMinutes}m scrolling break",
                            leadingIcon = Icons.Outlined.Coffee,
                            onClick = {
                                focusSubStep = FocusGuardSubStep.MAIN
                                onTakeFocusBreak(selectedBreakMinutes)
                            }
                        )
                        TextButton(
                            onClick = { focusSubStep = FocusGuardSubStep.MAIN },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Go back")
                        }
                    }

                    FocusGuardSubStep.CONFIRM_WORK_APP -> {
                        Text(
                            "KIN will allow $appLabel without focus scroll check-ins for this focus session only. When this session ends, protection turns right back on.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForestPrimaryButton(
                            label = "Return to work instead",
                            leadingIcon = Icons.Filled.PlayArrow,
                            onClick = onReturnToFocus
                        )
                        SanctuaryOutlinedButton(
                            label = "Allow $appLabel for this session",
                            onClick = {
                                focusSubStep = FocusGuardSubStep.MAIN
                                onAllowFocusWorkApp()
                            },
                            height = 46.dp
                        )
                        TextButton(
                            onClick = { focusSubStep = FocusGuardSubStep.MAIN },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Go back")
                        }
                    }

                    FocusGuardSubStep.CONFIRM_CANCEL_FOCUS -> {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            XpBadge("-${Rewards.FOCUS_CANCEL_PENALTY} XP to $companionName", positive = false)
                        }
                        Text(
                            "Cancelling \"${focusTaskTitle.ifBlank { "this session" }}\" stops your timer and deducts ${Rewards.FOCUS_CANCEL_PENALTY} XP from $companionName. Return to work to keep all your XP.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForestPrimaryButton(
                            label = "Protect XP · Return to work",
                            leadingIcon = Icons.Filled.PlayArrow,
                            onClick = onReturnToFocus
                        )
                        Button(
                            onClick = {
                                focusSubStep = FocusGuardSubStep.MAIN
                                onCancelFocus()
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Yes, cancel (-${Rewards.FOCUS_CANCEL_PENALTY} XP)")
                        }
                        TextButton(
                            onClick = { focusSubStep = FocusGuardSubStep.MAIN },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Go back")
                        }
                    }
                }

                ScrollAlertKind.BREAK_PAUSED -> {
                    if (appLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f)),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text(
                                "In $appLabel · $companionName is keeping track",
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        BreakPolicy.pausedBreakScrollMessage(focusTaskTitle.ifBlank { "your task" }),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ForestPrimaryButton(
                        label = "Resume break timer",
                        leadingIcon = Icons.Filled.PlayArrow,
                        onClick = onResumePausedBreak
                    )
                    SandSecondaryButton(
                        label = "Return to KIN",
                        onClick = onReturnToFocus
                    )
                    if (isPreview) {
                        SanctuaryOutlinedButton(
                            label = "Close preview",
                            onClick = onClosePreview,
                            height = 44.dp
                        )
                    }
                }

                ScrollAlertKind.BREAK_DUE -> Unit

                ScrollAlertKind.IDLE -> {
                    if (confirmSnooze) {
                        Text(
                            "5 more minutes of scrolling easily turns into 30. Set even a quick focus timer in KIN first — once it finishes, you can take a guilt-free timed scrolling break!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForestPrimaryButton(
                            label = "Set focus timer instead",
                            leadingIcon = Icons.Outlined.Timer,
                            onClick = { confirmSnooze = false; onSetFocus() }
                        )
                        SanctuaryOutlinedButton(
                            label = "Yes, snooze 5 min",
                            onClick = { confirmSnooze = false; onSnooze() },
                            height = 46.dp
                        )
                        TextButton(
                            onClick = { confirmSnooze = false },
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Text("Go back")
                        }
                    } else {
                        if (appLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f)),
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    "In $appLabel · $companionName is checking in",
                                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(
                            "Pause the scroll and set a focus timer in KIN. Once your focus timer finishes, you can reward yourself with a timed scrolling break!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        ForestPrimaryButton(
                            label = "Set a focus timer",
                            leadingIcon = Icons.Outlined.Timer,
                            onClick = onSetFocus
                        )
                        SandSecondaryButton(
                            label = "View my tasks & goals",
                            leadingIcon = Icons.Outlined.Flag,
                            onClick = onGoals
                        )
                        if (isPreview) {
                            SanctuaryOutlinedButton(
                                label = "Close preview",
                                onClick = onClosePreview,
                                height = 44.dp
                            )
                        } else if (canSnoozeIdle) {
                            SanctuaryOutlinedButton(
                                label = "Snooze 5 min",
                                onClick = { confirmSnooze = true },
                                height = 44.dp
                            )
                        } else {
                            Text(
                                "Idle scroll snooze limit reached (2/2). Set a focus timer or take a real rest away from scrolling.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (onExcludeApp != null && appLabel.isNotBlank() && !isPreview) {
                            TextButton(
                                onClick = onExcludeApp,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Icon(Icons.Outlined.VisibilityOff, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Don't alert in $appLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
