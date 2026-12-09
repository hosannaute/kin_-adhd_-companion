package app.kin.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import app.kin.data.*
import app.kin.domain.*
import app.kin.features.KinViewModel
import app.kin.services.*
import kotlinx.coroutines.*

@Composable
fun BreakPermissions() {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifications by remember { mutableStateOf(Notifications.allowed(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlay = Settings.canDrawOverlays(context)
                notifications = Notifications.allowed(context)
            }
        }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    Text(
        if (overlay) "Companion window is allowed." else "Allow the companion window to see a large reminder over other apps.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (!overlay) {
        SanctuaryOutlinedButton(
            label = "Allow companion window",
            onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())) },
            height = 44.dp
        )
    }
    Text(
        if (notifications) "Notifications are available as a fallback." else "Notifications are off. Without either permission, return to KIN to see the reminder.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (!notifications) {
        SanctuaryOutlinedButton(
            label = "Allow break notifications",
            onClick = { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) },
            height = 44.dp
        )
    }
}

@Composable
fun BreakSetupDialog(
    vm: KinViewModel,
    initialTaskId: Long? = null,
    onDismiss: () -> Unit,
    onStarted: () -> Unit = onDismiss,
    initialMinutes: Int? = null
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val recent by vm.timerOptions.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val pref by vm.preferences.collectAsStateWithLifecycle()
    val options = recent ?: return
    val initial = tasks.firstOrNull { it.id == initialTaskId && !it.resolved }
        ?: tasks.firstOrNull { it.id == options.taskId && !it.resolved } ?: tasks.firstOrNull { !it.resolved }
    var taskId by rememberSaveable { mutableStateOf(initial?.id) }
    var goalId by rememberSaveable {
        mutableStateOf(
            if (options.taskId == initial?.id) options.goalId.takeIf { id -> goals.any { it.id == id && !it.achieved } }
            else initial?.goalId?.takeIf { id -> goals.any { it.id == id && !it.achieved } }
        )
    }
    var minutes by rememberSaveable { mutableStateOf((initialMinutes ?: options.breakMinutes).toString()) }
    var taskPicked by rememberSaveable { mutableStateOf(false) }
    var goalPicked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(tasks, goals) {
        if (!taskPicked && taskId == null) taskId = initial?.id
        if (!goalPicked) {
            goalId = if (options.taskId == taskId) options.goalId.takeIf { id -> goals.any { it.id == id && !it.achieved } }
            else tasks.firstOrNull { it.id == taskId }?.goalId?.takeIf { id -> goals.any { it.id == id && !it.achieved } }
        }
    }

    var quickTaskTitle by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val pendingTasks = tasks.filter { !it.resolved }
    val canBegin = !saving && minutes.toIntOrNull() in 1..180 && (taskId != null || quickTaskTitle.isNotBlank())
    SanctuaryDialog(
        title = "Plan a scrolling break",
        subtitle = "Choose the task you'll return to when the timer finishes.",
        stage = Evolution.at(companion?.xp ?: 0),
        reducedMotion = pref?.reducedMotion ?: false,
        mood = CreatureMood.WAVING,
        onDismiss = onDismiss,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryOutlinedButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f), height = 46.dp)
                ForestPrimaryButton(
                    label = "Begin break",
                    enabled = canBegin,
                    onClick = {
                        saving = true
                        vm.action {
                            try {
                                val resolvedTaskId = if (quickTaskTitle.isNotBlank()) {
                                    vm.repository.saveTask(Task(title = quickTaskTitle.trim(), goalId = goalId))
                                } else {
                                    taskId!!
                                }
                                vm.app.timerPreferences.breakChoice(minutes.toInt(), resolvedTaskId, goalId)
                                vm.app.breaks.begin(resolvedTaskId, goalId, minutes.toInt())
                                BreakTimerService.start(vm.app)
                                onStarted()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                saving = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    ) {
        Text(
            "Choose the task you'll return to. When the break ends, your companion will help you start.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MinutesPicker(minutes, { minutes = it }, if (initialMinutes == 1) listOf(1, 5, 10, 15, 20) else listOf(5, 10, 15, 20), "Break minutes")
        if (pendingTasks.isNotEmpty()) {
            ChoiceList(
                "Return to task",
                tasks.firstOrNull { it.id == taskId }?.title ?: "Choose a task",
                pendingTasks.map { it.id.toString() to it.title }
            ) { id ->
                taskPicked = true; goalPicked = false; quickTaskTitle = ""; taskId = id.toLong()
                goalId = tasks.firstOrNull { it.id == taskId }?.goalId?.takeIf { key -> goals.any { it.id == key && !it.achieved } }
            }
        }
        OutlinedTextField(
            value = quickTaskTitle,
            onValueChange = { quickTaskTitle = it.take(120) },
            label = { Text(if (pendingTasks.isEmpty()) "Task to return to" else "Or type a new quick task") },
            placeholder = { Text("e.g. Read 2 pages, reply to email") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        ChoiceList(
            "Personal goal",
            goals.firstOrNull { it.id == goalId }?.title ?: "Use just my task",
            listOf("0" to "Use just my task") + goals.filter { !it.achieved }.map { it.id.toString() to it.title }
        ) { goalPicked = true; goalId = it.toLong().takeIf { id -> id > 0 } }
        BreakPermissions()
        Text(
            "Your timer stays at the screen edge. Tap for controls. At zero, a large reminder appears and your chosen alert plays. Quiet hours and phone sound settings apply.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
fun FocusBreakDialog(onDismiss: () -> Unit, onStart: (Int) -> Unit) {
    var minutes by rememberSaveable { mutableStateOf("5") }
    var saving by remember { mutableStateOf(false) }
    val valid = !saving && minutes.toIntOrNull() in 1..BreakPolicy.MAX_FOCUS_BREAK_MINUTES
    SanctuaryDialog(
        title = "Take a scrolling break",
        subtitle = "Max ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} min · 1 per session · no snooze",
        tone = SanctuaryWindowTone.AMBER,
        onDismiss = onDismiss,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryOutlinedButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f), height = 46.dp)
                ForestPrimaryButton(
                    label = "Begin break",
                    enabled = valid,
                    onClick = {
                        saving = true
                        onStart(minutes.toInt())
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    ) {
        Text(
            "Your focus session will pause while you rest. Strict focus rules: max ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} minutes, 1 break per session, and no snooze.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        MinutesPicker(
            minutes,
            { minutes = it },
            listOf(3, 5, 10),
            "Break minutes (1–${BreakPolicy.MAX_FOCUS_BREAK_MINUTES})",
            maxMinutes = BreakPolicy.MAX_FOCUS_BREAK_MINUTES
        )
        Text(
            "At 00:00, your return-to-focus prompt will appear and sound an alert so you can jump right back in.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ActiveBreakScreen(vm: KinViewModel, value: BreakSession, onStart: () -> Unit) {
    val pref by vm.preferences.collectAsStateWithLifecycle()
    val options = pref ?: return
    var left by remember(value.id) { mutableLongStateOf(vm.app.breaks.remaining(value)) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val status by BreakTimerService.status.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val isFocusBreak = value.isFocusBreak()
    val palette = KinPalette.current
    LaunchedEffect(value, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                left = vm.app.breaks.remaining(value)
                vm.app.breaks.refresh(value.id)
                delay(500)
            }
        }
    }
    val windowAllowed by rememberWindowPermission()
    Column(
        Modifier.fillMaxSize().testTag("break_screen").verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        PageTitle(
            if (isFocusBreak) "Your mid-focus break" else "Your scrolling break",
            if (isFocusBreak) "Brief rest. Your focus session is paused." else "Rest now. Return with one small step.",
            showSparkle = true
        )
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color(0xFF284838))
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(palette.heroStart, palette.heroEnd)))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompanionMedallion(Evolution.at(companion?.xp ?: 0), options.reducedMotion, size = 84.dp, mood = CreatureMood.WAVING)
                Text(
                    if (value.phase == "DUE") "Time to return" else BreakNotifications.format(left),
                    style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF8F7F2)
                )
                Text(
                    when (value.phase) {
                        "PAUSED" -> "Break paused"
                        "DUE" -> if (isFocusBreak) "Your paused focus session is waiting." else "Choose your focus time when you're ready."
                        else -> if (isFocusBreak) "Focus is paused until this timer ends." else "Your timer stays on screen while you scroll."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD2DBD4)
                )
            }
        }
        SoftCard {
            Text(
                if (isFocusBreak) "PAUSED FOCUS SESSION" else "RETURN TO",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(value.taskTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (value.goalTitle.isNotBlank()) Text(value.goalTitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (value.snoozeCount > 0 && !isFocusBreak) Text(BreakPolicy.message(value.taskTitle, value.goalTitle, value.snoozeCount, options.reminderStyle))
            ForestPrimaryButton(
                label = if (isFocusBreak) "Return to focus" else "Start task",
                onClick = onStart
            )
            var confirmSnooze by remember { mutableStateOf(false) }
            var confirmStop by remember { mutableStateOf(false) }
            when (value.phase) {
                "RUNNING" -> if (!isFocusBreak) SandSecondaryButton(label = "Pause break", onClick = { vm.action { vm.app.breaks.pause(value.id, value.revision) } }, height = 46.dp)
                "PAUSED" -> SandSecondaryButton(label = "Resume break", onClick = { vm.action { vm.app.breaks.resume(value.id, value.revision) } }, height = 46.dp)
                "DUE" -> if (!isFocusBreak && AlertPolicy.canSnooze(value.snoozeCount, options.snoozeLimit)) {
                    SanctuaryOutlinedButton(label = "Snooze ${options.snoozeMinutes} min", onClick = { confirmSnooze = true }, height = 46.dp)
                }
            }
            if (isFocusBreak) {
                Text(
                    "Mid-focus breaks are capped at ${BreakPolicy.MAX_FOCUS_BREAK_MINUTES} min and can't be paused or snoozed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { confirmStop = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Stop break", color = MaterialTheme.colorScheme.error)
            }
            if (confirmSnooze) {
                SanctuaryDialog(
                    title = "Are you sure?",
                    tone = SanctuaryWindowTone.AMBER,
                    stage = Evolution.at(companion?.xp ?: 0),
                    reducedMotion = options.reducedMotion,
                    mood = CreatureMood.THINKING,
                    onDismiss = { confirmSnooze = false },
                    actions = {
                        ForestPrimaryButton("Go back", onClick = { confirmSnooze = false }, height = 46.dp)
                        SanctuaryOutlinedButton(
                            label = "Yes, snooze ${options.snoozeMinutes} min",
                            onClick = {
                                confirmSnooze = false
                                vm.action {
                                    if (vm.app.breaks.snooze(value.id, value.revision))
                                        vm.app.breaks.dao.breakSession(value.id)?.let { BreakNotifications.snoozed(vm.app, it) }
                                }
                            },
                            height = 46.dp
                        )
                    }
                ) {
                    Text(
                        "Snoozing adds ${options.snoozeMinutes} more minutes before returning to \"${value.taskTitle}\". Ready to start one small step instead?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (confirmStop) {
                SanctuaryDialog(
                    title = "Are you sure?",
                    tone = SanctuaryWindowTone.TERRACOTTA,
                    stage = Evolution.at(companion?.xp ?: 0),
                    reducedMotion = options.reducedMotion,
                    mood = CreatureMood.THINKING,
                    onDismiss = { confirmStop = false },
                    actions = {
                        ForestPrimaryButton("Go back", onClick = { confirmStop = false }, height = 46.dp)
                        SanctuaryOutlinedButton(
                            label = "Yes, stop break (-${Rewards.BREAK_STOP_PENALTY} XP)",
                            destructive = true,
                            onClick = {
                                confirmStop = false
                                vm.action { vm.app.breaks.stop(value.id, value.revision, penalizeXp = true) }
                            },
                            height = 46.dp
                        )
                    }
                ) {
                    Text(
                        if (isFocusBreak) {
                            "Stopping this break will also abandon your paused focus session and reduce ${options.name}'s XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                        } else {
                            "Stopping this break without returning to your task will reduce ${options.name}'s XP by ${Rewards.BREAK_STOP_PENALTY} XP."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        if (!status.running) {
            Text("The timer is saved. Restart its floating control to keep it nearby.", style = MaterialTheme.typography.bodySmall)
            SanctuaryOutlinedButton(label = "Restart timer", onClick = { BreakTimerService.start(vm.app) }, height = 44.dp)
        } else {
            Text(
                "Drag the floating timer to either edge. Tap it for controls.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!windowAllowed) BreakPermissions()
    }
}

@Composable
fun BreakCycleHost(
    vm: KinViewModel,
    pref: UserPreferences,
    entry: BreakEntry?,
    requestId: Int,
    openFocus: () -> Unit,
    currentRoute: String? = null
) {
    val active by vm.activeBreak.collectAsStateWithLifecycle()
    val activeFocus by vm.focus.collectAsStateWithLifecycle()
    val finishedFocus by vm.finishedFocus.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val internalRequest by vm.breakFocusRequest.collectAsStateWithLifecycle()
    val choosingFocus by vm.focusSetupRequested.collectAsStateWithLifecycle()
    var handled by rememberSaveable { mutableIntStateOf(-1) }
    var pickerId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pickerRevision by rememberSaveable { mutableIntStateOf(-1) }
    var dismissedDue by rememberSaveable { mutableStateOf("") }
    var dismissedCongratsId by rememberSaveable { mutableLongStateOf(0L) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val promptOwner = remember { "break-dialog:${java.util.UUID.randomUUID()}" }
    LaunchedEffect(internalRequest) {
        internalRequest?.let {
            pickerId = it.id; pickerRevision = it.revision; dismissedDue = "${it.id}:${it.revision}"
            vm.clearBreakFocusRequest()
        }
    }
    LaunchedEffect(entry, requestId) {
        if (entry != null && handled != requestId) {
            handled = requestId
            vm.action {
                val value = vm.app.breaks.refresh(entry.id)
                require(value != null && value.revision == entry.revision && value.phase in listOf("RUNNING", "PAUSED", "DUE")) {
                    "This break changed or ended. Use its current Start task button."
                }
                if (value.isFocusBreak()) {
                    vm.app.breaks.resumeFocusFromBreak(value.id, value.revision)
                    dismissedDue = "${value.id}:${value.revision}"
                    openFocus()
                } else {
                    pickerId = value.id; pickerRevision = value.revision
                    dismissedDue = "${value.id}:${value.revision}"
                }
            }
        }
    }
    val value = active
    if (value != null && value.phase == "DUE" && pickerId == null && dismissedDue != "${value.id}:${value.revision}") {
        DisposableEffect(value.id, lifecycle) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    BreakPromptVisibility.acquire(promptOwner)
                    BreakPromptVisibility.acquireModal(promptOwner)
                }
                if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_DESTROY) {
                    BreakPromptVisibility.release(promptOwner)
                    BreakPromptVisibility.releaseModal(promptOwner)
                }
            }
            lifecycle.addObserver(observer)
            if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                BreakPromptVisibility.acquire(promptOwner)
                BreakPromptVisibility.acquireModal(promptOwner)
            }
            onDispose {
                lifecycle.removeObserver(observer)
                BreakPromptVisibility.release(promptOwner)
                BreakPromptVisibility.releaseModal(promptOwner)
            }
        }
        androidx.compose.ui.window.Dialog(
            onDismissRequest = {},
            properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            BreakPromptPanel(
                value = value,
                pref = pref,
                stage = Evolution.at(companion?.xp ?: 0),
                pausedFocusRemainingMillis = if (value.isFocusBreak()) activeFocus?.let(vm.repository::remaining) else null,
                onStart = {
                    dismissedDue = "${value.id}:${value.revision}"
                    if (value.isFocusBreak()) {
                        vm.action {
                            if (vm.app.breaks.resumeFocusFromBreak(value.id, value.revision)) {
                                BreakTimerService.start(vm.app)
                            }
                            openFocus()
                        }
                    } else {
                        pickerId = value.id
                        pickerRevision = value.revision
                    }
                },
                onSnooze = {
                    vm.action {
                        if (vm.app.breaks.snooze(value.id, value.revision))
                            vm.app.breaks.dao.breakSession(value.id)?.let { BreakNotifications.snoozed(vm.app, it) }
                    }
                },
                onStop = { vm.action { vm.app.breaks.stop(value.id, value.revision, penalizeXp = true) } }
            )
        }
    }
    val done = finishedFocus
    if (done != null && !choosingFocus && currentRoute !in listOf("home", "focus") && dismissedCongratsId != done.id && value == null && pickerId == null) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { dismissedCongratsId = done.id }) {
            FocusCompletionOverlayPanel(
                session = done,
                companionName = pref.name,
                stage = Evolution.at(companion?.xp ?: 0),
                reducedMotion = pref.reducedMotion,
                onBreak = {
                    dismissedCongratsId = done.id
                    vm.requestCompletedBreak(done.id)
                    openFocus()
                },
                onStop = {
                    dismissedCongratsId = done.id
                    vm.dismissFinished(done.id)
                }
            )
        }
    }
    if (pickerId != null) {
        if (value != null && value.id == pickerId && !value.isFocusBreak() && value.phase in listOf("RUNNING", "PAUSED", "DUE"))
            FocusDurationDialog(vm, value, pickerRevision, { pickerId = null }, { pickerId = null; openFocus() })
        else if (value != null) {
            LaunchedEffect(value) { pickerId = null }
        }
    }
}

@Composable
fun FocusDurationDialog(vm: KinViewModel, value: BreakSession, revision: Int, onDismiss: () -> Unit, onStarted: () -> Unit) {
    val recent by vm.timerOptions.collectAsStateWithLifecycle()
    val companion by vm.companion.collectAsStateWithLifecycle()
    val pref by vm.preferences.collectAsStateWithLifecycle()
    val options = recent ?: return
    var minutes by rememberSaveable(value.id) { mutableStateOf(options.focusMinutes.toString()) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val previewXp = minutes.toIntOrNull()?.takeIf { it in 1..180 }?.let(Rewards::focus)
    SanctuaryDialog(
        title = "How long do you want to focus?",
        subtitle = value.taskTitle,
        stage = Evolution.at(companion?.xp ?: 0),
        reducedMotion = pref?.reducedMotion ?: false,
        mood = CreatureMood.WAVING,
        onDismiss = onDismiss,
        actions = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SanctuaryOutlinedButton("Cancel", onClick = onDismiss, modifier = Modifier.weight(1f), height = 46.dp)
                ForestPrimaryButton(
                    label = "Begin focus",
                    enabled = !saving && minutes.toIntOrNull() in 1..180,
                    onClick = {
                        saving = true
                        vm.action {
                            try {
                                vm.app.timerPreferences.focusChoice(minutes.toInt(), value.taskId)
                                vm.app.breaks.startFocus(value.id, revision, minutes.toInt())
                                BreakTimerService.start(vm.app)
                                onStarted()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message
                            } finally {
                                saving = false
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                    height = 46.dp
                )
            }
        }
    ) {
        MinutesPicker(minutes, { minutes = it }, listOf(5, 10, 15, 25, 45), "Focus minutes")
        previewXp?.let { XpBadge("Complete for +$it XP · Longer = more XP") }
        Text(
            "Your break ends when you start this focus session. Finishing early awards no XP.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}
