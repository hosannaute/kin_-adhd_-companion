package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.services.BreakNotifications

enum class ScrollAlertKind {
    IDLE,
    FOCUS_ACTIVE,
    FOCUS_PAUSED,
    BREAK_PAUSED
}

private enum class FocusGuardSubStep {
    MAIN,
    PICK_BREAK,
    CONFIRM_WORK_APP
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
    focusCatchCount: Int = 0,
    canTakeFocusBreak: Boolean = false,
    canSnoozeIdle: Boolean = true,
    onSetFocus: () -> Unit,
    onGoals: () -> Unit,
    onSnooze: () -> Unit,
    onClosePreview: () -> Unit = onSnooze,
    onExcludeApp: (() -> Unit)? = null,
    onReturnToFocus: () -> Unit = {},
    onTakeFocusBreak: (Int) -> Unit = {},
    onAllowFocusWorkApp: () -> Unit = {},
    onResumePausedBreak: () -> Unit = {}
) {
    var confirmSnooze by remember(appLabel, minutes, seconds, isPreview, alertKind) { mutableStateOf(false) }
    var focusSubStep by remember(alertKind, appLabel, focusCatchCount, isPreview) { mutableStateOf(FocusGuardSubStep.MAIN) }
    var selectedBreakMinutes by remember(alertKind, focusCatchCount, isPreview) { mutableIntStateOf(5) }
    val palette = KinPalette.current

    val borderColor = when (alertKind) {
        ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED -> MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
        ScrollAlertKind.BREAK_PAUSED, ScrollAlertKind.IDLE -> palette.warning.copy(alpha = 0.55f)
    }
    val headerTopColor = when {
        confirmSnooze -> palette.warningContainer
        alertKind == ScrollAlertKind.FOCUS_ACTIVE || alertKind == ScrollAlertKind.FOCUS_PAUSED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        else -> palette.warningContainer
    }

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(headerTopColor, MaterialTheme.colorScheme.surface)))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val badgeIcon = when {
                    confirmSnooze -> Icons.Outlined.Snooze
                    alertKind == ScrollAlertKind.FOCUS_ACTIVE || alertKind == ScrollAlertKind.FOCUS_PAUSED -> Icons.Outlined.VisibilityOff
                    else -> Icons.Outlined.TouchApp
                }
                val badgeText = when {
                    confirmSnooze -> "CHECK IN"
                    alertKind == ScrollAlertKind.FOCUS_ACTIVE -> "FOCUS GUARD"
                    alertKind == ScrollAlertKind.FOCUS_PAUSED -> "FOCUS PAUSED · SCROLL GUARD"
                    alertKind == ScrollAlertKind.BREAK_PAUSED -> "BREAK PAUSED · SCROLL GUARD"
                    else -> "SCROLL INTERRUPTED"
                }
                val badgeTint = if (alertKind == ScrollAlertKind.FOCUS_ACTIVE || alertKind == ScrollAlertKind.FOCUS_PAUSED) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    palette.warningOnContainer
                }
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(badgeIcon, null, Modifier.size(14.dp), tint = badgeTint)
                        Text(badgeText, style = MaterialTheme.typography.labelSmall, color = badgeTint)
                    }
                }
                val headline = when {
                    alertKind == ScrollAlertKind.FOCUS_ACTIVE || alertKind == ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
                        FocusGuardSubStep.MAIN -> if (alertKind == ScrollAlertKind.FOCUS_PAUSED) "Your focus is paused — let's not drift" else "You're scrolling instead of focusing"
                        FocusGuardSubStep.PICK_BREAK -> "Take a quick scrolling break"
                        FocusGuardSubStep.CONFIRM_WORK_APP -> if (appLabel.isNotBlank()) "Using $appLabel for focus?" else "Using this app for focus?"
                    }
                    alertKind == ScrollAlertKind.BREAK_PAUSED -> "Your break timer is paused"
                    confirmSnooze -> "Are you sure?"
                    minutes > 0 -> "You've been scrolling for more than $minutes min"
                    else -> "You've been scrolling for ${seconds}s"
                }
                Text(
                    headline,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val mood = when {
                    confirmSnooze || alertKind != ScrollAlertKind.IDLE -> CreatureMood.THINKING
                    else -> CreatureMood.WAVING
                }
                CompanionArt(
                    stage,
                    reducedMotion,
                    Modifier.fillMaxWidth().height(if (confirmSnooze || focusSubStep != FocusGuardSubStep.MAIN) 108.dp else 126.dp),
                    mood
                )
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (alertKind) {
                    ScrollAlertKind.FOCUS_ACTIVE, ScrollAlertKind.FOCUS_PAUSED -> when (focusSubStep) {
                        FocusGuardSubStep.MAIN -> {
                            val taskDisplay = focusTaskTitle.ifBlank { "Your focus session" }
                            val remDisplay = BreakNotifications.format(focusRemainingMillis)
                            val meta = if (appLabel.isNotBlank()) "$taskDisplay · $remDisplay left · in $appLabel" else "$taskDisplay · $remDisplay left"
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                                Text(
                                    meta,
                                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                textAlign = TextAlign.Center
                            )
                            ForestPrimaryButton(
                                label = if (alertKind == ScrollAlertKind.FOCUS_PAUSED) "Resume Focus" else "Return to Focus",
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
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (isPreview) {
                                OutlinedButton(
                                    onClick = onClosePreview,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                ) {
                                    Text("Close preview")
                                }
                            } else if (appLabel.isNotBlank()) {
                                TextButton(onClick = { focusSubStep = FocusGuardSubStep.CONFIRM_WORK_APP }) {
                                    Text("This app is for my focus work", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        FocusGuardSubStep.PICK_BREAK -> {
                            Text(
                                "Your focus timer pauses while you rest. Max ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} minutes, ${BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION} break per focus session, with no snooze.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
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
                            TextButton(onClick = { focusSubStep = FocusGuardSubStep.MAIN }) {
                                Text("Go back")
                            }
                        }

                        FocusGuardSubStep.CONFIRM_WORK_APP -> {
                            Text(
                                "KIN will allow $appLabel without focus scroll check-ins for this focus session only. When this session ends, protection turns right back on.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            ForestPrimaryButton(
                                label = "Return to Focus instead",
                                leadingIcon = Icons.Filled.PlayArrow,
                                onClick = onReturnToFocus
                            )
                            OutlinedButton(
                                onClick = {
                                    focusSubStep = FocusGuardSubStep.MAIN
                                    onAllowFocusWorkApp()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                            ) {
                                Text("Allow $appLabel for this session", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            TextButton(onClick = { focusSubStep = FocusGuardSubStep.MAIN }) {
                                Text("Go back")
                            }
                        }
                    }

                    ScrollAlertKind.BREAK_PAUSED -> {
                        if (appLabel.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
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
                            textAlign = TextAlign.Center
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
                            OutlinedButton(
                                onClick = onClosePreview,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            ) {
                                Text("Close preview")
                            }
                        }
                    }

                    ScrollAlertKind.IDLE -> {
                        if (confirmSnooze) {
                            Text(
                                "5 more minutes of scrolling easily turns into 30. Set even a quick focus timer in KIN first — once it finishes, you can take a guilt-free timed scrolling break!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            ForestPrimaryButton(
                                label = "Set focus timer instead",
                                leadingIcon = Icons.Outlined.Timer,
                                onClick = { confirmSnooze = false; onSetFocus() }
                            )
                            OutlinedButton(
                                onClick = { confirmSnooze = false; onSnooze() },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                            ) {
                                Text("Yes, snooze 5 min")
                            }
                            TextButton(onClick = { confirmSnooze = false }) {
                                Text("Go back")
                            }
                        } else {
                            if (appLabel.isNotBlank()) {
                                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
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
                                textAlign = TextAlign.Center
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
                                OutlinedButton(
                                    onClick = onClosePreview,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                ) {
                                    Text("Close preview")
                                }
                            } else if (canSnoozeIdle) {
                                OutlinedButton(
                                    onClick = { confirmSnooze = true },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                                ) {
                                    Text("Snooze 5 min")
                                }
                            } else {
                                Text(
                                    "Idle scroll snooze limit reached (2/2). Set a focus timer or take a real rest away from scrolling.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                            if (onExcludeApp != null && appLabel.isNotBlank() && !isPreview) {
                                TextButton(onClick = onExcludeApp) {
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
}
