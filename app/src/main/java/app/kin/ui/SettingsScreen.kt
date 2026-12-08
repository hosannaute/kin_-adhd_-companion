package app.kin.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.kin.R
import app.kin.data.UserPreferences
import app.kin.features.KinViewModel
import app.kin.domain.ReminderStyle

private enum class SettingsFilter(val label: String) {
    ALL("All"),
    SCROLL("Scroll & Floating"),
    TIMERS("Timers & Alerts"),
    COMPANION("Companion"),
    BACKUP("Backup")
}

@Composable
fun SettingsScreen(vm: KinViewModel, pref: UserPreferences, openFocus: () -> Unit, onBack: () -> Unit = {}) {
    var setup by rememberSaveable { mutableStateOf(false) }
    if (setup) { PermissionSetupScreen(vm, onBack = { setup = false }) { setup = false }; return }
    var timerCheck by rememberSaveable { mutableStateOf(false) }
    if (timerCheck) { TimerCheckScreen(vm, { timerCheck = false }, openFocus); return }
    val context = LocalContext.current
    val versionName = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "1.2.0"
    }
    var enabled by remember { mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) enabled = NotificationManagerCompat.from(context).areNotificationsEnabled() }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var name by remember(pref.name) { mutableStateOf(pref.name) }
    var filter by rememberSaveable { mutableStateOf(SettingsFilter.ALL) }
    fun show(section: SettingsFilter) = filter == SettingsFilter.ALL || filter == section
    val chipColors = sanctuaryFilterChipColors()

    LazyColumn(
        Modifier.fillMaxSize().testTag("settings_screen"),
        contentPadding = PaddingValues(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                }
                Column(Modifier.weight(1f)) {
                    Text("Make room for you", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Gentle by default. Always in your control.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsFilter.entries.forEach { tab ->
                    val isSelected = filter == tab
                    FilterChip(
                        selected = isSelected,
                        onClick = { filter = tab },
                        label = { Text(tab.label) },
                        shape = RoundedCornerShape(999.dp),
                        colors = chipColors,
                        border = sanctuaryFilterChipBorder(isSelected)
                    )
                }
            }
        }
        if (show(SettingsFilter.SCROLL)) {
            item { SettingsSectionHeader(Icons.Outlined.TouchApp, "SCROLL DETECTION & FLOATING") }
            item {
                SoftCard {
                    Text("Companion window setup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Check permissions, test a real window over other apps, and review background battery settings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ForestPrimaryButton(
                        label = "Review permissions and test window",
                        onClick = { setup = true },
                        height = 48.dp
                    )
                    SanctuaryOutlinedButton(label = "Check timer on this phone", onClick = { timerCheck = true }, height = 46.dp)
                }
            }
            item { FloatingSettings(vm) }
        }
        if (show(SettingsFilter.TIMERS)) {
            item { SettingsSectionHeader(Icons.Outlined.NotificationsActive, "TIMERS, SOUNDS & REMINDERS") }
            item { TimerAlertSettings(vm, pref, enabled) }
            item {
                SoftCard {
                    Text("Reminders & quiet hours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    PreferenceSwitch("Allow task reminders", "Turn off anytime for an emergency pause.", pref.reminders) { value ->
                        vm.action {
                            vm.app.preferences.save(pref.copy(reminders = value))
                            if (value) vm.repository.rescheduleAll()
                            else vm.repository.dao.allTasks().forEach { vm.app.scheduler.cancelTask(it.id) }
                        }
                    }
                    Text(if (enabled) "Android notifications are enabled." else "Android notifications are off. Tasks and timers still work.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SanctuaryOutlinedButton(
                        label = if (enabled) "Android notification settings" else "Enable notifications",
                        onClick = {
                            if (Build.VERSION.SDK_INT >= 33 && !enabled) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        },
                        height = 46.dp
                    )
                    val hours = (0..23).map { it.toString() to "%02d:00".format(it) }
                    ChoiceList("Quiet hours start", "%02d:00".format(pref.quietStart), hours) { vm.savePreferences(pref.copy(quietStart = it.toInt())) }
                    ChoiceList("Quiet hours end", "%02d:00".format(pref.quietEnd), hours) { vm.savePreferences(pref.copy(quietEnd = it.toInt())) }
                    Text("Equal hours turn quiet hours off. Task reminders during quiet hours are skipped; timer reminders remain visible and silent.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                SoftCard {
                    Text("Reminder choices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ChoiceList("Reminder wording", pref.reminderStyle.label, ReminderStyle.entries.map { it.name to it.label }) { vm.action { vm.app.preferences.setReminderStyle(ReminderStyle.valueOf(it)) } }
                    Text(if (pref.reminderStyle == ReminderStyle.GENTLE) "Encouragement and a small next step." else "A direct reminder of your chosen task and goal.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChoiceList("Break snooze length", "${pref.snoozeMinutes} minutes", listOf(5, 10, 15).map { it.toString() to "$it minutes" }) { vm.action { vm.app.preferences.setSnoozeMinutes(it.toInt()) } }
                    ChoiceList("Break snooze limit", if (pref.snoozeLimit == 0) "Unlimited" else "${pref.snoozeLimit} per break", listOf("0" to "Unlimited", "1" to "1 per break", "3" to "3 per break")) { vm.action { vm.app.preferences.setSnoozeLimit(it.toInt()) } }
                    Text("Reaching your chosen limit removes Snooze. Mid-focus scrolling breaks are always capped at 10 minutes (1 per session) with no snooze.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item { SandSecondaryButton(label = "Open focus timer", onClick = openFocus) }
        }
        if (show(SettingsFilter.COMPANION)) {
            item { SettingsSectionHeader(Icons.Outlined.AutoAwesome, "COMPANION & APPEARANCE") }
            item {
                SoftCard {
                    Text("Your companion", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(32) },
                            modifier = Modifier.weight(1f),
                            label = { Text("Companion name") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp)
                        )
                        TextButton(onClick = { vm.savePreferences(pref.copy(name = name)) }, enabled = name.isNotBlank() && name != pref.name) { Text("Save") }
                    }
                    PreferenceSwitch("Reduced motion", "Still artwork with no breathing or blinking.", pref.reducedMotion) { vm.savePreferences(pref.copy(reducedMotion = it)) }
                    PreferenceSwitch("Dark mode", "A softer evening palette.", pref.darkMode) { vm.savePreferences(pref.copy(darkMode = it)) }
                }
            }
        }
        if (show(SettingsFilter.BACKUP)) {
            item { SettingsSectionHeader(Icons.Outlined.Shield, "BACKUP & PRIVACY") }
            item { BackupSettings(vm) }
            item {
                SoftCard {
                    Text("Private, offline, yours", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("No accounts, ads, analytics, or cloud chat. Your data stays on this device unless you save a backup file. Android automatic backup is disabled; save a backup before uninstalling.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("KIN $versionName · Offline ADHD companion", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionHeader(icon: ImageVector, title: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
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
