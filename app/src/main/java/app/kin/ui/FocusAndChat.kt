package app.kin.ui

import app.kin.R
import app.kin.data.CompanionModeOptions
import app.kin.data.UserPreferences
import app.kin.data.isFocusBreak
import app.kin.data.resolved
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.domain.FocusClock
import app.kin.domain.Rewards
import app.kin.features.KinViewModel
import app.kin.features.PipAvailability
import app.kin.features.PipFocusState
import app.kin.services.BreakNotifications
import app.kin.services.BreakTimerService
import app.kin.services.ScrollDetectorService

@Composable
fun FocusScreen(
    vm: KinViewModel,
    pref: UserPreferences,
    timer: PipFocusState,
    enterPip: () -> Unit,
    pipSettings: () -> Unit
) {
    val context = LocalContext.current
    val palette = KinPalette.current
    val activeBreak by vm.activeBreak.collectAsStateWithLifecycle()
    val latest by vm.latestFocus.collectAsStateWithLifecycle()
    val finished by vm.finishedFocus.collectAsStateWithLifecycle()
    val completedBreak by vm.completedBreakRequest.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val focusBreakCount by vm.focusBreakCount.collectAsStateWithLifecycle()
    val companionOpts by vm.app.companionMode.flow.collectAsStateWithLifecycle(CompanionModeOptions())
    val stage = Evolution.at(companion?.xp ?: 0)
    var breakTaskId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showBreakSetup by rememberSaveable { mutableStateOf(false) }
    var showFocusBreakDialog by rememberSaveable { mutableStateOf(false) }
    var confirmFinishEarly by remember { mutableStateOf(false) }

    LaunchedEffect(completedBreak?.id) {
        completedBreak?.let {
            breakTaskId = it.taskId
            showBreakSetup = true
            vm.clearCompletedBreakRequest()
        }
    }

    val breakValue = activeBreak
    if (breakValue != null && breakValue.phase in listOf("RUNNING", "PAUSED", "DUE")) {
        ActiveBreakScreen(
            vm = vm,
            value = breakValue,
            onStart = {
                if (breakValue.isFocusBreak()) {
                    vm.action { vm.app.breaks.resumeFocusFromBreak(breakValue.id, breakValue.revision) }
                } else {
                    vm.chooseBreakFocus(breakValue)
                }
            }
        )
        return
    }

    val session = timer.session?.takeUnless { it.ended }
    val choosingFocus by vm.focusSetupRequested.collectAsStateWithLifecycle()
    LaunchedEffect(choosingFocus, session?.id) {
        if (choosingFocus || session != null) vm.focusSetupRequested.value = false
    }

    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val count by vm.sessionCount.collectAsStateWithLifecycle()
    val recent by vm.timerOptions.collectAsStateWithLifecycle()
    val options = recent ?: return
    var minutes by rememberSaveable { mutableStateOf(options.focusMinutes.toString()) }
    var taskId by rememberSaveable { mutableStateOf(tasks.firstOrNull { it.id == options.taskId && !it.resolved }?.id) }
    var taskPicked by rememberSaveable { mutableStateOf(false) }
    var customizeOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tasks) {
        if (!taskPicked && taskId == null) taskId = tasks.firstOrNull { it.id == options.taskId && !it.resolved }?.id
    }

    val selectedMinutes = minutes.toIntOrNull()?.takeIf { it in 1..180 }
    val targetXp = if (session != null) Rewards.focusForMillis(session.durationMillis) else selectedMinutes?.let(Rewards::focus)
    val selectedTask = tasks.firstOrNull { it.id == taskId && !it.resolved }

    if (session == null) {
        val quickTabs = listOf("10" to "10m", "25" to "25m", "45" to "45m")
        val showCustomCard = customizeOpen || minutes !in listOf("10", "25", "45")
        LazyColumn(
            Modifier.fillMaxSize().testTag("focus_screen"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                PageTitle("A little focus", "Small steps. Big changes.", showSparkle = true)
            }
            finished?.let { value ->
                item {
                    FocusCompletionCard(
                        session = value,
                        onStop = { vm.dismissFinished(value.id) },
                        onBreak = { vm.requestCompletedBreak(value.id) },
                        stage = stage,
                        reducedMotion = pref.reducedMotion
                    )
                }
            }
            item {
                SanctuarySegmentedTabs(
                    options = quickTabs,
                    selectedOption = minutes,
                    onSelect = { minutes = it }
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { customizeOpen = !showCustomCard },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.8f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Outlined.Tune,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text("Task & custom time", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${selectedTask?.title ?: "Just a little time for me"} · ${selectedMinutes ?: 0}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            targetXp?.let { XpBadge("+$it XP") }
                            Icon(
                                if (showCustomCard) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showCustomCard) "Collapse options" else "Expand options",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (showCustomCard) {
                        SoftCard {
                            MinutesPicker(minutes, { minutes = it }, listOf(5, 10, 15, 25, 45), "Focus minutes")
                            Text(
                                "Longer completed focus earns higher XP: 5m (+15) · 15m (+35) · 25m (+65) · 45m (+130) · 60m (+190)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            ChoiceList(
                                "Focus on",
                                selectedTask?.title ?: "Just a little time for me",
                                listOf("0" to "Just a little time for me") + tasks.filter { !it.resolved }.map { it.id.toString() to it.title }
                            ) { taskPicked = true; taskId = it.toLong().takeIf { key -> key > 0 } }
                        }
                    }
                }
            }
            item {
                ForestPrimaryButton(
                    label = "Start Focus",
                    enabled = selectedMinutes != null,
                    leadingIcon = Icons.Filled.PlayArrow,
                    onClick = {
                        vm.action {
                            val mins = minutes.toInt()
                            vm.app.timerPreferences.focusChoice(mins, taskId)
                            vm.repository.startFocus(mins, tasks.firstOrNull { it.id == taskId })
                            BreakTimerService.start(vm.app)
                        }
                    }
                )
            }
            item {
                SoftCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(shape = CircleShape, color = palette.sandContainer, modifier = Modifier.size(38.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.Coffee, null, tint = palette.sandIcon, modifier = Modifier.size(19.dp))
                            }
                        }
                        Text("Take a scrolling break", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Choose a task to return to. Your timer stays on screen until the break ends.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SandSecondaryButton(
                        label = "Plan a scrolling break",
                        containerColor = palette.stonePill,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = { breakTaskId = latest?.taskId; showBreakSetup = true }
                    )
                }
            }
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f)),
                    color = Color.Transparent
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(palette.sageQuoteStart, palette.sageQuoteEnd)))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.art_focus_leaves),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(70.dp).clip(CircleShape)
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "A focused mind builds a better you.",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                KinSparkleIcon(color = MaterialTheme.colorScheme.primary, size = 12.dp, outlined = true)
                                Text(
                                    "$count completed sessions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        if (showBreakSetup) BreakSetupDialog(vm, breakTaskId, { showBreakSetup = false })
        return
    }

    val scrollGuardArmed = ScrollDetectorService.isEnabled(context) && companionOpts.scrollDetectionEnabled
    val canTakeFocusBreak = focusBreakCount < BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION
    val pauseRemainingMillis = timer.pauseRemainingMillis

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            Modifier.fillMaxSize().testTag("focus_screen"),
            contentPadding = PaddingValues(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("A little focus", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text(session.taskTitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                }
            }
            item {
                val millis = timer.remainingMillis
                val seconds = (millis + 999) / 1000
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, Color(0xFF284838))
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(palette.heroStart, palette.heroEnd)))
                            .padding(vertical = 22.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (scrollGuardArmed) {
                            StatusPill(
                                label = if (session.running) "Focus scroll guard armed" else "Scroll guard stays active while paused",
                                active = true
                            )
                        }
                        CompanionMedallion(stage, pref.reducedMotion, size = 84.dp, mood = if (session.running) CreatureMood.IDLE else CreatureMood.SLEEPING)
                        Box(Modifier.size(226.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                Modifier.fillMaxSize().padding(12.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                shadowElevation = 4.dp
                            ) { }
                            CircularProgressIndicator(
                                progress = { (millis.toFloat() / session.durationMillis).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxSize(),
                                color = Color(0xFF91C798),
                                trackColor = Color(0x3DFFFFFF),
                                strokeWidth = 9.dp
                            )
                            Column(
                                Modifier.padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "%02d:%02d".format(seconds / 60, seconds % 60),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    if (!session.running) {
                                        pauseRemainingMillis?.let { "Paused · resumes in ${BreakNotifications.format(it)}" }
                                            ?: "Paused (max ${FocusClock.MAX_PAUSE_MINUTES}m)"
                                    } else {
                                        "One moment at a time"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                targetXp?.let { XpBadge("Complete for +$it XP", darkStyle = true) }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ForestPrimaryButton(
                        label = if (session.running) "Pause" else "Resume",
                        leadingIcon = if (session.running) Icons.Outlined.Pause else Icons.Filled.PlayArrow,
                        onClick = {
                            vm.action {
                                if (session.running) vm.repository.pauseFocus(session.id)
                                else vm.repository.resumeFocus(session.id)
                            }
                        }
                    )
                    if (!session.running) {
                        Text(
                            "Quick errand pause (max ${FocusClock.MAX_PAUSE_MINUTES}m) · Scroll detection stays active. Use Scrolling break to pause scroll detection.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    SandSecondaryButton(
                        label = if (canTakeFocusBreak) "Take a scrolling break (max 10m)" else "Scrolling break used (1/1)",
                        enabled = canTakeFocusBreak,
                        leadingIcon = Icons.Outlined.Coffee,
                        onClick = { showFocusBreakDialog = true }
                    )
                    TextButton(onClick = { confirmFinishEarly = true }) {
                        Text("Finish early", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                SoftCard {
                    Text("Floating timer & Picture-in-Picture", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Your movable focus timer bubble appears when you switch apps, and a Congratulations window pops up when time is complete.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    when (timer.availability) {
                        PipAvailability.AVAILABLE -> {
                            SanctuaryOutlinedButton(
                                label = "Open Picture-in-Picture",
                                leadingIcon = Icons.Outlined.PictureInPictureAlt,
                                onClick = enterPip,
                                height = 46.dp
                            )
                            Text("Closing the window keeps your session running. Finish early ends it without XP.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        PipAvailability.DISABLED -> {
                            Text("Picture-in-Picture is disabled for KIN in Android settings. Your timer still works here.", style = MaterialTheme.typography.bodySmall)
                            SanctuaryOutlinedButton(label = "Allow Picture-in-Picture", onClick = pipSettings, height = 46.dp)
                        }
                        PipAvailability.UNSUPPORTED -> Text("This device doesn't support Picture-in-Picture. Your floating timer still works.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { Text("$count completed sessions · No pressure to keep a streak", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
            item {
                Text(
                    "Pause is capped at ${FocusClock.MAX_PAUSE_MINUTES} minutes for quick errands and keeps Auto Scroll Detection active. Mid-focus scrolling breaks pause scroll detection for up to ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} minutes (1 per session, no snooze), then resume it when focus continues. Cancelling early deducts ${Rewards.FOCUS_CANCEL_PENALTY} XP.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }

    if (showFocusBreakDialog) {
        FocusBreakDialog(
            onDismiss = { showFocusBreakDialog = false },
            onStart = { mins ->
                vm.action {
                    vm.app.breaks.beginFocusBreak(session.id, mins)
                    BreakTimerService.start(vm.app)
                    showFocusBreakDialog = false
                }
            }
        )
    }
    if (confirmFinishEarly) {
        SanctuaryDialog(
            title = "Cancel this session?",
            tone = SanctuaryWindowTone.TERRACOTTA,
            stage = stage,
            reducedMotion = pref.reducedMotion,
            mood = CreatureMood.THINKING,
            onDismiss = { confirmFinishEarly = false },
            actions = {
                ForestPrimaryButton("Keep focusing", onClick = { confirmFinishEarly = false }, height = 46.dp)
                SanctuaryOutlinedButton(
                    label = "Yes, cancel (-${Rewards.FOCUS_CANCEL_PENALTY} XP)",
                    destructive = true,
                    onClick = {
                        confirmFinishEarly = false
                        vm.action { vm.repository.stopFocus(session.id, penalizeXp = true) }
                    },
                    height = 46.dp
                )
            }
        ) {
            XpBadge("-${Rewards.FOCUS_CANCEL_PENALTY} XP to ${pref.name}", positive = false)
            Text(
                "Cancelling this focus or task session early deducts ${Rewards.FOCUS_CANCEL_PENALTY} XP from ${pref.name}. You can pause briefly or keep going to earn full XP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ChatScreen(vm: KinViewModel, pref: UserPreferences, onBack: () -> Unit = {}) {
    val messages by vm.messages.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val xp = companion?.xp ?: 0
    val stage = Evolution.at(xp)
    val isEgg = stage == Evolution.EGG
    val xpToHatch = (Evolution.BABY.threshold - xp).coerceAtLeast(1)
    val list = rememberLazyListState()
    var input by rememberSaveable { mutableStateOf("") }
    var clear by remember { mutableStateOf(false) }
    val palette = KinPalette.current
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) list.animateScrollToItem(messages.size) }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = MaterialTheme.colorScheme.surfaceBright, tonalElevation = 0.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back")
                }
                CompanionMedallion(stage, pref.reducedMotion, size = 46.dp, mood = if (isEgg) CreatureMood.IDLE else CreatureMood.WAVING)
                Column(Modifier.weight(1f)) {
                    Text(pref.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    StatusPill(
                        if (isEgg) "Hatches at ${Evolution.BABY.threshold} XP" else "Offline companion · guided responses",
                        active = !isEgg
                    )
                }
                if (!isEgg) {
                    IconButton(onClick = { clear = true }, enabled = messages.isNotEmpty()) {
                        Icon(Icons.Outlined.DeleteOutline, "Delete conversation")
                    }
                }
            }
        }
        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))
        if (isEgg) {
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                SoftCard {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CompanionMedallion(Evolution.EGG, pref.reducedMotion, size = 84.dp, mood = CreatureMood.IDLE)
                        Text(
                            "${pref.name} is still an egg",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "You can't talk to ${pref.name} until it hatches at ${Evolution.BABY.threshold} XP ($xpToHatch XP to go). Complete focus sessions or tasks to help it grow.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        ForestPrimaryButton("Back to sanctuary", onClick = onBack)
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                state = list,
                contentPadding = PaddingValues(vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    SoftCard {
                        Text("A small space to breathe", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Tell me what's making it hard to start. I use offline templates, your tasks, and goals to offer gentle next steps. I'm not an AI or a therapist.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(messages, key = { it.id }) { message ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                        val shape = if (message.fromUser) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)
                            else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
                        Surface(
                            Modifier.widthIn(max = 304.dp),
                            shape = shape,
                            color = if (message.fromUser) palette.sandContainer else MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.75f))
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    if (message.fromUser) "You" else pref.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (message.fromUser) palette.sandIcon else MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(5.dp))
                                Text(message.text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceBright).padding(horizontal = 16.dp, vertical = 10.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Overwhelmed", "Exhausted", "Distracted").forEach { feeling ->
                        Surface(
                            onClick = { vm.send("I'm ${feeling.lowercase()}") },
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.8f))
                        ) {
                            Text(
                                feeling,
                                Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        input,
                        { input = it.take(2000) },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("What's on your mind?") },
                        shape = RoundedCornerShape(24.dp),
                        maxLines = 4
                    )
                    FilledIconButton(
                        onClick = { vm.send(input); input = "" },
                        enabled = input.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = palette.forestStart,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.Send, "Send message")
                    }
                }
            }
        }
    }
    if (clear) {
        SanctuaryDialog(
            title = "Clear this conversation?",
            tone = SanctuaryWindowTone.TERRACOTTA,
            onDismiss = { clear = false },
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryOutlinedButton("Keep", onClick = { clear = false }, modifier = Modifier.weight(1f), height = 44.dp)
                    SandSecondaryButton(
                        label = "Delete messages",
                        onClick = { vm.action { vm.repository.dao.clearMessages() }; clear = false },
                        modifier = Modifier.weight(1.2f),
                        height = 44.dp
                    )
                }
            }
        ) {
            Text(
                "All messages are stored only on this device. This deletes them permanently.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
