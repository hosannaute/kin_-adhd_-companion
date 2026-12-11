package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MinutesPicker(value: String, onChange: (String) -> Unit, presets: List<Int>, label: String, maxMinutes: Int = 180) {
    var custom by rememberSaveable { mutableStateOf(value.toIntOrNull() !in presets) }
    val chipColors = sanctuaryFilterChipColors()
    Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        presets.forEach { amount ->
            val isSelected = !custom && value == amount.toString()
            FilterChip(
                selected = isSelected,
                onClick = { custom = false; onChange(amount.toString()) },
                label = { Text("$amount m") },
                shape = RoundedCornerShape(999.dp),
                colors = chipColors,
                border = sanctuaryFilterChipBorder(isSelected)
            )
        }
        FilterChip(
            selected = custom,
            onClick = { custom = true },
            label = { Text("Custom") },
            shape = RoundedCornerShape(999.dp),
            colors = chipColors,
            border = sanctuaryFilterChipBorder(custom)
        )
    }
    if (custom) {
        OutlinedTextField(
            value = value,
            onValueChange = { onChange(it.filter(Char::isDigit).take(maxMinutes.toString().length)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("$label (1–$maxMinutes)") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            isError = value.toIntOrNull() !in 1..maxMinutes,
            supportingText = { Text("Choose 1–$maxMinutes minutes") }
        )
    }
}

@Composable
fun ChoiceList(label: String, selected: String, choices: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val palette = KinPalette.current
    Box(Modifier.fillMaxWidth()) {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.78f)),
            modifier = Modifier.fillMaxWidth().testTag("choice:$label")
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp).heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(selected, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
                Icon(Icons.Outlined.ExpandMore, null, Modifier.padding(start = 8.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 280.dp)) {
            choices.forEach { (id, title) ->
                DropdownMenuItem(
                    text = { Text(title) },
                    modifier = Modifier.testTag("option:$label:$id"),
                    onClick = { onSelect(id); open = false }
                )
            }
        }
    }
}
