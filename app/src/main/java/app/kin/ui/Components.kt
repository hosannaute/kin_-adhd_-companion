package app.kin.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kin.data.*
import app.kin.domain.*
import app.kin.features.KinViewModel
import java.time.*
import java.time.format.DateTimeFormatter

@Composable
fun PageTitle(
    title: String,
    subtitle: String,
    showSparkle: Boolean = false,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (showSparkle) {
                    KinSparkleIcon(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        size = 13.dp,
                        outlined = true
                    )
                }
            }
        }
        action?.invoke()
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = KinPalette.current
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.82f))
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
fun KinSparkleIcon(
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    outlined: Boolean = false
) {
    Canvas(modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        if (outlined) {
            drawPath(path, color = color, style = Stroke(width = w * 0.1f))
        } else {
            drawPath(path, color = color)
        }
    }
}

@Composable
fun ForestPrimaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    trailingChevron: Boolean = false,
    height: Dp = 52.dp
) {
    val palette = KinPalette.current
    val shape = RoundedCornerShape(999.dp)
    val brush = if (enabled) {
        Brush.horizontalGradient(listOf(palette.forestStart, palette.forestEnd))
    } else {
        Brush.horizontalGradient(
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceContainerHigh
            )
        )
    }
    val fg = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .background(brush, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = Color.Transparent,
        contentColor = fg
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = fg)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingChevron) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = fg
                )
            }
        }
    }
}

@Composable
fun SandSecondaryButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    containerColor: Color = KinPalette.current.sandContainer,
    contentColor: Color = KinPalette.current.sandOnContainer,
    iconTint: Color = KinPalette.current.sandIcon,
    height: Dp = 50.dp
) {
    val palette = KinPalette.current
    val shape = RoundedCornerShape(999.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f))
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(
                    leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (enabled) iconTint else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun <T> SanctuarySegmentedTabs(
    options: List<Pair<T, String>>,
    selectedOption: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = KinPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f))
    ) {
        Row(
            Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selectedOption
                val pillShape = RoundedCornerShape(999.dp)
                val bgModifier = if (isSelected) {
                    Modifier.background(
                        Brush.horizontalGradient(listOf(palette.forestStart, palette.forestEnd)),
                        pillShape
                    )
                } else {
                    Modifier.background(Color.Transparent, pillShape)
                }
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 42.dp)
                        .clip(pillShape)
                        .then(bgModifier)
                        .clickable { onSelect(value) }
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun SanctuarySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val palette = KinPalette.current
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = palette.forestStart,
            checkedBorderColor = Color.Transparent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = palette.stonePill,
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
fun XpBadge(
    text: String,
    modifier: Modifier = Modifier,
    positive: Boolean = true,
    darkStyle: Boolean = false
) {
    val palette = KinPalette.current
    val bg = when {
        !positive -> MaterialTheme.colorScheme.errorContainer
        darkStyle -> palette.xpDarkPill
        else -> palette.xpGoldContainer
    }
    val fg = when {
        !positive -> MaterialTheme.colorScheme.onErrorContainer
        darkStyle -> Color(0xFFF6F2E4)
        else -> palette.xpGoldOnContainer
    }
    val iconTint = when {
        !positive -> MaterialTheme.colorScheme.onErrorContainer
        darkStyle -> palette.xpGold
        else -> palette.xpGoldOnContainer
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(
            1.dp,
            (if (positive) palette.xpGold else MaterialTheme.colorScheme.error).copy(alpha = if (darkStyle) 0.35f else 0.25f)
        )
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                if (positive) Icons.Outlined.Spa else Icons.Outlined.WarningAmber,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(14.dp)
            )
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = fg)
        }
    }
}

@Composable
fun StatusPill(label: String, active: Boolean, modifier: Modifier = Modifier) {
    val bg = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
    val dot = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    Surface(modifier = modifier, shape = RoundedCornerShape(999.dp), color = bg) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.size(7.dp).clip(CircleShape).background(dot))
            Text(label, style = MaterialTheme.typography.labelMedium, color = fg, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun TaskRow(task: Task, complete: () -> Unit, edit: () -> Unit, start: () -> Unit, compact: Boolean = false) {
    val palette = KinPalette.current
    val priorityColor = when (task.priority) {
        2 -> palette.priorityHigh
        1 -> palette.priorityNormal
        else -> palette.priorityGentle
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.width(3.dp).height(34.dp).clip(RoundedCornerShape(99.dp)).background(if (task.resolved) MaterialTheme.colorScheme.outlineVariant else priorityColor))
        IconToggleButton(checked = task.completed, onCheckedChange = { if (!task.resolved) complete() }, enabled = !task.resolved) {
            Icon(if (task.completed) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                "Complete ${task.title}", tint = if (task.completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(task.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = if (task.resolved) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${task.minutes} min · ${task.category}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!task.resolved) {
                    Surface(shape = RoundedCornerShape(999.dp), color = palette.xpGoldContainer) {
                        Text("+${Rewards.task(task.minutes)} XP", Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = palette.xpGoldOnContainer)
                    }
                }
            }
            if (!compact) Text(Instant.ofEpochMilli(task.scheduledAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d · h:mm a")),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (task.skipped) Text("Skipped · no XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!compact && task.repeatRule != RepeatRule.NONE.name) Text("${RepeatRule.valueOf(task.repeatRule).label} · ${task.repeatZone}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (compact) IconButton(onClick = edit) { Icon(Icons.Outlined.ChevronRight, "Edit ${task.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
        else Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!task.resolved) FilledTonalIconButton(onClick = start, modifier = Modifier.size(44.dp)) { Icon(Icons.Outlined.PlayArrow, "Focus on ${task.title}") }
            IconButton(onClick = edit, modifier = Modifier.size(44.dp)) { Icon(Icons.Outlined.Edit, "Edit ${task.title}", modifier = Modifier.size(18.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaskEditor(task: Task?, goals: List<PersonalGoal>, onDismiss: () -> Unit, onSave: (Task) -> Unit,
               onDelete: (() -> Unit)? = null, onSnooze: (() -> Unit)? = null) {
    val context = LocalContext.current
    var title by remember { mutableStateOf(task?.title ?: "") }
    var description by remember { mutableStateOf(task?.description ?: "") }
    var category by remember { mutableStateOf(task?.category ?: "Personal") }
    var minutes by remember { mutableStateOf((task?.minutes ?: 15).toString()) }
    val zone = remember { task?.repeatZone?.takeIf { it.isNotBlank() }?.let(ZoneId::of) ?: ZoneId.systemDefault() }
    val scheduled = remember { Instant.ofEpochMilli(task?.scheduledAt ?: System.currentTimeMillis()).atZone(zone) }
    var date by remember { mutableStateOf(scheduled.toLocalDate()) }
    var time by remember { mutableStateOf(scheduled.toLocalTime().withSecond(0).withNano(0)) }
    var scheduleChanged by remember { mutableStateOf(task == null) }
    var repeat by remember { mutableStateOf(RepeatRule.valueOf(task?.repeatRule ?: "NONE")) }
    var priority by remember { mutableIntStateOf(task?.priority ?: 1) }
    var reminder by remember { mutableStateOf(task?.reminder ?: false) }
    var goalId by remember { mutableStateOf(task?.goalId) }
    var notesOpen by remember { mutableStateOf(description.isNotBlank()) }
    var customCategory by remember { mutableStateOf(category !in listOf("Personal", "Study", "Work", "Home", "Health")) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (task == null) "A new adventure" else "Your adventure") },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(title, { title = it }, label = { Text("Task name") }, singleLine = true)
            if (notesOpen) OutlinedTextField(description, { description = it }, label = { Text("Notes") }, minLines = 2)
            else TextButton(onClick = { notesOpen = true }) { Text("Add notes (optional)") }
            ChoiceList("Category", if (customCategory) "Custom category" else category,
                listOf("Personal", "Study", "Work", "Home", "Health", "Custom").map { it to it }) {
                customCategory = it == "Custom"; if (!customCategory) category = it
            }
            if (customCategory) OutlinedTextField(category, { category = it }, label = { Text("Category name") }, singleLine = true)
            MinutesPicker(minutes, { minutes = it }, listOf(15,30,45,60), "Estimated minutes", 1440)
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("Today" to 0L, "Tomorrow" to 1L, "Next week" to 7L).forEach { (label, days) ->
                    FilterChip(date == LocalDate.now(zone).plusDays(days), { date = LocalDate.now(zone).plusDays(days); scheduleChanged = true }, label = { Text(label) })
                }
            }
            OutlinedButton(onClick = {
                DatePickerDialog(context, { _, year, month, day -> date = LocalDate.of(year, month + 1, day); scheduleChanged = true },
                    date.year, date.monthValue - 1, date.dayOfMonth).show()
            }) { Icon(Icons.Outlined.CalendarMonth, null); Text(" Date: ${date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}") }
            OutlinedButton(onClick = {
                TimePickerDialog(context, { _, hour, minute -> time = LocalTime.of(hour, minute); scheduleChanged = true },
                    time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
            }) { Icon(Icons.Outlined.Schedule, null); Text(" Time: ${time.format(DateTimeFormatter.ofPattern("h:mm a"))}") }
            Text("Schedule time zone: ${zone.id}", style = MaterialTheme.typography.bodySmall)
            ChoiceList("Repeat", repeat.label, RepeatRule.entries.map { it.name to it.label }) { repeat = RepeatRule.valueOf(it) }
            if (repeat != RepeatRule.NONE) Text("Completing or skipping creates the next future date. Missed dates won't pile up. Repeats keep this time zone.",
                style = MaterialTheme.typography.bodySmall)
            Text("Priority")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { listOf("Gentle", "Normal", "High").forEachIndexed { i, label ->
                FilterChip(priority == i, { priority = i }, label = { Text(label) })
            } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(reminder, { reminder = it }); Text("Gentle reminder")
            }
            if (goals.isNotEmpty()) ChoiceList("Personal goal", goals.firstOrNull { it.id == goalId }?.title ?: "No goal",
                listOf("0" to "No goal") + goals.map { it.id.toString() to it.title }) { goalId = it.toLong().takeIf { key -> key > 0 } }
            if (task != null) {
                Text(when { task.skipped -> "Skipped · no XP"; task.completed -> "Completed · XP already awarded"; else -> "Snoozed ${task.snoozeCount} times" })
                if (!task.resolved && onSnooze != null) TextButton(onClick = onSnooze) { Text("Snooze for 10 minutes") }
                onDelete?.let { TextButton(onClick = it) { Text("Delete task", color = MaterialTheme.colorScheme.error) } }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        } }, confirmButton = { TextButton(onClick = {
            val estimate = minutes.toIntOrNull()
            val instant = if (!scheduleChanged && task != null) task.scheduledAt else date.atTime(time).atZone(zone).toInstant().toEpochMilli()
            when {
                title.isBlank() -> error = "Please give this adventure a name."
                estimate == null || estimate !in 1..1440 -> error = "Enter a duration from 1 to 1440 minutes."
                else -> onSave((task ?: Task(title = title)).copy(title = title, description = description,
                    category = category.ifBlank { "Personal" }, minutes = estimate, scheduledAt = instant,
                    priority = priority, reminder = reminder, goalId = goalId, repeatRule = repeat.name,
                    repeatZone = zone.id, repeatTime = if (scheduleChanged || task?.repeatRule != repeat.name) time.toString() else task?.repeatTime.orEmpty()))
            }
        }) { Text("Save") } }, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
fun CantStartDialog(vm: KinViewModel, onDismiss: () -> Unit, onFocus: () -> Unit, taskId: Long? = null) {
    var selected by remember { mutableStateOf<Feeling?>(null) }
    val tasks by vm.tasks.collectAsState()
    val task = if (taskId == null) tasks.firstOrNull { !it.resolved } else tasks.firstOrNull { it.id == taskId && !it.resolved }
    val conversation = remember { CompanionConversation() }
    var steps by remember(task?.id) { mutableStateOf(conversation.steps(task?.title ?: "your task").joinToString("\n")) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("What's happening?") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("You don't have to push through everything.")
            Feeling.entries.forEach { feeling ->
                FilterChip(selected == feeling, { selected = feeling }, label = { Text(feeling.label) })
            }
            selected?.let {
                Text(conversation.support(it, vm.context()))
                if (task != null && it in listOf(Feeling.OVERWHELMED, Feeling.UNSURE)) {
                    OutlinedTextField(steps, { value -> steps = value }, label = { Text("Edit your small steps") }, minLines = 3)
                    Button(onClick = { vm.action { vm.repository.breakDown(task, steps.lines()); onDismiss() } }) { Text("Save steps to task") }
                }
                Button(onClick = {
                    vm.action {
                        if (vm.repository.dao.currentFocus() == null) vm.repository.startFocus(if (it == Feeling.TIRED) 5 else 2, task)
                        onDismiss(); onFocus()
                    }
                }) { Text(if (it == Feeling.TIRED) "Try five gentle minutes" else "Try two minutes") }
            }
        }
    }, confirmButton = { TextButton(onClick = onDismiss) { Text("Take a breath & close") } })
}
