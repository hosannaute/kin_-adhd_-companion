package app.kin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.kin.data.*
import app.kin.features.KinViewModel

@Composable
fun TaskSteps(vm: KinViewModel, task: Task, steps: List<Subtask>) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Subtask?>(null) }
    if (steps.isNotEmpty()) {
        Text("Small steps · ${steps.count { it.completed }}/${steps.size}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        (if (expanded) steps else steps.take(3)).forEach { step ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = step.completed,
                    onCheckedChange = { checked -> vm.action { vm.repository.updateStep(step.id, completed = checked) } },
                    modifier = Modifier.semantics { contentDescription = "Complete step ${step.title}" },
                    enabled = !task.resolved,
                    colors = CheckboxDefaults.colors(checkedColor = KinPalette.current.forestStart)
                )
                Text(step.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                if (!task.resolved) IconButton(onClick = { editing = step }) { Icon(Icons.Outlined.Edit, "Edit step ${step.title}") }
            }
        }
        if (steps.size > 3) TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Show fewer steps" else "Show all ${steps.size} steps") }
    }
    if (!task.resolved) TextButton(onClick = { adding = true }) { Icon(Icons.Outlined.Add, null); Text(" Add a small step") }
    if (adding || editing != null) {
        val step = editing
        var title by remember(step?.id) { mutableStateOf(step?.title ?: "") }
        SanctuaryDialog(
            title = if (step == null) "One small step" else "Edit small step",
            subtitle = "Keep steps tiny and concrete.",
            onDismiss = { adding = false; editing = null },
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryOutlinedButton(
                        label = "Cancel",
                        onClick = { adding = false; editing = null },
                        modifier = Modifier.weight(1f),
                        height = 44.dp
                    )
                    ForestPrimaryButton(
                        label = "Save step",
                        enabled = title.isNotBlank(),
                        onClick = {
                            vm.action {
                                if (step == null) vm.repository.addSteps(task.id, listOf(title)) else vm.repository.updateStep(step.id, title = title)
                                adding = false; editing = null
                            }
                        },
                        modifier = Modifier.weight(1f),
                        height = 44.dp
                    )
                }
            }
        ) {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(300) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Step name") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp)
            )
            if (step != null) {
                SanctuaryOutlinedButton(
                    label = "Delete step",
                    destructive = true,
                    onClick = { vm.action { vm.repository.deleteStep(step.id); editing = null } },
                    height = 42.dp
                )
            }
        }
    }
}

@Composable
fun TaskOptions(
    vm: KinViewModel,
    task: Task,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onSmaller: () -> Unit,
    openFocus: () -> Unit
) {
    var skipping by remember(task.id) { mutableStateOf(false) }
    if (skipping) {
        SanctuaryDialog(
            title = "Skip this occurrence?",
            tone = SanctuaryWindowTone.AMBER,
            onDismiss = { skipping = false },
            actions = {
                ForestPrimaryButton(
                    label = "Skip occurrence",
                    onClick = { vm.action { vm.repository.skipTask(task.id); onDismiss() } },
                    height = 46.dp
                )
                SanctuaryOutlinedButton(
                    label = "Keep it",
                    onClick = { skipping = false },
                    height = 44.dp
                )
            }
        ) {
            Text(
                if (task.repeatRule == "NONE") "This adventure will move to Completed as skipped. No XP is awarded."
                else "Only this occurrence is skipped. The next future date will be created. No XP is awarded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        SanctuaryDialog(
            title = task.title,
            subtitle = "Choose a gentle next action",
            onDismiss = onDismiss,
            actions = {
                SanctuaryOutlinedButton(label = "Close", onClick = onDismiss, height = 44.dp)
            }
        ) {
            if (task.resolved) {
                Text(
                    "This adventure is already ${if (task.skipped) "skipped" else "completed"}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                ForestPrimaryButton(
                    label = "Start focus",
                    onClick = { vm.reminderStart(task.id); onDismiss(); openFocus() },
                    height = 46.dp
                )
                SanctuaryOutlinedButton(
                    label = "Mark as completed",
                    leadingIcon = Icons.Filled.Check,
                    onClick = { vm.action { vm.repository.completeTask(task.id); onDismiss() } },
                    height = 44.dp
                )
                SandSecondaryButton(
                    label = "Snooze for 10 minutes",
                    onClick = { vm.action { vm.repository.snooze(task.id); onDismiss() } },
                    height = 44.dp
                )
                SanctuaryOutlinedButton(label = "Make it smaller", onClick = onSmaller, height = 44.dp)
                SanctuaryOutlinedButton(label = "Reschedule or edit", onClick = onEdit, height = 44.dp)
                TextButton(
                    onClick = { skipping = true },
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Skip this occurrence", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
