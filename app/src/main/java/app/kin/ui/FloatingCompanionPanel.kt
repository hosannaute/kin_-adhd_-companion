package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Coffee
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kin.domain.Evolution
import kotlin.math.roundToInt

@Composable
// The overlay window wraps its content; containerSize is not the available screen size here.
@android.annotation.SuppressLint("ConfigurationScreenWidthHeight")
fun FloatingCompanionPanel(
    name: String,
    stage: Evolution,
    reduced: Boolean,
    expanded: Boolean,
    message: String,
    onToggle: () -> Unit,
    onDrag: (Int, Int) -> Unit,
    onDragEnd: () -> Unit,
    onBreak: () -> Unit,
    onScrolling: () -> Unit,
    onGoals: () -> Unit,
    onStop: () -> Unit
) {
    val configuration = LocalConfiguration.current
    Column(
        Modifier
            .width(if (expanded) minOf(316, configuration.screenWidthDp - 16).coerceAtLeast(160).dp else 102.dp)
            .heightIn(max = (configuration.screenHeightDp - 100).coerceAtLeast(240).dp)
            .padding(4.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompanionMedallion(
            stage = stage,
            reducedMotion = reduced,
            size = 80.dp,
            mood = CreatureMood.WAVING,
            modifier = Modifier
                .semantics { contentDescription = "$name, floating companion. Drag to move; tap to expand or collapse." }
                .pointerInput(Unit) {
                    detectDragGestures(onDragEnd = onDragEnd) { change, amount ->
                        change.consume()
                        onDrag(amount.x.roundToInt(), amount.y.roundToInt())
                    }
                }
                .clickable(onClick = onToggle)
        )
        if (expanded) {
            SanctuaryOverlayWindow(
                title = name,
                subtitle = stage.label,
                badge = "FLOATING COMPANION",
                tone = SanctuaryWindowTone.FOREST,
                stage = null
            ) {
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SandSecondaryButton(
                    label = "Taking a break · 10 min",
                    leadingIcon = Icons.Outlined.Coffee,
                    onClick = onBreak,
                    height = 44.dp
                )
                SanctuaryOutlinedButton(
                    label = "Just scrolling · remind later",
                    onClick = onScrolling,
                    height = 44.dp
                )
                ForestPrimaryButton(
                    label = "Return to my goals",
                    leadingIcon = Icons.Outlined.Flag,
                    onClick = onGoals,
                    height = 46.dp
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onToggle) { Text("Collapse") }
                    TextButton(onClick = onStop) { Text("Stop", color = MaterialTheme.colorScheme.error) }
                }
            }
        } else {
            Surface(
                onClick = onStop,
                shape = RoundedCornerShape(999.dp),
                color = Color(0xFF1A3728).copy(alpha = 0.94f),
                contentColor = Color(0xFFF8F7F2),
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, Color(0xFF88A98E).copy(alpha = 0.6f))
            ) {
                Text(
                    "Stop",
                    Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF8F7F2)
                )
            }
        }
    }
}
