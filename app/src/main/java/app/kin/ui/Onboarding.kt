package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kin.data.UserPreferences
import app.kin.domain.Evolution
import app.kin.features.KinViewModel

/** First-run welcome screen where users meet and optionally name their offline companion. */
@Composable
fun Onboarding(vm: KinViewModel, pref: UserPreferences) {
    var name by rememberSaveable { mutableStateOf(pref.name) }
    val palette = KinPalette.current
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(32.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f))
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(palette.heroStart, palette.heroEnd)))
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusPill("100% offline · private", active = true)
                CompanionArt(Evolution.EGG, pref.reducedMotion, Modifier.size(168.dp), CreatureMood.WAVING)
                Text(
                    "Welcome to your little clearing",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    "Take mindful scrolling breaks, focus at your own pace, and let your companion gently check in when scrolling runs long.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }
        SoftCard {
            Text("Name your companion (optional)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "You can keep \"Lumi\" or pick any name that feels cozy. You can change it anytime in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                label = { Text("Companion name") },
                placeholder = { Text("Lumi") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )
        }
        Button(
            onClick = { vm.savePreferences(pref.copy(onboarded = true, name = name.ifBlank { "Lumi" })) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)
        ) {
            Text("Get started")
            Spacer(Modifier.width(8.dp))
            Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(18.dp))
        }
        Text(
            "No accounts, ads, or cloud tracking. Everything stays on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
