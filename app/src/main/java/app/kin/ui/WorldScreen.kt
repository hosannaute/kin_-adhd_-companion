package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.data.*
import app.kin.domain.Evolution
import app.kin.features.KinViewModel
import kotlinx.coroutines.launch

@Composable
fun WorldScreen(vm: KinViewModel, pref: UserPreferences, openChat: () -> Unit = {}) {
    val companion by vm.companion.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val xp = companion?.xp ?: 0
    val stage = Evolution.at(xp)
    val isEgg = stage == Evolution.EGG
    val xpToHatch = (Evolution.BABY.threshold - xp).coerceAtLeast(1)
    val next = Evolution.entries.getOrNull(stage.ordinal + 1)
    var goalEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PersonalGoal?>(null) }
    var deleting by remember { mutableStateOf<PersonalGoal?>(null) }
    val palette = KinPalette.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val bgColor = MaterialTheme.colorScheme.background

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(Modifier.fillMaxWidth().height(396.dp)) {
                Image(
                    painter = painterResource(sanctuaryDrawableFor(stage)),
                    contentDescription = "${pref.name}, ${stage.label}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color(0x400E2016),
                                0.55f to Color.Transparent,
                                0.9f to Color(0x990D1D14)
                            )
                        )
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(18.dp),
                    shape = RoundedCornerShape(999.dp),
                    color = palette.xpDarkPill.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.Spa, contentDescription = null, tint = Color(0xFF9BE0B6), modifier = Modifier.size(16.dp))
                        Text(
                            "Lv. ${stage.ordinal + 1}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFF6F5F0)
                        )
                    }
                }
                Surface(
                    onClick = { scope.launch { listState.animateScrollToItem(2) } },
                    modifier = Modifier.align(Alignment.TopEnd).padding(18.dp).size(42.dp),
                    shape = CircleShape,
                    color = palette.xpDarkPill.copy(alpha = 0.82f),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.BarChart, contentDescription = "View XP and goals", tint = Color(0xFFF6F5F0), modifier = Modifier.size(20.dp))
                    }
                }
                if (isEgg) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xD915291E),
                        border = BorderStroke(1.dp, Color(0x4DFFFFFF))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = Color(0xFFD2DBD4), modifier = Modifier.size(17.dp))
                            Text(
                                "Hatch at ${Evolution.BABY.threshold} XP to talk",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFD2DBD4),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = openChat,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 44.dp),
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xD915291E),
                        border = BorderStroke(1.dp, Color(0x4DFFFFFF))
                    ) {
                        Row(
                            Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = Color(0xFFF6F5F0), modifier = Modifier.size(17.dp))
                            Text(
                                "Talk to ${pref.name}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFFF6F5F0),
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(bgColor)
                )
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Evolution stages", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val isEggTier = stage == Evolution.EGG
                    val isBabyTier = stage == Evolution.BABY || stage == Evolution.CURIOUS
                    val isKinTier = stage.ordinal >= Evolution.YOUNG.ordinal
                    EvolutionMedallion(
                        label = "Egg",
                        active = isEggTier,
                        completed = !isEggTier
                    ) {
                        Canvas(Modifier.size(22.dp)) {
                            drawOval(
                                color = if (isEggTier) Color(0xFF173E2C) else Color(0xFF6B746C),
                                topLeft = Offset(size.width * 0.18f, size.height * 0.08f),
                                size = Size(size.width * 0.64f, size.height * 0.84f),
                                style = Stroke(width = 3.5f)
                            )
                        }
                    }
                    HorizontalDivider(
                        Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 20.dp),
                        color = palette.cardBorder
                    )
                    EvolutionMedallion(
                        label = "Baby",
                        active = isBabyTier,
                        completed = isKinTier
                    ) {
                        Icon(
                            Icons.Outlined.SentimentSatisfied,
                            contentDescription = "Baby stage",
                            tint = if (isBabyTier || isKinTier) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    HorizontalDivider(
                        Modifier.weight(1f).padding(horizontal = 6.dp).padding(bottom = 20.dp),
                        color = palette.cardBorder
                    )
                    EvolutionMedallion(
                        label = "Kin",
                        active = isKinTier,
                        completed = false
                    ) {
                        KinSparkleIcon(
                            color = if (isKinTier) MaterialTheme.colorScheme.primary else Color(0xFF4B6D5C),
                            size = 22.dp
                        )
                    }
                }
                if (isEgg) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                            Text(
                                "${pref.name} is still an egg. Earn $xpToHatch more XP to hatch and start chatting.",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = openChat,
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Outlined.Lightbulb, contentDescription = null, tint = palette.xpGold, modifier = Modifier.size(20.dp))
                            Text(
                                "Keep going. You're doing great.",
                                Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            SoftCard(Modifier.padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${pref.name} · ${stage.label}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    XpBadge("$xp XP", darkStyle = true)
                }
                Text(
                    if (next == null) "$xp XP · Fully evolved, always growing"
                    else "$xp / ${next.threshold} XP · ${next.label} is ahead",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { if (next == null) 1f else ((xp - stage.threshold).toFloat() / (next.threshold - stage.threshold)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp))
                )
                Text(
                    "Longer focus sessions award more XP. Stopping a break without returning to your focus or task reduces XP.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            SoftCard(Modifier.padding(horizontal = 20.dp)) {
                Text("All milestones", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Evolution.entries.forEach { evolution ->
                        val reached = xp >= evolution.threshold
                        val isCurrent = evolution == stage
                        Surface(
                            Modifier.width(114.dp),
                            shape = RoundedCornerShape(20.dp),
                            color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) MaterialTheme.colorScheme.primary else palette.cardBorder.copy(alpha = 0.6f))
                        ) {
                            Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                CompanionMedallion(
                                    evolution,
                                    pref.reducedMotion,
                                    size = 68.dp,
                                    mood = if (isCurrent) CreatureMood.WAVING else CreatureMood.IDLE
                                )
                                Text(evolution.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        "${evolution.threshold} XP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (reached) {
                                        Icon(
                                            Icons.Outlined.CheckCircle,
                                            contentDescription = "Unlocked",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Text(
                    when {
                        stage.ordinal >= 2 -> "Your cottage and flower garden are growing with you."
                        stage.ordinal >= 1 -> "Your companion has hatched into your sunlit glade."
                        else -> "A peaceful clearing. Your companion hatches at 50 XP."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Your goals", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Surface(
                    onClick = { editing = null; goalEditor = true },
                    shape = RoundedCornerShape(999.dp),
                    color = palette.sandContainer,
                    contentColor = palette.sandOnContainer,
                    border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(16.dp), tint = palette.sandIcon)
                        Text("Add goal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        if (goals.isEmpty()) item {
            SoftCard(Modifier.padding(horizontal = 20.dp)) {
                Text("What kind of person do you want to become?", style = MaterialTheme.typography.titleMedium)
                Text("A goal can be a direction, rather than another deadline.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(goals, key = { it.id }) { goal ->
            SoftCard(Modifier.padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(goal.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    if (goal.achieved) XpBadge("+50 XP")
                }
                if (goal.why.isNotBlank()) Text(goal.why, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (goal.achieved) Text("Milestone reached · +50 XP", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!goal.achieved) TextButton(onClick = { vm.action { vm.repository.achieveGoal(goal.id) } }) { Text("Mark achieved") }
                    TextButton(onClick = { editing = goal; goalEditor = true }) { Text("Edit") }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { deleting = goal }) { Icon(Icons.Outlined.DeleteOutline, "Delete goal ${goal.title}") }
                }
            }
        }
        item {
            Text(
                "Memories of progress",
                Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (achievements.isEmpty()) item {
            Text(
                "Your completed adventures and focus sessions will be remembered here.",
                Modifier.padding(horizontal = 20.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        items(achievements, key = { it.key }) { achievement ->
            SoftCard(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = palette.xpGold)
                    Text(achievement.title, Modifier.weight(1f).padding(horizontal = 12.dp), style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { vm.action { vm.repository.dao.deleteAchievement(achievement.key) } }) { Icon(Icons.Outlined.Close, "Delete memory") }
                }
            }
        }
    }
    if (goalEditor) GoalEditor(editing, { goalEditor = false }, { vm.action { vm.repository.saveGoal(it) }; goalEditor = false })
    deleting?.let { goal ->
        SanctuaryDialog(
            title = "Delete this goal?",
            tone = SanctuaryWindowTone.TERRACOTTA,
            onDismiss = { deleting = null },
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryOutlinedButton("Keep", onClick = { deleting = null }, modifier = Modifier.weight(1f), height = 44.dp)
                    SandSecondaryButton(
                        label = "Delete",
                        onClick = { vm.action { vm.repository.deleteGoal(goal.id) }; deleting = null },
                        modifier = Modifier.weight(1f),
                        height = 44.dp
                    )
                }
            }
        ) {
            Text(
                "Its tasks will be kept without a goal association. Earned XP stays with you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EvolutionMedallion(
    label: String,
    active: Boolean,
    completed: Boolean,
    icon: @Composable () -> Unit
) {
    val palette = KinPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            modifier = Modifier.size(58.dp),
            shape = CircleShape,
            color = when {
                active -> Color(0xFFE7EDE6)
                completed -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
            },
            border = BorderStroke(
                width = if (active) 2.2.dp else 1.dp,
                color = if (active) Color(0xFF4A6E5A) else palette.cardBorder
            )
        ) {
            Box(contentAlignment = Alignment.Center) { icon() }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            color = if (active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GoalEditor(goal: PersonalGoal?, dismiss: () -> Unit, save: (PersonalGoal) -> Unit) {
    var title by remember { mutableStateOf(goal?.title ?: "") }
    var why by remember { mutableStateOf(goal?.why ?: "") }
    SanctuaryDialog(
        title = "A direction for you",
        subtitle = "Set a gentle guiding intention.",
        onDismiss = dismiss,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryOutlinedButton("Cancel", onClick = dismiss, modifier = Modifier.weight(1f), height = 44.dp)
                ForestPrimaryButton(
                    label = "Save goal",
                    enabled = title.isNotBlank(),
                    onClick = { save((goal ?: PersonalGoal(title = title, why = why)).copy(title = title, why = why)) },
                    modifier = Modifier.weight(1f),
                    height = 44.dp
                )
            }
        }
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Who do you want to become?") },
            shape = RoundedCornerShape(16.dp)
        )
        OutlinedTextField(
            value = why,
            onValueChange = { why = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Why does this matter to you?") },
            minLines = 3,
            shape = RoundedCornerShape(16.dp)
        )
    }
}
