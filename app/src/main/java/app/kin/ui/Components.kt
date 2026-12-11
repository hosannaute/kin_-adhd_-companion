package app.kin.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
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

enum class SanctuaryWindowTone { FOREST, AMBER, TERRACOTTA }

@Composable
fun sanctuaryWindowColors(tone: SanctuaryWindowTone): Triple<List<Color>, Color, Color> = when (tone) {
    SanctuaryWindowTone.FOREST -> Triple(
        listOf(Color(0xFF214231), Color(0xFF12261C)),
        Color(0xFF88A98E),
        Color(0xFF9EC29E)
    )
    SanctuaryWindowTone.AMBER -> Triple(
        listOf(Color(0xFF4D3922), Color(0xFF2A1F13)),
        Color(0xFFE0BE75),
        Color(0xFFF3D184)
    )
    SanctuaryWindowTone.TERRACOTTA -> Triple(
        listOf(Color(0xFF5C2B29), Color(0xFF341817)),
        Color(0xFFE0978E),
        Color(0xFFF3AEA4)
    )
}

@Composable
fun SanctuaryOverlayWindow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badge: String? = null,
    tone: SanctuaryWindowTone = SanctuaryWindowTone.FOREST,
    stage: Evolution? = Evolution.CURIOUS,
    reducedMotion: Boolean = false,
    mood: CreatureMood = CreatureMood.IDLE,
    companionSize: Dp = 58.dp,
    headerAction: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = KinPalette.current
    val (headerGradient, borderAccent, badgeAccent) = sanctuaryWindowColors(tone)
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = modifier.fillMaxWidth().widthIn(max = 380.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 0.dp,
        shadowElevation = 14.dp,
        border = BorderStroke(1.2.dp, borderAccent.copy(alpha = 0.62f))
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(headerGradient))
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (badge != null || headerAction != null) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (badge != null) {
                                Surface(
                                    modifier = Modifier.weight(1f, fill = false),
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeAccent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        badge,
                                        Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color(0xFFF6F2E4),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Spacer(Modifier.width(1.dp))
                            }
                            headerAction?.invoke(this)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (stage != null) {
                            Box(
                                Modifier
                                    .size(companionSize)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CompanionArt(
                                    stage = stage,
                                    reducedMotion = reducedMotion,
                                    modifier = Modifier.fillMaxSize(),
                                    mood = mood
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF8F7F2)
                            )
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFDBE6DB)
                                )
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.45f))
            Column(
                Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

@Composable
fun SanctuaryOutlinedButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    destructive: Boolean = false,
    height: Dp = 48.dp
) {
    val palette = KinPalette.current
    val fg = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant
        destructive -> MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
        else -> palette.cardBorder
    }
    val shape = RoundedCornerShape(999.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = shape,
        color = Color.Transparent,
        contentColor = fg,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp), tint = fg)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun sanctuaryFilterChipColors(): SelectableChipColors {
    val palette = KinPalette.current
    return FilterChipDefaults.filterChipColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        labelColor = MaterialTheme.colorScheme.onSurface,
        iconColor = MaterialTheme.colorScheme.primary,
        selectedContainerColor = palette.forestStart,
        selectedLabelColor = Color.White,
        selectedLeadingIconColor = Color.White
    )
}

@Composable
fun sanctuaryFilterChipBorder(selected: Boolean): BorderStroke {
    val palette = KinPalette.current
    return BorderStroke(
        1.dp,
        if (selected) palette.forestStart else palette.cardBorder.copy(alpha = 0.78f)
    )
}

@Composable
fun SanctuaryDialog(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tone: SanctuaryWindowTone = SanctuaryWindowTone.FOREST,
    stage: Evolution? = null,
    reducedMotion: Boolean = false,
    mood: CreatureMood = CreatureMood.IDLE,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = KinPalette.current
    val (headerGradient, borderAccent, _) = sanctuaryWindowColors(tone)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = modifier.fillMaxWidth().widthIn(max = 400.dp).heightIn(max = 650.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.dp, borderAccent.copy(alpha = 0.55f))
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(headerGradient))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (stage != null) {
                            CompanionMedallion(
                                stage = stage,
                                reducedMotion = reducedMotion,
                                size = 48.dp,
                                mood = mood
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF8F7F2)
                            )
                            if (subtitle != null) {
                                Text(
                                    subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFDBE6DB)
                                )
                            }
                        }
                    }
                }
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp),
                    content = content
                )
                if (actions != null) {
                    HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.55f))
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        content = actions
                    )
                }
            }
        }
    }
}

@Composable
fun TaskRow(
    task: Task,
    edit: () -> Unit,
    start: () -> Unit,
    compact: Boolean = false,
    reducedMotion: Boolean = false,
    onLockedTap: (() -> Unit)? = null
) {
    val palette = KinPalette.current
    val isTicked = task.completed
    val isResolvedUi = task.resolved
    val priorityColor = when (task.priority) {
        2 -> palette.priorityHigh
        1 -> palette.priorityNormal
        else -> palette.priorityGentle
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .width(3.dp)
                .height(34.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(
                    when {
                        isTicked -> palette.forestStart
                        task.skipped -> MaterialTheme.colorScheme.outlineVariant
                        else -> priorityColor
                    }
                )
        )
        val indicatorModifier = when {
            isTicked -> Modifier
                .size(44.dp)
                .clip(CircleShape)
                .toggleable(
                    value = true,
                    enabled = false,
                    role = Role.Checkbox,
                    onValueChange = {}
                )
                .semantics { contentDescription = "Completed ${task.title}" }
            task.skipped -> Modifier
                .size(44.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "Skipped ${task.title}" }
            onLockedTap != null -> Modifier
                .size(44.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onLockedTap)
                .semantics { contentDescription = "Complete timer to finish ${task.title}" }
            else -> Modifier
                .size(44.dp)
                .clip(CircleShape)
                .semantics { contentDescription = "Complete timer to finish ${task.title}" }
        }
        Box(modifier = indicatorModifier, contentAlignment = Alignment.Center) {
            val circleMod = Modifier.size(26.dp).clip(CircleShape)
            when {
                isTicked -> Box(
                    modifier = circleMod.background(
                        Brush.linearGradient(listOf(palette.forestStart, palette.forestEnd)),
                        CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                task.skipped -> Box(
                    modifier = circleMod
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape)
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Remove,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }
                else -> Box(
                    modifier = circleMod
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                        .border(1.5.dp, palette.forestStart.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Timer,
                        contentDescription = null,
                        tint = palette.forestStart.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                textDecoration = if (isTicked) TextDecoration.LineThrough else TextDecoration.None,
                color = if (isResolvedUi) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            val xpReward = Rewards.focus(task.minutes)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("${task.minutes} min · ${task.category}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!isResolvedUi) {
                    Surface(shape = RoundedCornerShape(999.dp), color = palette.xpGoldContainer) {
                        Text("+$xpReward XP", Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, color = palette.xpGoldOnContainer)
                    }
                } else if (isTicked) {
                    Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(
                            Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                if (task.rewarded) "Done · +$xpReward XP" else "Done",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
            if (!compact && !isResolvedUi) {
                Text(
                    "Finish timer to complete",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!compact) Text(Instant.ofEpochMilli(task.scheduledAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MMM d · h:mm a")),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (task.skipped) Text("Skipped · no XP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!compact && task.repeatRule != RepeatRule.NONE.name) Text("${RepeatRule.valueOf(task.repeatRule).label} · ${task.repeatZone}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (compact) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!isResolvedUi) {
                    Surface(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(palette.forestStart, palette.forestEnd)), CircleShape)
                            .clickable(role = Role.Button, onClick = start),
                        shape = CircleShape,
                        color = Color.Transparent,
                        contentColor = Color.White
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.PlayArrow, "Focus on ${task.title}", modifier = Modifier.size(18.dp), tint = Color.White)
                        }
                    }
                }
                IconButton(onClick = edit) { Icon(Icons.Outlined.ChevronRight, "Edit ${task.title}", tint = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        else Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!isResolvedUi) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(listOf(palette.forestStart, palette.forestEnd)), CircleShape)
                        .clickable(role = Role.Button, onClick = start),
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = Color.White
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.PlayArrow, "Focus on ${task.title}", tint = Color.White)
                    }
                }
            }
            Surface(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = edit),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.65f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Edit, "Edit ${task.title}", modifier = Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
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
    val chipColors = sanctuaryFilterChipColors()
    SanctuaryDialog(
        title = if (task == null) "A new adventure" else "Your adventure",
        subtitle = "Plan calmly — adjust time, repeats, or break steps whenever you like.",
        onDismiss = onDismiss,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryOutlinedButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f), height = 46.dp)
                ForestPrimaryButton(
                    label = "Save",
                    onClick = {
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
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Task name") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp)
        )
        if (notesOpen) {
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Notes") },
                minLines = 2,
                shape = RoundedCornerShape(16.dp)
            )
        } else {
            SanctuaryOutlinedButton("Add notes (optional)", onClick = { notesOpen = true }, height = 42.dp)
        }
        ChoiceList("Category", if (customCategory) "Custom category" else category,
            listOf("Personal", "Study", "Work", "Home", "Health", "Custom").map { it to it }) {
            customCategory = it == "Custom"; if (!customCategory) category = it
        }
        if (customCategory) {
            OutlinedTextField(
                value = category,
                onValueChange = { category = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Category name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )
        }
        MinutesPicker(minutes, { minutes = it }, listOf(15, 30, 45, 60), "Estimated minutes", 1440)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Today" to 0L, "Tomorrow" to 1L, "Next week" to 7L).forEach { (label, days) ->
                val isSelected = date == LocalDate.now(zone).plusDays(days)
                FilterChip(
                    selected = isSelected,
                    onClick = { date = LocalDate.now(zone).plusDays(days); scheduleChanged = true },
                    label = { Text(label) },
                    shape = RoundedCornerShape(999.dp),
                    colors = chipColors,
                    border = sanctuaryFilterChipBorder(isSelected)
                )
            }
        }
        SanctuaryOutlinedButton(
            label = "Date: ${date.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))}",
            leadingIcon = Icons.Outlined.CalendarMonth,
            onClick = {
                DatePickerDialog(context, { _, year, month, day -> date = LocalDate.of(year, month + 1, day); scheduleChanged = true },
                    date.year, date.monthValue - 1, date.dayOfMonth).show()
            },
            height = 44.dp
        )
        SanctuaryOutlinedButton(
            label = "Time: ${time.format(DateTimeFormatter.ofPattern("h:mm a"))}",
            leadingIcon = Icons.Outlined.Schedule,
            onClick = {
                TimePickerDialog(context, { _, hour, minute -> time = LocalTime.of(hour, minute); scheduleChanged = true },
                    time.hour, time.minute, DateFormat.is24HourFormat(context)).show()
            },
            height = 44.dp
        )
        Text("Schedule time zone: ${zone.id}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ChoiceList("Repeat", repeat.label, RepeatRule.entries.map { it.name to it.label }) { repeat = RepeatRule.valueOf(it) }
        if (repeat != RepeatRule.NONE) {
            Text(
                "Completing or skipping creates the next future date. Missed dates won't pile up. Repeats keep this time zone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text("Priority", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Gentle", "Normal", "High").forEachIndexed { i, label ->
                val isSelected = priority == i
                FilterChip(
                    selected = isSelected,
                    onClick = { priority = i },
                    label = { Text(label) },
                    shape = RoundedCornerShape(999.dp),
                    colors = chipColors,
                    border = sanctuaryFilterChipBorder(isSelected)
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = reminder,
                onCheckedChange = { reminder = it },
                colors = CheckboxDefaults.colors(checkedColor = KinPalette.current.forestStart)
            )
            Text("Gentle reminder", style = MaterialTheme.typography.bodyMedium)
        }
        if (goals.isNotEmpty()) ChoiceList("Personal goal", goals.firstOrNull { it.id == goalId }?.title ?: "No goal",
            listOf("0" to "No goal") + goals.map { it.id.toString() to it.title }) { goalId = it.toLong().takeIf { key -> key > 0 } }
        if (task != null) {
            Text(
                when {
                    task.skipped -> "Skipped · no XP"
                    task.completed -> "Completed · XP already awarded"
                    else -> "Snoozed ${task.snoozeCount} times"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!task.resolved && onSnooze != null) {
                SandSecondaryButton("Snooze for 10 minutes", onClick = onSnooze, height = 44.dp)
            }
            onDelete?.let {
                SanctuaryOutlinedButton("Delete task", onClick = it, destructive = true, height = 44.dp)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CantStartDialog(vm: KinViewModel, onDismiss: () -> Unit, onFocus: () -> Unit, taskId: Long? = null) {
    var selected by remember { mutableStateOf<Feeling?>(null) }
    val tasks by vm.tasks.collectAsState()
    val companion by vm.companion.collectAsState()
    val pref by vm.preferences.collectAsState()
    val task = if (taskId == null) tasks.firstOrNull { !it.resolved } else tasks.firstOrNull { it.id == taskId && !it.resolved }
    val conversation = remember { CompanionConversation() }
    var steps by remember(task?.id) { mutableStateOf(conversation.steps(task?.title ?: "your task").joinToString("\n")) }
    val chipColors = sanctuaryFilterChipColors()
    SanctuaryDialog(
        title = "What's happening?",
        subtitle = "You don't have to push through everything.",
        stage = Evolution.at(companion?.xp ?: 0),
        reducedMotion = pref?.reducedMotion ?: false,
        mood = CreatureMood.THINKING,
        onDismiss = onDismiss,
        actions = {
            SanctuaryOutlinedButton("Take a breath & close", onClick = onDismiss, height = 46.dp)
        }
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Feeling.entries.forEach { feeling ->
                val isSelected = selected == feeling
                FilterChip(
                    selected = isSelected,
                    onClick = { selected = feeling },
                    label = { Text(feeling.label) },
                    shape = RoundedCornerShape(999.dp),
                    colors = chipColors,
                    border = sanctuaryFilterChipBorder(isSelected)
                )
            }
        }
        selected?.let {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, KinPalette.current.cardBorder.copy(alpha = 0.65f))
            ) {
                Text(
                    conversation.support(it, vm.context()),
                    Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (task != null && it in listOf(Feeling.OVERWHELMED, Feeling.UNSURE)) {
                OutlinedTextField(
                    value = steps,
                    onValueChange = { value -> steps = value },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Edit your small steps") },
                    minLines = 3,
                    shape = RoundedCornerShape(16.dp)
                )
                SandSecondaryButton("Save steps to task", onClick = { vm.action { vm.repository.breakDown(task, steps.lines()); onDismiss() } })
            }
            ForestPrimaryButton(
                label = if (it == Feeling.TIRED) "Try five gentle minutes" else "Try two minutes",
                onClick = {
                    vm.action {
                        if (vm.repository.dao.currentFocus() == null) {
                            vm.repository.startFocus(if (it == Feeling.TIRED) 5 else 2, task)
                            app.kin.services.BreakTimerService.start(vm.app)
                        }
                        onDismiss(); onFocus()
                    }
                }
            )
        }
    }
}
