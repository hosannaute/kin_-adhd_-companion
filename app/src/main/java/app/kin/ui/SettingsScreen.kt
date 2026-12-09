package app.kin.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.R
import app.kin.data.CompanionModeOptions
import app.kin.data.UserPreferences
import app.kin.domain.ReminderStyle
import app.kin.features.KinViewModel
import app.kin.services.FloatingCompanionService
import app.kin.services.ScrollDetectorService

private enum class SettingsCategory {
    SCROLL_GUARD,
    TIMERS_SOUNDS,
    COMPANION_PRIVACY
}

@Composable
fun SettingsScreen(vm: KinViewModel, pref: UserPreferences, openFocus: () -> Unit, onBack: () -> Unit = {}) {
    var setup by rememberSaveable { mutableStateOf(false) }
    if (setup) { PermissionSetupScreen(vm, onBack = { setup = false }) { setup = false }; return }
    var timerCheck by rememberSaveable { mutableStateOf(false) }
    if (timerCheck) { TimerCheckScreen(vm, { timerCheck = false }, openFocus); return }

    var category by rememberSaveable { mutableStateOf<SettingsCategory?>(null) }
    BackHandler(enabled = category != null) { category = null }

    val context = LocalContext.current
    val palette = KinPalette.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.2.0"
    }
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notificationsEnabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    var accessibilityAllowed by remember { mutableStateOf(ScrollDetectorService.isEnabled(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlay = Settings.canDrawOverlays(context)
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                accessibilityAllowed = ScrollDetectorService.isEnabled(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val companionOpts by vm.app.companionMode.flow.collectAsStateWithLifecycle(CompanionModeOptions())
    val floatingStatus by FloatingCompanionService.status.collectAsStateWithLifecycle()
    var name by remember(pref.name) { mutableStateOf(pref.name) }
    var savedQuietStart by rememberSaveable {
        mutableIntStateOf(if (pref.quietStart != pref.quietEnd) pref.quietStart else 22)
    }
    var savedQuietEnd by rememberSaveable {
        mutableIntStateOf(if (pref.quietStart != pref.quietEnd) pref.quietEnd else 8)
    }
    LaunchedEffect(pref.quietStart, pref.quietEnd) {
        if (pref.quietStart != pref.quietEnd) {
            savedQuietStart = pref.quietStart
            savedQuietEnd = pref.quietEnd
        }
    }

    when (category) {
        null -> {
            val grantedCount = listOf(overlay, notificationsEnabled, accessibilityAllowed).count { it }
            val scrollOn = accessibilityAllowed && companionOpts.scrollDetectionEnabled
            val quietLabel = if (pref.quietStart == pref.quietEnd) "Off"
            else "%02d:00 – %02d:00".format(pref.quietStart, pref.quietEnd)

            LazyColumn(
                Modifier.fillMaxSize().testTag("settings_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SubpageHeader(
                        title = "Make room for you",
                        subtitle = "Gentle by default. Always in your control.",
                        onBack = onBack,
                        largeTitle = true
                    )
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.62f),
                        border = BorderStroke(1.dp, palette.forestStart.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { setup = true }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    "System & Permissions",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        if (grantedCount == 3) Icons.Outlined.CheckCircle else Icons.Outlined.Tune,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        if (grantedCount == 3) "All permissions active · ${pref.name} companion ready"
                                        else "$grantedCount of 3 permissions active · tap to review",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        "Review permissions",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                        null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            HorizontalDivider(color = palette.forestStart.copy(alpha = 0.16f))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { timerCheck = true }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Timer,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    "Check timer on this phone",
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    SettingsGroupLabel("SCROLL & FLOATING")
                    Spacer(Modifier.height(6.dp))
                    SettingsGroupCard {
                        SettingsNavRow(
                            icon = Icons.Outlined.SwapVert,
                            title = "Scroll detection",
                            badge = if (scrollOn) "Focus only" else "Off",
                            badgeActive = scrollOn,
                            onClick = { category = SettingsCategory.SCROLL_GUARD }
                        )
                        SettingsRowDivider()
                        SettingsNavRow(
                            icon = Icons.Outlined.Widgets,
                            title = "Floating companion",
                            badge = if (floatingStatus.running) "Running" else "Off",
                            badgeActive = floatingStatus.running,
                            onClick = { category = SettingsCategory.SCROLL_GUARD }
                        )
                    }
                }

                item {
                    SettingsGroupLabel("TIMERS & ALERTS")
                    Spacer(Modifier.height(6.dp))
                    SettingsGroupCard {
                        SettingsNavRow(
                            icon = Icons.Outlined.NotificationsActive,
                            title = "Timer sounds & alerts",
                            badge = pref.alertMode.label,
                            onClick = { category = SettingsCategory.TIMERS_SOUNDS }
                        )
                        SettingsRowDivider()
                        SettingsNavRow(
                            icon = Icons.Outlined.Bedtime,
                            title = "Reminders & quiet hours",
                            badge = quietLabel,
                            onClick = { category = SettingsCategory.TIMERS_SOUNDS }
                        )
                        SettingsRowDivider()
                        SettingsNavRow(
                            icon = Icons.Outlined.NotificationsNone,
                            title = "Reminder wording & snooze",
                            badge = "${pref.reminderStyle.label} · ${pref.snoozeMinutes} min",
                            onClick = { category = SettingsCategory.TIMERS_SOUNDS }
                        )
                    }
                }

                item {
                    SettingsGroupLabel("COMPANION & DISPLAY")
                    Spacer(Modifier.height(6.dp))
                    SettingsGroupCard {
                        SettingsNavRow(
                            icon = Icons.Outlined.PersonOutline,
                            title = "Companion profile",
                            badge = pref.name,
                            onClick = { category = SettingsCategory.COMPANION_PRIVACY }
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.DarkMode,
                            title = "Dark mode",
                            description = "Softer evening palette",
                            checked = pref.darkMode,
                            onCheckedChange = { vm.savePreferences(pref.copy(darkMode = it)) }
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.BrightnessHigh,
                            title = "Reduced motion",
                            description = "Still artwork with no breathing or blinking",
                            checked = pref.reducedMotion,
                            onCheckedChange = { vm.savePreferences(pref.copy(reducedMotion = it)) }
                        )
                    }
                }

                item {
                    SettingsGroupLabel("BACKUP & PRIVACY")
                    Spacer(Modifier.height(6.dp))
                    SettingsGroupCard {
                        SettingsNavRow(
                            icon = Icons.Outlined.Sync,
                            title = "Backup & restore",
                            onClick = { category = SettingsCategory.COMPANION_PRIVACY }
                        )
                        SettingsRowDivider()
                        SettingsNavRow(
                            icon = Icons.Outlined.Shield,
                            title = "Privacy & offline pledge",
                            badge = "100% offline",
                            onClick = { category = SettingsCategory.COMPANION_PRIVACY }
                        )
                    }
                }

                item {
                    Text(
                        "KIN v$versionName · Offline ADHD companion",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        SettingsCategory.SCROLL_GUARD -> {
            LazyColumn(
                Modifier.fillMaxSize().testTag("settings_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SubpageHeader(
                        title = "Scroll Guard & Floating",
                        subtitle = "Focus-mode scroll guard and floating companion",
                        onBack = { category = null }
                    )
                }
                item { FloatingSettings(vm) }
            }
        }

        SettingsCategory.TIMERS_SOUNDS -> {
            val quietEnabled = pref.quietStart != pref.quietEnd
            val hours = (0..23).map { it.toString() to "%02d:00".format(it) }
            LazyColumn(
                Modifier.fillMaxSize().testTag("settings_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SubpageHeader(
                        title = "Timers & Sounds",
                        subtitle = "Customize how KIN checks in",
                        onBack = { category = null }
                    )
                }
                item { TimerAlertSettings(vm, pref, notificationsEnabled) }
                item {
                    SoftCard {
                        Text(
                            "REMINDERS & QUIET HOURS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        PreferenceSwitch("Allow task reminders", "Turn off anytime for an emergency pause.", pref.reminders) { value ->
                            vm.action {
                                vm.app.preferences.save(pref.copy(reminders = value))
                                if (value) vm.repository.rescheduleAll()
                                else vm.repository.dao.allTasks().forEach { vm.app.scheduler.cancelTask(it.id) }
                            }
                        }
                        Text(
                            if (notificationsEnabled) "Android notifications are enabled." else "Android notifications are off. Tasks and timers still work.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SanctuaryOutlinedButton(
                            label = if (notificationsEnabled) "Android notification settings" else "Enable notifications",
                            onClick = {
                                if (Build.VERSION.SDK_INT >= 33 && !notificationsEnabled) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            },
                            height = 46.dp
                        )
                        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
                        PreferenceSwitch(
                            title = "Quiet hours",
                            description = "Reminders are skipped during quiet hours; timer alerts remain silent.",
                            checked = quietEnabled
                        ) { on ->
                            if (on) {
                                val start = savedQuietStart
                                val end = if (savedQuietEnd == start) (start + 10) % 24 else savedQuietEnd
                                vm.savePreferences(pref.copy(quietStart = start, quietEnd = end))
                            } else {
                                vm.savePreferences(pref.copy(quietStart = 0, quietEnd = 0))
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f)) {
                                ChoiceList("Quiet hours start", "%02d:00".format(pref.quietStart), hours) {
                                    vm.savePreferences(pref.copy(quietStart = it.toInt()))
                                }
                            }
                            Box(Modifier.weight(1f)) {
                                ChoiceList("Quiet hours end", "%02d:00".format(pref.quietEnd), hours) {
                                    vm.savePreferences(pref.copy(quietEnd = it.toInt()))
                                }
                            }
                        }
                    }
                }
                item {
                    SoftCard {
                        Text(
                            "REMINDER CHOICES",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        ChoiceList("Reminder wording", pref.reminderStyle.label, ReminderStyle.entries.map { it.name to it.label }) {
                            vm.action { vm.app.preferences.setReminderStyle(ReminderStyle.valueOf(it)) }
                        }
                        Text(
                            if (pref.reminderStyle == ReminderStyle.GENTLE) "Encouragement and a small next step." else "A direct reminder of your chosen task and goal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ChoiceList("Break snooze length", "${pref.snoozeMinutes} minutes", listOf(5, 10, 15).map { it.toString() to "$it minutes" }) {
                            vm.action { vm.app.preferences.setSnoozeMinutes(it.toInt()) }
                        }
                        ChoiceList("Break snooze limit", if (pref.snoozeLimit == 0) "Unlimited" else "${pref.snoozeLimit} per break", listOf("0" to "Unlimited", "1" to "1 per break", "3" to "3 per break")) {
                            vm.action { vm.app.preferences.setSnoozeLimit(it.toInt()) }
                        }
                        Text(
                            "Reaching your chosen limit removes Snooze. Mid-focus scrolling breaks are always capped at 10 minutes (1 per session) with no snooze.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SanctuaryOutlinedButton(label = "Check timer on this phone", onClick = { timerCheck = true }, height = 46.dp)
                        SandSecondaryButton(label = "Open focus timer", onClick = openFocus)
                    }
                }
            }
        }

        SettingsCategory.COMPANION_PRIVACY -> {
            LazyColumn(
                Modifier.fillMaxSize().testTag("settings_screen"),
                contentPadding = PaddingValues(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    SubpageHeader(
                        title = "Companion & Privacy",
                        subtitle = "Personalize ${pref.name} and secure your data",
                        onBack = { category = null }
                    )
                }
                item {
                    SoftCard {
                        Text(
                            "YOUR COMPANION",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it.take(32) },
                                modifier = Modifier.weight(1f),
                                label = { Text("Companion name") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp)
                            )
                            TextButton(
                                onClick = { vm.savePreferences(pref.copy(name = name)) },
                                enabled = name.isNotBlank() && name != pref.name
                            ) { Text("Save") }
                        }
                        PreferenceSwitch("Dark mode", "A softer evening palette.", pref.darkMode) {
                            vm.savePreferences(pref.copy(darkMode = it))
                        }
                        PreferenceSwitch("Reduced motion", "Still artwork with no breathing or blinking.", pref.reducedMotion) {
                            vm.savePreferences(pref.copy(reducedMotion = it))
                        }
                    }
                }
                item { BackupSettings(vm) }
                item {
                    SoftCard {
                        Text(
                            "PRIVACY & SECURITY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.78f))
                        ) {
                            Row(
                                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.WifiOff, null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("100% offline · private by default", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                            }
                        }
                        Text(
                            "No accounts, ads, analytics, or cloud tracking. Your data stays completely on this device unless you save a backup file. Android automatic backup is disabled; save a backup before uninstalling.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item {
                    Text(
                        "KIN v$versionName · Offline ADHD companion",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SubpageHeader(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    largeTitle: Boolean = false
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (largeTitle) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SettingsGroupLabel(title: String) {
    Text(
        title,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun SettingsGroupCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = KinPalette.current
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.82f))
    ) {
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = KinPalette.current.cardBorder.copy(alpha = 0.65f)
    )
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    badge: String? = null,
    badgeActive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = KinPalette.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Text(
            title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (badge != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badgeActive) MaterialTheme.colorScheme.primaryContainer else palette.stonePill.copy(alpha = 0.72f)
            ) {
                Text(
                    badge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (badgeActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SanctuarySwitch(checked, onCheckedChange)
    }
}

@Composable
private fun PreferenceSwitch(title: String, description: String, checked: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SanctuarySwitch(checked, change)
    }
}
