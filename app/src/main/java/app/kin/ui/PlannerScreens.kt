package app.kin.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import app.kin.R
import app.kin.data.*
import app.kin.domain.BreakPolicy
import app.kin.domain.Evolution
import app.kin.features.KinViewModel
import app.kin.services.BreakTimerService
import app.kin.services.ScrollDetectorService
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.time.*
import java.time.format.DateTimeFormatter

private fun Task.today(): Boolean = Instant.ofEpochMilli(scheduledAt).atZone(ZoneId.systemDefault()).toLocalDate() <= LocalDate.now()

@Composable
fun HomeScreen(
    vm: KinViewModel,
    pref: UserPreferences,
    openTasks: () -> Unit,
    openFocus: () -> Unit,
    openSettings: () -> Unit,
    openCompanion: () -> Unit = {}
) {
    var permissionSetup by rememberSaveable { mutableStateOf(false) }
    if (permissionSetup) { PermissionSetupScreen(vm, onBack = { permissionSetup = false }) { permissionSetup = false }; return }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val windowAllowed by rememberWindowPermission()
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val timerPrefs by vm.app.timerPreferences.flow.collectAsStateWithLifecycle(TimerOptions())
    val companionOpts by vm.app.companionMode.flow.collectAsStateWithLifecycle(CompanionModeOptions())
    val xp = companion?.xp ?: 0
    val stage = Evolution.at(xp)
    val nextStage = Evolution.entries.getOrNull(stage.ordinal + 1)
    var help by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var breakSetup by remember { mutableStateOf(false) }
    var focusBreakSetup by remember { mutableStateOf(false) }
    var showScrollDisclosure by remember { mutableStateOf(false) }
    val cycle by vm.activeBreak.collectAsStateWithLifecycle()
    val focus by vm.focus.collectAsStateWithLifecycle()
    val focusBreakCount by vm.focusBreakCount.collectAsStateWithLifecycle()
    val finished by vm.finishedFocus.collectAsStateWithLifecycle()
    val floating by BreakTimerService.status.collectAsStateWithLifecycle()
    val scrollStatus by ScrollDetectorService.status.collectAsStateWithLifecycle()
    var accessibilityEnabled by remember { mutableStateOf(ScrollDetectorService.isEnabled(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = ScrollDetectorService.isEnabled(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val scrollActive = (scrollStatus.connected || accessibilityEnabled) && companionOpts.scrollDetectionEnabled
    val allToday = tasks.filter { it.today() }
    val doneTodayCount = allToday.count { it.completed }
    val today = allToday.filter { !it.resolved }.take(3)
    val completedToday = allToday.filter { it.completed }
    var showHomeCompleted by rememberSaveable { mutableStateOf(true) }
    val tickingIds = remember { mutableStateMapOf<Long, Boolean>() }
    fun completeWithTick(task: Task) {
        if (task.resolved || tickingIds[task.id] == true) return
        if (pref.reducedMotion) {
            vm.action { vm.repository.completeTask(task.id) }
        } else {
            tickingIds[task.id] = true
            vm.action {
                delay(420)
                vm.repository.completeTask(task.id)
                tickingIds.remove(task.id)
            }
        }
    }
    val palette = KinPalette.current

    LazyColumn(
        Modifier.fillMaxSize().testTag("home_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        LocalDate.now().format(DateTimeFormatter.ofPattern("EEE, MMM d")),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Hello, dreamer",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            "You've got this.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        KinSparkleIcon(
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            size = 13.dp,
                            outlined = true
                        )
                    }
                }
                Surface(
                    onClick = openSettings,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    shadowElevation = 1.dp,
                    border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
        finished?.let { value ->
            item {
                FocusCompletionCard(
                    session = value,
                    onStop = { vm.dismissFinished(value.id) },
                    onBreak = { vm.requestCompletedBreak(value.id); openFocus() },
                    stage = stage,
                    reducedMotion = pref.reducedMotion
                )
            }
        }
        item {
            val heroShape = RoundedCornerShape(26.dp)
            Surface(
                onClick = openCompanion,
                shape = heroShape,
                shadowElevation = 2.dp,
                border = BorderStroke(1.dp, Color(0xFF284838))
            ) {
                Box(Modifier.fillMaxWidth().height(176.dp)) {
                    Image(
                        painter = painterResource(
                            if (stage == Evolution.EGG) R.drawable.art_hero_egg_card else sanctuaryDrawableFor(stage)
                        ),
                        contentDescription = "${pref.name}, ${stage.label}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize()
                    )
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to Color(0xEC0D2016),
                                    0.55f to Color(0xBD122A1E),
                                    1.0f to Color(0x380E1E15)
                                )
                            )
                    )
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            XpBadge("$xp XP", darkStyle = true)
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "${pref.name} · ${stage.label}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF8F7F2)
                                )
                                Text(
                                    "Stage ${stage.ordinal + 1} · Level up with steady focus",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD2DBD4)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val progress = if (nextStage == null) 1f
                            else ((xp - stage.threshold).toFloat() / (nextStage.threshold - stage.threshold)).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                                color = Color(0xFFDDE8E0),
                                trackColor = Color(0x3DFFFFFF)
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    if (nextStage == null) "$xp XP · Fully evolved sanctuary"
                                    else "${xp - stage.threshold} / ${nextStage.threshold - stage.threshold} XP to ${nextStage.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFD4DDD6)
                                )
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Open Companion",
                                    tint = Color(0xFFD4DDD6),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            SoftCard {
                Text("Your next step", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (cycle != null || focus != null) {
                    HomeTimerSummary(vm, cycle, focus)
                    ForestPrimaryButton(
                        label = "Open active timer",
                        onClick = openFocus,
                        leadingIcon = Icons.Filled.PlayArrow
                    )
                    if (focus != null && cycle == null && focusBreakCount < BreakPolicy.MAX_FOCUS_BREAKS_PER_SESSION) {
                        SandSecondaryButton(
                            label = "Take a scrolling break (max 10m)",
                            onClick = { focusBreakSetup = true },
                            leadingIcon = Icons.Outlined.Coffee
                        )
                    }
                } else {
                    ForestPrimaryButton(
                        label = "Focus now",
                        onClick = { vm.focusSetupRequested.value = true; openFocus() },
                        leadingIcon = Icons.Filled.PlayArrow
                    )
                    SandSecondaryButton(
                        label = "Take a scrolling break",
                        onClick = { breakSetup = true },
                        leadingIcon = Icons.Outlined.Coffee
                    )
                }
            }
        }
        item {
            SoftCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (!windowAllowed) permissionSetup = true
                            else if (cycle?.phase == "DUE" || focus != null) openFocus()
                            else if (cycle != null) BreakTimerService.reveal(vm.app)
                            else openSettings()
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Outlined.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Floating timer", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        val hint = when {
                            !windowAllowed -> "Window permission needed · tap to set up"
                            cycle?.phase == "DUE" -> "Return-to-task reminder ready"
                            focus != null -> "Active during focus when leaving KIN"
                            cycle != null && floating.visible -> "Pinned to screen edge"
                            else -> null
                        }
                        if (hint != null) {
                            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    val activeCycle = cycle
                    if (activeCycle != null && activeCycle.phase != "DUE" && windowAllowed) {
                        TextButton(
                            onClick = { BreakTimerService.reveal(vm.app) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Show")
                        }
                    }
                    SanctuarySwitch(
                        checked = timerPrefs.floatingTimerEnabled && windowAllowed,
                        onCheckedChange = { enabled ->
                            if (enabled && !windowAllowed) permissionSetup = true
                            else vm.action { vm.app.timerPreferences.floatingTimer(enabled) }
                        }
                    )
                }
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.65f))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (!accessibilityEnabled) showScrollDisclosure = true
                            else openSettings()
                        }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(21.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Auto scroll detection", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        when {
                            !accessibilityEnabled -> Text(
                                "Tap to enable focus-mode scroll guard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            !companionOpts.scrollDetectionEnabled -> Text(
                                "Off · tap to manage Focus guard",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            cycle?.phase == "RUNNING" -> Text(
                                "Paused during scrolling break",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            focus != null -> Text(
                                if (focus?.running != false) "Focus guard active · 12s detection"
                                else "Focus guard stays active while paused",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            else -> Text(
                                "Standby · turns on automatically in Focus mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    SanctuarySwitch(
                        checked = scrollActive,
                        onCheckedChange = { enabled ->
                            if (enabled && !accessibilityEnabled) showScrollDisclosure = true
                            else vm.action { vm.app.companionMode.scrollDetection(enabled) }
                        }
                    )
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Today's adventures", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (allToday.isNotEmpty()) {
                        Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Text(
                                "$doneTodayCount/${allToday.size}",
                                Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                TextButton(onClick = openTasks) { Text("See all") }
            }
        }
        item {
            SoftCard {
                if (today.isEmpty() && completedToday.isEmpty()) {
                    Text("Make room for one small thing.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Add a task when you're ready.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (today.isEmpty() && completedToday.isNotEmpty()) {
                    Text("All today's adventures completed!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Your ticked tasks are saved below and in Completed.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                today.forEachIndexed { index, task ->
                    if (index > 0) HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                    TaskRow(
                        task,
                        { completeWithTick(task) },
                        { editing = task },
                        {
                            if (vm.focus.value == null) vm.action {
                                vm.repository.startFocus(task.minutes, task)
                                BreakTimerService.start(vm.app)
                            }
                            openFocus()
                        },
                        compact = true,
                        tickedOverride = tickingIds[task.id] == true,
                        reducedMotion = pref.reducedMotion
                    )
                }
                if (completedToday.isNotEmpty()) {
                    if (today.isNotEmpty()) HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                    CompletedSectionHeader(
                        title = "Completed tasks",
                        count = completedToday.size,
                        showCheck = true,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showHomeCompleted = !showHomeCompleted }
                            .padding(vertical = 4.dp),
                        trailing = {
                            Icon(
                                if (showHomeCompleted) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                contentDescription = if (showHomeCompleted) "Collapse completed tasks" else "Expand completed tasks",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    )
                    if (showHomeCompleted) {
                        completedToday.take(5).forEachIndexed { index, task ->
                            if (index > 0) HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.45f))
                            TaskRow(
                                task,
                                {},
                                { editing = task },
                                {},
                                compact = true,
                                reducedMotion = pref.reducedMotion
                            )
                        }
                        if (completedToday.size > 5) {
                            TextButton(onClick = openTasks) { Text("View all ${completedToday.size} completed") }
                        }
                    }
                }
                TextButton(onClick = openTasks) { Icon(Icons.Outlined.Add, null); Text(" Add an adventure") }
            }
        }
        item {
            SandSecondaryButton(
                label = "I can't start",
                onClick = { help = true },
                leadingIcon = Icons.Outlined.AutoAwesome
            )
        }
    }
    editing?.let { task -> TaskEditor(task, goals, { editing = null }, { vm.action { vm.repository.saveTask(it); editing = null } }) }
    if (help) CantStartDialog(vm, { help = false }, openFocus)
    if (breakSetup) BreakSetupDialog(vm, onDismiss = { breakSetup = false }, onStarted = { breakSetup = false; openFocus() })
    if (focusBreakSetup) {
        FocusBreakDialog(
            onDismiss = { focusBreakSetup = false },
            onStart = { minutes ->
                focus?.let { current ->
                    vm.action {
                        vm.app.breaks.beginFocusBreak(current.id, minutes)
                        BreakTimerService.start(vm.app)
                        focusBreakSetup = false
                        openFocus()
                    }
                }
            }
        )
    }
    if (showScrollDisclosure) {
        ScrollAccessibilityDisclosureDialog(
            onDismiss = { showScrollDisclosure = false },
            onOpenAccessibility = {
                showScrollDisclosure = false
                try { context.startActivity(ScrollDetectorService.settingsIntent()) } catch (_: RuntimeException) {}
            },
            onOpenAppInfo = {
                showScrollDisclosure = false
                try {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
                } catch (_: RuntimeException) {}
            }
        )
    }
}

@Composable
private fun HomeTimerSummary(vm: KinViewModel, rest: BreakSession?, focus: FocusSession?) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val pending = rest?.takeIf { it.phase in listOf("RUNNING", "PAUSED", "DUE") }
    var left by remember { mutableLongStateOf(0) }
    var pauseLeft by remember { mutableLongStateOf(0) }
    LaunchedEffect(pending, focus, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                left = if (pending != null) vm.app.breaks.remaining(pending) else focus?.let(vm.repository::remaining) ?: 0
                val currentFocus = focus
                if (pending == null && currentFocus != null && !currentFocus.running) {
                    pauseLeft = vm.repository.pauseRemaining(currentFocus)
                    if (pauseLeft == 0L) vm.repository.refreshFocus(currentFocus.id)
                } else {
                    pauseLeft = 0
                }
                delay(500)
            }
        }
    }
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    when {
                        pending?.isFocusBreak() == true -> "MID-FOCUS BREAK"
                        pending != null -> "SCROLLING BREAK"
                        focus?.running == false -> "FOCUS PAUSED"
                        else -> "FOCUS SESSION"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(pending?.taskTitle ?: focus?.taskTitle.orEmpty(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (pending == null && focus?.running == false) {
                    Text(
                        "Auto-resumes in ${app.kin.services.BreakNotifications.format(pauseLeft)} · Scroll guard active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(app.kin.services.BreakNotifications.format(left), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TasksScreen(vm: KinViewModel, openFocus: () -> Unit, requestedTaskId: Long? = null, requestId: Int = 0) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val steps by vm.subtasks.collectAsStateWithLifecycle()
    val pref by vm.preferences.collectAsStateWithLifecycle()
    val reducedMotion = pref?.reducedMotion ?: false
    val palette = KinPalette.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var showAll by rememberSaveable { mutableStateOf(false) }
    var showInlineCompleted by rememberSaveable { mutableStateOf(true) }
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Task?>(null) }
    var deleting by remember { mutableStateOf<Task?>(null) }
    var help by remember { mutableStateOf(false) }
    var helpTaskId by remember { mutableStateOf<Long?>(null) }
    var optionsId by rememberSaveable { mutableStateOf<Long?>(null) }
    var options by remember { mutableStateOf<Task?>(null) }
    var handledRequest by rememberSaveable { mutableIntStateOf(-1) }
    val tickingIds = remember { mutableStateMapOf<Long, Boolean>() }
    fun completeWithTick(task: Task) {
        if (task.resolved || tickingIds[task.id] == true) return
        if (reducedMotion) {
            vm.action { vm.repository.completeTask(task.id) }
        } else {
            tickingIds[task.id] = true
            vm.action {
                delay(420)
                vm.repository.completeTask(task.id)
                tickingIds.remove(task.id)
            }
        }
    }
    LaunchedEffect(requestedTaskId, requestId) {
        if (requestedTaskId != null && handledRequest != requestId) {
            handledRequest = requestId
            optionsId = requestedTaskId
        }
    }
    LaunchedEffect(optionsId) {
        options = null
        optionsId?.let { id ->
            vm.action {
                val task = vm.repository.dao.task(id)
                if (optionsId == id) {
                    if (task == null) { optionsId = null; error("This adventure was deleted.") }
                    options = task
                }
            }
        }
    }
    val filtered = tasks.filter { task ->
        (when (tab) { 0 -> !task.resolved && task.today(); 1 -> !task.resolved && !task.today(); else -> task.resolved }) &&
            (task.title.contains(query, true) || task.category.contains(query, true))
    }
    val shown = if (tab == 0 && !showAll && query.isEmpty()) filtered.take(3) else filtered
    val completedInTab = if (tab == 2) emptyList() else tasks.filter { task ->
        task.completed && (if (tab == 0) task.today() else !task.today()) &&
            (task.title.contains(query, true) || task.category.contains(query, true))
    }
    val completedList = if (tab == 2) filtered.filter { it.completed } else emptyList()
    val skippedList = if (tab == 2) filtered.filter { it.skipped } else emptyList()
    val bgColor = MaterialTheme.colorScheme.background

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(172.dp)
        ) {
            Image(
                painter = painterResource(R.drawable.art_tasks_mountains),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.92f)
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to bgColor,
                            0.38f to bgColor.copy(alpha = 0.55f),
                            1.0f to Color.Transparent
                        )
                    )
            )
        }
        LazyColumn(
            Modifier.fillMaxSize().testTag("tasks_screen"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                PageTitle("Your adventures", "One step is a perfect start.") {
                    val btnShape = CircleShape
                    Surface(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(btnShape)
                            .background(Brush.linearGradient(listOf(palette.forestStart, palette.forestEnd)), btnShape)
                            .clickable(role = Role.Button) { editing = null; showEditor = true },
                        shape = btnShape,
                        color = Color.Transparent,
                        contentColor = Color.White
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Add, contentDescription = "Create task", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
            item {
                SanctuarySegmentedTabs(
                    options = listOf(0 to "Today", 1 to "Later", 2 to "Completed"),
                    selectedOption = tab,
                    onSelect = { tab = it }
                )
            }
            if (tasks.size > 3 || query.isNotEmpty()) item {
                OutlinedTextField(
                    query,
                    { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Find a task or category") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    shape = RoundedCornerShape(18.dp),
                    singleLine = true
                )
            }
            if (shown.isEmpty()) item {
                SoftCard {
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KinSparkleIcon(
                            color = MaterialTheme.colorScheme.primary,
                            size = 26.dp
                        )
                        Text(
                            when {
                                tab == 2 -> "Your completed adventures live here."
                                completedInTab.isNotEmpty() -> "All caught up!"
                                else -> "Room for something small"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            if (tab != 2 && completedInTab.isNotEmpty()) "Your completed tasks are stored below."
                            else "Add an adventure when you're ready.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (tab != 2) {
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QuickSuggestionPill("2-min tidy", Icons.Outlined.HourglassEmpty) {
                                    vm.action { vm.repository.saveTask(Task(title = "2-min tidy", category = "Home", minutes = 2)) }
                                }
                                QuickSuggestionPill("Drink water", Icons.Outlined.WaterDrop) {
                                    vm.action { vm.repository.saveTask(Task(title = "Drink water", category = "Health", minutes = 2)) }
                                }
                                QuickSuggestionPill("Read 2 pages", Icons.AutoMirrored.Outlined.MenuBook) {
                                    vm.action { vm.repository.saveTask(Task(title = "Read 2 pages", category = "Study", minutes = 5)) }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            ForestPrimaryButton(
                                label = "Feeling stuck? Break it down",
                                onClick = { helpTaskId = null; help = true },
                                trailingChevron = true,
                                height = 50.dp
                            )
                        }
                    }
                }
            }
            if (tab == 2) {
                if (completedList.isNotEmpty()) {
                    item(key = "completed_header") {
                        CompletedSectionHeader(
                            title = "Completed tasks",
                            count = completedList.size,
                            showCheck = true,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(completedList, key = { "done_${it.id}" }) { task ->
                        SoftCard {
                            TaskRow(
                                task,
                                {},
                                { editing = task; showEditor = true },
                                {},
                                reducedMotion = reducedMotion
                            )
                            if (task.description.isNotBlank()) Text(task.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TaskSteps(vm, task, steps.filter { it.taskId == task.id })
                        }
                    }
                }
                if (skippedList.isNotEmpty()) {
                    item(key = "skipped_header") {
                        CompletedSectionHeader(
                            title = "Skipped",
                            count = skippedList.size,
                            showCheck = false,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(skippedList, key = { "skip_${it.id}" }) { task ->
                        SoftCard {
                            TaskRow(
                                task,
                                {},
                                { editing = task; showEditor = true },
                                {},
                                reducedMotion = reducedMotion
                            )
                            if (task.description.isNotBlank()) Text(task.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            TaskSteps(vm, task, steps.filter { it.taskId == task.id })
                        }
                    }
                }
            } else {
                items(shown, key = { it.id }) { task ->
                    SoftCard {
                        TaskRow(
                            task,
                            { completeWithTick(task) },
                            { editing = task; showEditor = true },
                            {
                                if (vm.focus.value == null) vm.action {
                                    vm.repository.startFocus(task.minutes, task)
                                    BreakTimerService.start(vm.app)
                                }
                                openFocus()
                            },
                            tickedOverride = tickingIds[task.id] == true,
                            reducedMotion = reducedMotion
                        )
                        if (task.description.isNotBlank()) Text(task.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TaskSteps(vm, task, steps.filter { it.taskId == task.id })
                        if (!task.resolved) TextButton(onClick = { optionsId = task.id }) { Text("Options for ${task.title}") }
                        if (task.snoozeCount >= 3 && !task.resolved) Text("Starting can be hard. Want to make this smaller?", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (tab == 0 && filtered.size > 3 && query.isEmpty()) item {
                    TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Focus on three" else "Show all ${filtered.size} adventures") }
                }
                if (shown.isNotEmpty()) item {
                    ForestPrimaryButton(
                        label = "Feeling stuck? Break it down",
                        onClick = { helpTaskId = null; help = true },
                        trailingChevron = true
                    )
                }
                if (completedInTab.isNotEmpty()) {
                    item(key = "inline_completed_section") {
                        SoftCard {
                            CompletedSectionHeader(
                                title = "Completed tasks",
                                count = completedInTab.size,
                                showCheck = true,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showInlineCompleted = !showInlineCompleted }
                                    .padding(vertical = 2.dp),
                                trailing = {
                                    Icon(
                                        if (showInlineCompleted) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                        contentDescription = if (showInlineCompleted) "Collapse completed tasks" else "Expand completed tasks",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                            if (showInlineCompleted) {
                                completedInTab.forEachIndexed { index, task ->
                                    if (index > 0) HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.55f))
                                    TaskRow(
                                        task,
                                        {},
                                        { editing = task; showEditor = true },
                                        {},
                                        compact = true,
                                        reducedMotion = reducedMotion
                                    )
                                }
                                TextButton(onClick = { tab = 2 }) { Text("View all in Completed") }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showEditor) TaskEditor(
        editing,
        goals,
        { showEditor = false },
        { vm.action { vm.repository.saveTask(it); showEditor = false } },
        onDelete = editing?.let { task -> { deleting = task; showEditor = false } },
        onSnooze = editing?.let { task -> { vm.action { vm.repository.snooze(task.id); showEditor = false } } }
    )
    deleting?.let { task ->
        SanctuaryDialog(
            title = "Delete this adventure?",
            tone = SanctuaryWindowTone.TERRACOTTA,
            onDismiss = { deleting = null },
            actions = {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SanctuaryOutlinedButton("Keep it", onClick = { deleting = null }, modifier = Modifier.weight(1f), height = 44.dp)
                    SandSecondaryButton(
                        label = "Delete",
                        onClick = { vm.action { vm.repository.deleteTask(task.id) }; deleting = null },
                        modifier = Modifier.weight(1f),
                        height = 44.dp
                    )
                }
            }
        ) {
            Text(
                "${task.title} will be removed. Your earned XP stays with you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    options?.takeIf { optionsId == it.id }?.let { snapshot ->
        val task = tasks.firstOrNull { it.id == snapshot.id } ?: snapshot
        TaskOptions(
            vm,
            task,
            { optionsId = null },
            { optionsId = null; editing = task; showEditor = true },
            { optionsId = null; helpTaskId = task.id; help = true },
            openFocus
        )
    }
    if (help) CantStartDialog(vm, { help = false }, openFocus, helpTaskId)
}

@Composable
private fun CompletedSectionHeader(
    title: String,
    count: Int,
    showCheck: Boolean,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = KinPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (showCheck) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(palette.forestStart, palette.forestEnd)), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (showCheck) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                count.toString(),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                style = MaterialTheme.typography.labelSmall,
                color = if (showCheck) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun QuickSuggestionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val palette = KinPalette.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = palette.stonePill.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
