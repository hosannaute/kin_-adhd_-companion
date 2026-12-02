package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import app.kin.domain.Evolution

@Composable
fun ScrollAlertPanel(
    companionName: String,
    appLabel: String,
    minutes: Int,
    stage: Evolution,
    reducedMotion: Boolean,
    isPreview: Boolean = false,
    maxHeight: Float = 560f,
    onSetFocus: () -> Unit,
    onGoals: () -> Unit,
    onSnooze: () -> Unit,
    onClosePreview: () -> Unit = onSnooze,
    onExcludeApp: (() -> Unit)? = null
) {
    var confirmSnooze by remember(appLabel, minutes, isPreview) { mutableStateOf(false) }
    val palette = KinPalette.current

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.55f))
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
                    .background(Brush.verticalGradient(listOf(palette.warningContainer, MaterialTheme.colorScheme.surface)))
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            if (confirmSnooze) Icons.Outlined.Snooze else Icons.Outlined.TouchApp,
                            null,
                            Modifier.size(14.dp),
                            tint = palette.warningOnContainer
                        )
                        Text(
                            if (confirmSnooze) "CHECK IN" else "SCROLL INTERRUPTED",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.warningOnContainer
                        )
                    }
                }
                Text(
                    if (confirmSnooze) "Are you sure?" else "You've been scrolling for more than $minutes min",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )
                CompanionArt(
                    stage,
                    reducedMotion,
                    Modifier.fillMaxWidth().height(if (confirmSnooze) 116.dp else 132.dp),
                    if (confirmSnooze) CreatureMood.THINKING else CreatureMood.WAVING
                )
            }

            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (confirmSnooze) {
                    Text(
                        "5 more minutes of scrolling easily turns into 30. Set even a quick focus timer in KIN first — once it finishes, you can take a guilt-free timed scrolling break!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { confirmSnooze = false; onSetFocus() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                    ) {
                        Icon(Icons.Outlined.Timer, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Set focus timer instead")
                    }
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
                    Button(
                        onClick = onSetFocus,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Outlined.Timer, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Set a focus timer")
                    }
                    FilledTonalButton(
                        onClick = onGoals,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                    ) {
                        Icon(Icons.Outlined.Flag, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("View my tasks & goals")
                    }
                    if (isPreview) {
                        OutlinedButton(
                            onClick = onClosePreview,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Text("Close preview")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { confirmSnooze = true },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                        ) {
                            Text("Snooze 5 min")
                        }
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
