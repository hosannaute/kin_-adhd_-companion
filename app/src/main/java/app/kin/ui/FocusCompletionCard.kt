package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kin.data.FocusSession
import app.kin.domain.Evolution
import app.kin.domain.Rewards

@Composable
fun FocusCompletionCard(
    session: FocusSession,
    onStop: () -> Unit,
    onBreak: () -> Unit,
    stage: Evolution = Evolution.BABY,
    reducedMotion: Boolean = false
) {
    val palette = KinPalette.current
    val earnedXp = Rewards.focusForMillis(session.durationMillis)
    val mins = (session.durationMillis / 60_000L).coerceAtLeast(1)
    val (headerGradient, borderAccent, _) = sanctuaryWindowColors(SanctuaryWindowTone.FOREST)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.2.dp, borderAccent.copy(alpha = 0.6f))
    ) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(headerGradient))
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompanionMedallion(stage, reducedMotion, size = 66.dp, mood = CreatureMood.CELEBRATING)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Congratulations!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFF8F7F2)
                    )
                    Text(
                        "Focus complete · +$earnedXp XP",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color(0xFFF2CD6B),
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "$mins min focused · Longer sessions earn more XP",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFD6E3D7)
                    )
                }
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (session.taskId != null) "${session.taskTitle} is ticked and moved to Completed! Your progress is saved. You can stop here or enjoy a break."
                    else "You made time for ${session.taskTitle}. Your progress is saved. You can stop here or enjoy a break.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ForestPrimaryButton(
                    label = "Take a break",
                    leadingIcon = Icons.Outlined.Coffee,
                    onClick = onBreak
                )
                SandSecondaryButton(
                    label = "Stop",
                    onClick = onStop
                )
            }
        }
    }
}

@Composable
fun FocusCompletionOverlayPanel(
    session: FocusSession,
    companionName: String,
    stage: Evolution,
    reducedMotion: Boolean,
    maxHeight: Float = 560f,
    onBreak: () -> Unit,
    onStop: () -> Unit
) {
    val earnedXp = Rewards.focusForMillis(session.durationMillis)
    val mins = (session.durationMillis / 60_000L).coerceAtLeast(1)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(max = maxHeight.dp)
            .verticalScroll(rememberScrollState()),
        contentAlignment = Alignment.Center
    ) {
        SanctuaryOverlayWindow(
            title = "Congratulations!",
            subtitle = "Focus complete · $mins min",
            badge = "+$earnedXp XP EARNED",
            tone = SanctuaryWindowTone.FOREST,
            stage = stage,
            reducedMotion = reducedMotion,
            mood = CreatureMood.CELEBRATING,
            companionSize = 68.dp
        ) {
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
                        if (session.taskId != null) "TASK COMPLETED" else "COMPLETED FOCUS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(session.taskTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(
                        if (session.taskId != null) "${session.taskTitle} moved to Completed · $companionName grew stronger from your $mins-minute session!"
                        else "$companionName grew stronger from your $mins-minute focus!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            ForestPrimaryButton(
                label = "Take a break",
                leadingIcon = Icons.Outlined.Coffee,
                onClick = onBreak
            )
            SandSecondaryButton(
                label = "Done",
                onClick = onStop
            )
        }
    }
}
