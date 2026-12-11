package app.kin.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import app.kin.data.CompanionModeOptions
import app.kin.features.KinViewModel
import app.kin.services.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FloatingSettings(vm: KinViewModel) {
    val context = LocalContext.current
    val palette = KinPalette.current
    val options by vm.app.companionMode.flow.collectAsStateWithLifecycle(CompanionModeOptions())
    val status by FloatingCompanionService.status.collectAsStateWithLifecycle()
    val scrollStatus by ScrollDetectorService.status.collectAsStateWithLifecycle()
    val activeBreak by vm.activeBreak.collectAsStateWithLifecycle()
    val activeFocus by vm.focus.collectAsStateWithLifecycle()
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var usageAllowed by remember { mutableStateOf(UsageAccess.granted(context)) }
    var accessibilityAllowed by remember { mutableStateOf(ScrollDetectorService.isEnabled(context)) }
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var threshold by rememberSaveable { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var showScrollDisclosure by remember { mutableStateOf(false) }
    var showAppPickerFor by remember { mutableStateOf<String?>(null) } // "monitored" or "excluded"
    var usageFallbackOpen by rememberSaveable { mutableStateOf(false) }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayAllowed = Settings.canDrawOverlays(context)
                usageAllowed = UsageAccess.granted(context)
                accessibilityAllowed = ScrollDetectorService.isEnabled(context)
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { UsageAccess.apps(context) } }
    fun settings(intent: Intent) {
        try {
            notice = null
            context.startActivity(intent)
        } catch (_: RuntimeException) {
            notice = "Android couldn't open this permission screen. Use your device's app settings for KIN."
        }
    }

    val appLabelMap = remember(apps) { apps.associate { it.packageName to it.label } }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SoftCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Auto scroll detection", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    StatusPill(
                        label = if (accessibilityAllowed && options.scrollDetectionEnabled) "Focus only" else "Off",
                        active = accessibilityAllowed && options.scrollDetectionEnabled
                    )
                }
                SanctuarySwitch(
                    checked = accessibilityAllowed && options.scrollDetectionEnabled,
                    onCheckedChange = { enabled ->
                        if (enabled && !accessibilityAllowed) showScrollDisclosure = true
                        else vm.action { vm.app.companionMode.scrollDetection(enabled) }
                    }
                )
            }
            Text(
                "Guards your Focus mode sessions offline (~12s check-in), including quick 10-minute errand pauses. Pauses only during timed scrolling breaks, resumes when focus continues, and turns off when your focus task finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (accessibilityAllowed) scrollStatus.message
                else "Enable \"KIN Auto Scroll Detection\" in Android Accessibility settings to turn on the focus scroll guard.",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (!accessibilityAllowed) {
                ForestPrimaryButton(
                    label = "Enable Auto Scroll Detection",
                    leadingIcon = Icons.Outlined.TouchApp,
                    onClick = { showScrollDisclosure = true },
                    height = 48.dp
                )
            } else {
                SandSecondaryButton(
                    label = "Test focus scroll alert",
                    onClick = {
                        if (!ScrollDetectorService.previewFocusGuard()) {
                            notice = "Auto scroll detection is connecting. Toggle it on in Accessibility settings if needed."
                        }
                    },
                    height = 44.dp
                )
            }
            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Detect across all apps", fontWeight = FontWeight.SemiBold)
                    Text(
                        if (options.scrollAllApps) "Monitoring all apps during Focus mode except excluded work/reading apps."
                        else "Monitoring only the specific apps you choose below during Focus mode.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SanctuarySwitch(options.scrollAllApps, { all -> vm.action { vm.app.companionMode.scrollAllApps(all) } })
            }
            if (options.scrollAllApps) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showAppPickerFor = "excluded" }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Exclude reading or work apps", fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusPill("${options.scrollExcludedApps.size} apps excluded", active = options.scrollExcludedApps.isNotEmpty())
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (options.scrollExcludedApps.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        options.scrollExcludedApps.sorted().forEach { pkg ->
                            InputChip(
                                selected = false,
                                onClick = { vm.action { vm.app.companionMode.excludeScrollApp(pkg, false) } },
                                shape = RoundedCornerShape(999.dp),
                                colors = InputChipDefaults.inputChipColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.78f)),
                                label = { Text(appLabelMap[pkg] ?: pkg.substringAfterLast('.')) },
                                trailingIcon = { Icon(Icons.Outlined.Close, "Re-enable alerts", Modifier.size(16.dp)) }
                            )
                        }
                    }
                }
            } else {
                SanctuaryOutlinedButton(
                    label = if (options.selectedApps.isEmpty()) "Choose apps to monitor" else "Monitored apps (${options.selectedApps.size} selected)",
                    leadingIcon = Icons.Outlined.Apps,
                    onClick = { showAppPickerFor = "monitored" },
                    height = 46.dp
                )
            }
        }

        SoftCard {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Floating companion", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    StatusPill(if (status.running) "Running" else "Off", active = status.running)
                }
                SanctuarySwitch(
                    checked = status.running,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            if (!overlayAllowed) {
                                settings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))
                            } else {
                                FloatingCompanionService.start(context)
                            }
                        } else {
                            FloatingCompanionService.stop(context)
                        }
                    }
                )
            }
            Text(
                "Keep your companion nearby in other apps. Drag to move, or tap for a gentle check-in. Stays active until you deactivate or quiet hours begin.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(status.message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            if (!overlayAllowed) {
                Text("Optional: allow display over other apps. Core features stay available even if off.", style = MaterialTheme.typography.bodySmall)
                SanctuaryOutlinedButton(
                    label = "Allow display over other apps",
                    onClick = { settings(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri())) },
                    height = 46.dp
                )
            } else {
                SandSecondaryButton(
                    label = "Test floating window",
                    leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                    enabled = activeBreak == null && activeFocus == null,
                    onClick = {
                        if (OverlayPreviewService.start(context)) {
                            settings(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))
                        } else {
                            notice = "Couldn't start the window test. Check the permission and try again."
                        }
                    },
                    height = 46.dp
                )
                if (activeBreak != null || activeFocus != null) {
                    Text(
                        "Finish the current timer before opening a sample window.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        SoftCard {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { usageFallbackOpen = !usageFallbackOpen }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(Modifier.weight(1f)) {
                    Text("App-time fallback (Usage Access)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (options.monitorUsage && usageAllowed) "On · ${options.thresholdMinutes} min · ${options.selectedApps.size} apps"
                        else "Optional fallback if you prefer not to use Accessibility scroll detection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(if (usageFallbackOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
            }
            if (usageFallbackOpen) {
                Text("Measures foreground time in apps you choose without Accessibility. All processing stays on this device; no history is saved or uploaded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!usageAllowed) {
                    SanctuaryOutlinedButton(
                        label = "Choose usage access for KIN",
                        onClick = { settings(UsageAccess.settingsIntent()) },
                        height = 46.dp
                    )
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("App-time reminders${if (!usageAllowed) " · permission off" else ""}", fontWeight = FontWeight.Medium)
                    }
                    SanctuarySwitch(options.monitorUsage, { enabled -> vm.action { vm.app.companionMode.monitoring(enabled) } }, enabled = usageAllowed || options.monitorUsage)
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        threshold,
                        { threshold = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.weight(1f),
                        label = { Text("Minutes before check-in (1–180)") },
                        placeholder = { Text(options.thresholdMinutes.toString()) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )
                    TextButton(
                        onClick = { vm.action { vm.app.companionMode.threshold(threshold.toInt()) }; threshold = "" },
                        enabled = threshold.toIntOrNull()?.let { it in 1..180 } == true
                    ) { Text("Save") }
                }
                SanctuaryOutlinedButton(
                    label = "Choose selected apps (${options.selectedApps.size})",
                    leadingIcon = Icons.Outlined.Apps,
                    onClick = { showAppPickerFor = "monitored" },
                    height = 46.dp
                )
            }
            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.6f))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { settings(ScrollDetectorService.settingsIntent()) }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Android Accessibility permission", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(if (accessibilityAllowed) "Allowed" else "Off", active = accessibilityAllowed)
                    Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            notice?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        }
    }

    if (showScrollDisclosure) {
        ScrollAccessibilityDisclosureDialog(
            onDismiss = { showScrollDisclosure = false },
            onOpenAccessibility = {
                showScrollDisclosure = false
                settings(ScrollDetectorService.settingsIntent())
            },
            onOpenAppInfo = {
                showScrollDisclosure = false
                settings(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri()))
            }
        )
    }

    showAppPickerFor?.let { mode ->
        val isExcluded = mode == "excluded"
        AppSelectionDialog(
            title = if (isExcluded) "Exclude apps from scroll alerts" else "Choose apps to monitor",
            subtitle = if (isExcluded) "Selected apps won't trigger Focus scroll check-ins."
            else "KIN will monitor continuous scrolling during Focus mode (and app-time fallback) in these apps.",
            apps = apps,
            selectedPackages = if (isExcluded) options.scrollExcludedApps else options.selectedApps,
            onToggle = { pkg, checked ->
                vm.action {
                    if (isExcluded) vm.app.companionMode.excludeScrollApp(pkg, checked)
                    else vm.app.companionMode.select(pkg, checked)
                }
            },
            onDismiss = { showAppPickerFor = null }
        )
    }
}

@Composable
private fun AppSelectionDialog(
    title: String,
    subtitle: String,
    apps: List<LaunchableApp>,
    selectedPackages: Set<String>,
    onToggle: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    val filtered = remember(apps, search, selectedPackages) {
        apps.filter { it.label.contains(search, true) || it.packageName.contains(search, true) }
            .sortedWith(compareByDescending<LaunchableApp> { it.packageName in selectedPackages }.thenBy { it.label.lowercase() })
    }
    SanctuaryDialog(
        title = title,
        subtitle = subtitle,
        onDismiss = onDismiss,
        actions = {
            ForestPrimaryButton(label = "Done", onClick = onDismiss, height = 46.dp)
        }
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search installed apps") },
            leadingIcon = { Icon(Icons.Outlined.Search, null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Text("${selectedPackages.size} selected", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        if (filtered.isEmpty()) {
            Text("No matching apps found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                items(filtered, key = { it.packageName }) { app ->
                    val checked = app.packageName in selectedPackages
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(app.packageName, !checked) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggle(app.packageName, it) },
                            colors = CheckboxDefaults.colors(checkedColor = KinPalette.current.forestStart)
                        )
                        Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}
