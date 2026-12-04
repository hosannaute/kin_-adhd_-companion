package app.kin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.features.KinViewModel
import java.time.LocalDate

@Composable
fun BackupSettings(vm: KinViewModel) {
    val busy by vm.backupBusy.collectAsStateWithLifecycle()
    val draft by vm.backupDraft.collectAsStateWithLifecycle()
    val notice by vm.backupNotice.collectAsStateWithLifecycle()
    val focus by vm.focus.collectAsStateWithLifecycle()
    val rest by vm.activeBreak.collectAsStateWithLifecycle()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::exportBackup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let(vm::readBackup) }
    SoftCard {
        Text("Backup and restore", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Save tasks, goals, small steps, companion progress, history, chat and preferences in a file you choose.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "This file contains your private data and is not encrypted. Keep it somewhere you trust.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ForestPrimaryButton(
            label = "Save backup",
            enabled = !busy,
            onClick = { export.launch("KIN-backup-${LocalDate.now()}.json") }
        )
        SandSecondaryButton(
            label = "Restore backup",
            enabled = !busy && focus == null && rest == null,
            onClick = { restore.launch(arrayOf("application/json", "application/octet-stream")) }
        )
        if (focus != null || rest != null) {
            Text(
                "End the current break or focus session before restoring. You can save a backup anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        notice?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium) }
    }
    if (busy) {
        SanctuaryDialog(
            title = "Working on your backup",
            tone = SanctuaryWindowTone.FOREST,
            onDismiss = {}
        ) {
            LinearProgressIndicator(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)))
            Text(
                "Please keep KIN open until this finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        draft?.let { snapshot ->
            SanctuaryDialog(
                title = "Restore this backup?",
                subtitle = "Review what will be replaced",
                tone = SanctuaryWindowTone.AMBER,
                onDismiss = vm::discardBackup,
                actions = {
                    ForestPrimaryButton(
                        label = "Replace data and restore",
                        onClick = vm::restoreBackup,
                        height = 46.dp
                    )
                    SanctuaryOutlinedButton(
                        label = "Cancel",
                        onClick = vm::discardBackup,
                        height = 44.dp
                    )
                }
            ) {
                Text(snapshot.summary, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "This replaces the tasks, progress, history and settings currently in KIN. Save a backup of your current data first if you need it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Saved timers return as stopped history. App-time check-ins stay off, and this phone keeps control of permissions and notification channels.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
