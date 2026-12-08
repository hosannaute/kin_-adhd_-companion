package app.kin.ui

import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.R
import app.kin.features.KinViewModel
import app.kin.services.*
import kotlinx.coroutines.flow.first

@Composable
fun ScrollAccessibilityDisclosureDialog(
    onDismiss: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenAppInfo: () -> Unit
) {
    SanctuaryDialog(
        title = stringResource(R.string.scroll_disclosure_title),
        subtitle = "100% offline · never reads screen text or passwords",
        tone = SanctuaryWindowTone.FOREST,
        onDismiss = onDismiss,
        actions = {
            ForestPrimaryButton(
                label = "Continue to Accessibility",
                onClick = onOpenAccessibility,
                height = 48.dp
            )
            SanctuaryOutlinedButton(
                label = "Not now",
                onClick = onDismiss,
                height = 44.dp
            )
        }
    ) {
        Text(
            stringResource(R.string.scroll_disclosure_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (Build.VERSION.SDK_INT >= 33) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = KinPalette.current.warningContainer,
                border = BorderStroke(1.dp, KinPalette.current.warning.copy(alpha = 0.4f))
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Android 13+ APK tip",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = KinPalette.current.warningOnContainer
                    )
                    Text(
                        stringResource(R.string.scroll_restricted_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = KinPalette.current.warningOnContainer
                    )
                    TextButton(
                        onClick = onOpenAppInfo,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text("Open KIN App Info", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepNumberBadge(number: Int) {
    val palette = KinPalette.current
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(palette.forestStart, palette.forestEnd))),
        contentAlignment = Alignment.Center
    ) {
        Text(
            number.toString(),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
fun PermissionSetupScreen(vm: KinViewModel, onBack: (() -> Unit)? = null, onDone: () -> Unit) {
    BackHandler(enabled = onBack != null) { onBack?.invoke() }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val activeBreak by vm.activeBreak.collectAsStateWithLifecycle()
    val activeFocus by vm.focus.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifications by remember { mutableStateOf(Notifications.allowed(context)) }
    var battery by remember { mutableStateOf(context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) }
    var scrollAccess by remember { mutableStateOf(ScrollDetectorService.isEnabled(context)) }
    var showScrollDisclosure by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val grant = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifications = Notifications.allowed(context) }
    fun open(intent: Intent) { try { context.startActivity(intent) } catch (_: RuntimeException) { notice = "Open your phone's Settings → Apps → KIN to change this permission." } }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlay = Settings.canDrawOverlays(context); notifications = Notifications.allowed(context)
                battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
                scrollAccess = ScrollDetectorService.isEnabled(context)
            }
        }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !notifications && !vm.app.preferences.notificationPromptAttempted.first()) {
            vm.app.preferences.markNotificationPromptAttempted()
            grant.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                }
            }
            Column(Modifier.weight(1f)) {
                Text("Set up your companion", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text(
                    "So KIN can bring you back when your scrolling break ends.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SoftCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepNumberBadge(1)
                Text("Show over other apps", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusPill(if (overlay) "Allowed" else "Off", active = overlay)
            }
            Text(
                if (overlay) "Allowed · the countdown and large reminder can appear over other apps."
                else "Needed for the floating countdown, focus congratulations window, and large return-to-task window.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SanctuaryOutlinedButton(
                label = if (overlay) "Manage companion window" else "Allow companion window",
                onClick = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())) },
                height = 46.dp
            )
        }
        SoftCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepNumberBadge(2)
                Text("Notifications", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusPill(if (notifications) "Allowed" else "Off", active = notifications)
            }
            Text(
                if (notifications) "Allowed · timer controls and backup reminders are available."
                else "Off · enable these for backup reminders and timer controls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SanctuaryOutlinedButton(
                label = "Notification permission",
                onClick = {
                    if (Build.VERSION.SDK_INT >= 33 && !notifications) {
                        vm.action { vm.app.preferences.markNotificationPromptAttempted() }
                        grant.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                },
                height = 46.dp
            )
            TextButton(onClick = { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) }) {
                Text("Open notification settings")
            }
        }
        SoftCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepNumberBadge(3)
                Text("Auto scroll detection", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusPill(if (scrollAccess) "Enabled" else "Optional", active = scrollAccess)
            }
            Text(
                if (scrollAccess) "Enabled · KIN will pop up a reminder window if you scroll past your chosen limit."
                else "Optional · enable KIN Auto Scroll Detection in Accessibility settings to pop up a window when you've been scrolling for more than 10 minutes. 100% offline, never reads screen text.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SanctuaryOutlinedButton(
                label = if (scrollAccess) "Manage scroll detection" else "Enable auto scroll detection",
                onClick = {
                    if (scrollAccess) open(ScrollDetectorService.settingsIntent())
                    else showScrollDisclosure = true
                },
                height = 46.dp
            )
        }
        SoftCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StepNumberBadge(4)
                Text("Keep timers running", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                StatusPill(if (battery) "Unrestricted" else "Check", active = battery)
            }
            TecnoBatteryHint()
            Text(
                if (battery) "Battery restrictions are relaxed for KIN."
                else "Some phones stop background timers. In KIN's battery settings, allow background activity or choose Unrestricted if available.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SanctuaryOutlinedButton(
                label = "Open KIN battery settings",
                onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) },
                height = 46.dp
            )
        }
        if (overlay) {
            SandSecondaryButton(
                label = "Test window over other apps",
                leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                enabled = activeBreak == null && activeFocus == null,
                onClick = {
                    if (OverlayPreviewService.start(context)) open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                    else notice = "Couldn't start the window test. Check the permission and try again."
                }
            )
            if (activeBreak != null || activeFocus != null) {
                Text("Finish the current timer before opening a sample window.", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "This opens your home screen, then shows a sample reminder. It does not start a break or change your tasks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            if (overlay) "Ready for floating break reminders." else "Window permission is off. You can continue, but reminders will only appear inside KIN or in notifications.",
            fontWeight = FontWeight.Medium
        )
        notice?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        ForestPrimaryButton(
            label = if (overlay) "Continue to KIN" else "Continue without floating window",
            onClick = onDone
        )
        Text(
            "You can revisit this setup in Settings anytime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (showScrollDisclosure) {
        ScrollAccessibilityDisclosureDialog(
            onDismiss = { showScrollDisclosure = false },
            onOpenAccessibility = {
                showScrollDisclosure = false
                open(ScrollDetectorService.settingsIntent())
            },
            onOpenAppInfo = {
                showScrollDisclosure = false
                open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            }
        )
    }
}

@Composable
fun rememberWindowPermission(): State<Boolean> {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val permission = remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) permission.value = Settings.canDrawOverlays(context) }
        lifecycle.addObserver(observer); onDispose { lifecycle.removeObserver(observer) }
    }
    return permission
}

/** HiOS labels vary by firmware; use supported app-details navigation above. */
@Composable
fun TecnoBatteryHint() {
    if (listOf(Build.MANUFACTURER, Build.BRAND).any { it.contains("tecno", ignoreCase = true) }) {
        Text(
            "On Tecno / HiOS, also check Phone Master or Battery Lab for KIN's background activity and auto-start options. Allow KIN where available. Menu names vary by firmware.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
