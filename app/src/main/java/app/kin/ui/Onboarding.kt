package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.kin.R
import app.kin.data.UserPreferences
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
        Spacer(Modifier.height(6.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f))
        ) {
            Box(Modifier.fillMaxWidth().heightIn(min = 320.dp)) {
                Image(
                    painter = painterResource(R.drawable.art_sanctuary_egg),
                    contentDescription = "KIN sanctuary clearing",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x66102218),
                                    Color(0x5512261B),
                                    Color(0xE80E1E15)
                                )
                            )
                        )
                )
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = palette.xpDarkPill.copy(alpha = 0.9f),
                        border = BorderStroke(1.dp, palette.xpGold.copy(alpha = 0.35f))
                    ) {
                        Text(
                            "100% offline · private",
                            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFF6F2E4),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(108.dp))
                    Text(
                        "Welcome to your little clearing",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(0xFFF8F7F2)
                    )
                    Text(
                        "Take mindful scrolling breaks, focus at your own pace, and let your companion gently check in when scrolling runs long.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = Color(0xFFE1E6DE)
                    )
                }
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
        ForestPrimaryButton(
            label = "Get started",
            onClick = { vm.savePreferences(pref.copy(onboarded = true, name = name.ifBlank { "Lumi" })) },
            trailingChevron = true,
            height = 54.dp
        )
        Text(
            "No accounts, ads, or cloud tracking. Everything stays on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
