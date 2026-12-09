package app.kin.ui

import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.R
import app.kin.features.KinViewModel
import app.kin.services.*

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

private enum class PermissionStep(
    val shortTitle: String,
    @DrawableRes val artRes: Int
) {
    OVERLAY("Show over other apps", R.drawable.art_perm_overlay),
    NOTIFICATIONS("Enable Notifications", R.drawable.art_perm_notifications),
    SCROLL_DETECTION("Auto scroll detection", R.drawable.art_perm_scroll),
    BATTERY("Keep timers running", R.drawable.art_perm_battery)
}

@Composable
private fun StepBadgePill(
    label: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor
        )
    }
}

@Composable
private fun PermissionStatusBox(
    icon: ImageVector,
    iconTint: Color,
    text: String
) {
    val palette = KinPalette.current
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, null, tint = iconTint, modifier = Modifier.padding(top = 1.dp).size(19.dp))
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun PermissionSetupScreen(vm: KinViewModel, onBack: (() -> Unit)? = null, onDone: () -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(enabled = step > 0 || onBack != null) {
        if (step > 0) step -= 1 else onBack?.invoke()
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val palette = KinPalette.current
    val pref by vm.preferences.collectAsStateWithLifecycle()
    val companionName = pref?.name ?: "Lumi"
    val activeBreak by vm.activeBreak.collectAsStateWithLifecycle()
    val activeFocus by vm.focus.collectAsStateWithLifecycle()
    var overlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifications by remember { mutableStateOf(Notifications.allowed(context)) }
    var battery by remember { mutableStateOf(context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)) }
    var scrollAccess by remember { mutableStateOf(ScrollDetectorService.isEnabled(context)) }
    var showScrollDisclosure by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    val grant = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifications = Notifications.allowed(context)
    }
    fun open(intent: Intent) {
        try {
            notice = null
            context.startActivity(intent)
        } catch (_: RuntimeException) {
            notice = "Open your phone's Settings → Apps → KIN to change this permission."
        }
    }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlay = Settings.canDrawOverlays(context)
                notifications = Notifications.allowed(context)
                battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
                scrollAccess = ScrollDetectorService.isEnabled(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    val currentStep = PermissionStep.entries[step.coerceIn(0, PermissionStep.entries.lastIndex)]
    val progress = (currentStep.ordinal + 1) * 0.25f
    val percent = (currentStep.ordinal + 1) * 25

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (step > 0 || onBack != null) {
                IconButton(
                    onClick = {
                        notice = null
                        if (step > 0) step -= 1 else onBack?.invoke()
                    }
                ) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.back))
                }
            }
            Text(
                "Step ${currentStep.ordinal + 1} of 4 · ${currentStep.shortTitle}",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = palette.forestStart,
            trackColor = palette.cardBorder
        )
        Spacer(Modifier.height(16.dp))

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
                color = palette.sandContainer.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Image(
                    painter = painterResource(currentStep.artRes),
                    contentDescription = currentStep.shortTitle,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(184.dp)
                )
            }

            when (currentStep) {
                PermissionStep.OVERLAY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Show over other apps",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StepBadgePill(
                            label = "Required for reminders",
                            containerColor = palette.sandContainer,
                            contentColor = palette.sandIcon
                        )
                    }
                    Text(
                        "Allows the floating countdown and large break reminders to appear over other apps so $companionName can keep you on track.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionStatusBox(
                        icon = if (overlay) Icons.Outlined.CheckCircle else Icons.Outlined.Layers,
                        iconTint = if (overlay) palette.forestStart else MaterialTheme.colorScheme.onSurfaceVariant,
                        text = if (overlay) "Allowed · the countdown and large reminder can appear over other apps."
                        else "Off · needed for the floating companion, timer bubble, and break reminders."
                    )
                    ForestPrimaryButton(
                        label = if (overlay) "Manage companion window" else "Allow companion window",
                        onClick = { open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())) },
                        height = 50.dp
                    )
                    if (overlay) {
                        SandSecondaryButton(
                            label = "Test window over other apps",
                            leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                            enabled = activeBreak == null && activeFocus == null,
                            onClick = {
                                if (OverlayPreviewService.start(context)) open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                                else notice = "Couldn't start the window test. Check the permission and try again."
                            },
                            height = 48.dp
                        )
                        if (activeBreak != null || activeFocus != null) {
                            Text(
                                "Finish the current timer before opening a sample window.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    SanctuaryOutlinedButton(
                        label = "Next",
                        onClick = { notice = null; step = 1 },
                        height = 48.dp
                    )
                    TextButton(
                        onClick = onDone,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Skip setup for now", fontWeight = FontWeight.Medium)
                    }
                }

                PermissionStep.NOTIFICATIONS -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Stay updated with notifications",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StepBadgePill(
                            label = "Recommended",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        "Get gentle break reminders, timer controls, and backup check-ins so your timers always reach you.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionStatusBox(
                        icon = if (notifications) Icons.Outlined.CheckCircle else Icons.Outlined.Notifications,
                        iconTint = if (notifications) palette.forestStart else MaterialTheme.colorScheme.onSurfaceVariant,
                        text = if (notifications) "Allowed · timer controls and backup reminders are available."
                        else "Notification permission · enable for timer controls and backup reminders."
                    )
                    ForestPrimaryButton(
                        label = "Allow notifications",
                        onClick = {
                            notice = null
                            if (Build.VERSION.SDK_INT >= 33 && !notifications) {
                                vm.action { vm.app.preferences.markNotificationPromptAttempted() }
                                grant.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                            }
                        },
                        height = 50.dp
                    )
                    SanctuaryOutlinedButton(
                        label = "Open notification settings",
                        onClick = { open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)) },
                        height = 48.dp
                    )
                    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    SanctuaryOutlinedButton(
                        label = "Next step",
                        onClick = { notice = null; step = 2 },
                        height = 48.dp
                    )
                }

                PermissionStep.SCROLL_DETECTION -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Auto scroll detection",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StepBadgePill(
                            label = "Optional · 100% offline & private",
                            containerColor = palette.stonePill,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        "Enable KIN in Accessibility settings to gently catch doomscrolling during Focus mode. It pauses during scrolling breaks and turns off automatically when your focus task finishes.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionStatusBox(
                        icon = if (scrollAccess) Icons.Outlined.CheckCircle else Icons.Outlined.Shield,
                        iconTint = if (scrollAccess) palette.forestStart else MaterialTheme.colorScheme.onSurfaceVariant,
                        text = if (scrollAccess) "Enabled · Focus scroll guard is ready on your device."
                        else "100% offline · never reads screen text, messages, or passwords — fully private on your device."
                    )
                    ForestPrimaryButton(
                        label = if (scrollAccess) "Manage scroll detection" else "Enable auto scroll detection",
                        onClick = {
                            notice = null
                            if (scrollAccess) open(ScrollDetectorService.settingsIntent())
                            else showScrollDisclosure = true
                        },
                        height = 50.dp
                    )
                    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (scrollAccess) {
                        SanctuaryOutlinedButton(
                            label = "Next step",
                            onClick = { notice = null; step = 3 },
                            height = 48.dp
                        )
                    } else {
                        TextButton(
                            onClick = { notice = null; step = 3 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Skip for now", fontWeight = FontWeight.Medium)
                        }
                    }
                }

                PermissionStep.BATTERY -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Keep timers running",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        StepBadgePill(
                            label = "Battery Optimization",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        "Some phones stop background timers or hide floating companions. Setting KIN's battery activity to Unrestricted ensures your companion stays with you.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.85f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (battery) Icons.Outlined.CheckCircle else Icons.Outlined.Info,
                                    null,
                                    tint = if (battery) palette.forestStart else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 1.dp).size(19.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        if (battery) "Battery restrictions are relaxed for KIN."
                                        else "On Tecno, HiOS, Xiaomi, Samsung, and other devices, allow background activity or check Phone Master / Battery Lab.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    TecnoBatteryHint()
                                }
                            }
                            ForestPrimaryButton(
                                label = "Open battery settings",
                                onClick = { open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())) },
                                height = 46.dp
                            )
                        }
                    }
                    notice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    ForestPrimaryButton(
                        label = "Continue to KIN",
                        onClick = onDone,
                        height = 50.dp
                    )
                    Text(
                        "You're all set! You can adjust these in Settings anytime.",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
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
