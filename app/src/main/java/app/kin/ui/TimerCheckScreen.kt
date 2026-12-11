package app.kin.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.features.KinViewModel
import app.kin.services.BreakTimerService

@Composable
private fun CheckStepHeader(step: Int, title: String) {
    val palette = KinPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(palette.forestStart, palette.forestEnd))),
            contentAlignment = Alignment.Center
        ) {
            Text(step.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun TimerCheckScreen(vm: KinViewModel, onBack: () -> Unit, openFocus: () -> Unit) {
    var permissions by rememberSaveable { mutableStateOf(false) }
    if (permissions) { PermissionSetupScreen(vm, onBack = { permissions = false }) { permissions = false }; return }
    BackHandler { onBack() }
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val rest by vm.activeBreak.collectAsStateWithLifecycle()
    val focus by vm.focus.collectAsStateWithLifecycle()
    val status by BreakTimerService.status.collectAsStateWithLifecycle()
    var setup by remember { mutableStateOf(false) }
    var switched by rememberSaveable { mutableStateOf(false) }
    var unlocked by rememberSaveable { mutableStateOf(false) }
    var alerted by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Back to Settings")
        }
        PageTitle("Check your timer", "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
        SoftCard {
            CheckStepHeader(1, "Check permissions")
            TecnoBatteryHint()
            Text(
                "Allow the companion window and notifications. Review KIN's battery settings for background restrictions.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SanctuaryOutlinedButton(label = "Review timer permissions", onClick = { permissions = true }, height = 46.dp)
        }
        SoftCard {
            CheckStepHeader(2, "Try a one-minute break")
            Text(
                "Choose a pending task, then open another app. Move and tap the timer. Lock and unlock the phone, and wait for the large reminder and alert. This check does not complete your task or award XP.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ForestPrimaryButton(
                label = "Set up one-minute check",
                enabled = rest == null && focus == null && tasks.any { !it.completed && !it.skipped },
                onClick = { setup = true }
            )
            if (tasks.none { !it.completed && !it.skipped }) Text("Add a pending task in Tasks first.", style = MaterialTheme.typography.bodySmall)
            if (rest != null || focus != null) Text("Finish the current timer before starting another check.", style = MaterialTheme.typography.bodySmall)
            Text(status.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SoftCard {
            CheckStepHeader(3, "Record what you saw")
            listOf(
                Triple(switched, { v: Boolean -> switched = v }, "Timer stayed visible across apps"),
                Triple(unlocked, { v: Boolean -> unlocked = v }, "Timer returned after unlocking"),
                Triple(alerted, { v: Boolean -> alerted = v }, "Ending reminder and chosen alert worked")
            ).forEach { (checked, change, label) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = change,
                        colors = CheckboxDefaults.colors(checkedColor = KinPalette.current.forestStart)
                    )
                    Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text(
                "These are your observations for this check. Also try a longer break and your usual battery-saver setting. Android can hide overlays on secure screens and suspend a force-stopped app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    if (setup) BreakSetupDialog(vm, onDismiss = { setup = false }, onStarted = { setup = false; openFocus() }, initialMinutes = 1)
}
