package app.kin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kin.data.UserPreferences
import app.kin.domain.Evolution
import app.kin.features.KinViewModel
import app.kin.features.PipFocusState

@Composable
fun FocusPipContent(vm: KinViewModel, pref: UserPreferences, timerState: State<PipFocusState>) {
    val timer = timerState.value
    val companion by vm.companion.collectAsStateWithLifecycle()
    val session = timer.session
    val finished = session?.ended == true
    val seconds = (timer.remainingMillis.coerceAtLeast(0) + 999) / 1000
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(Color(0xFF1F3E2D), Color(0xFF11241A))))
            .border(1.dp, Color(0xFF88A98E).copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(16f / 9).testTag("focus_pip")) {
            val timerSize = (maxHeight.value * 0.23f).coerceIn(20f, 44f).sp
            Row(
                Modifier.fillMaxSize().padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CompanionArt(
                        Evolution.at(companion?.xp ?: 0),
                        pref.reducedMotion,
                        Modifier.fillMaxSize(),
                        if (session?.completed == true) CreatureMood.CELEBRATING else CreatureMood.SLEEPING
                    )
                }
                Column(Modifier.weight(0.64f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        session?.taskTitle ?: "A little time for you",
                        color = Color(0xFFDCE7DC),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (finished) if (session?.completed == true) "Complete" else "Ended"
                        else "%02d:%02d".format(seconds / 60, seconds % 60),
                        color = Color(0xFFF8F7F2),
                        fontSize = timerSize,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                    Text(
                        timer.message ?: when {
                            session?.completed == true -> "+${app.kin.domain.Rewards.focusForMillis(session.durationMillis)} XP · Well done"
                            finished -> "Saved · No XP"
                            session?.running == false -> timer.pauseRemainingMillis?.let {
                                "Paused · ${app.kin.services.BreakNotifications.format(it)} left"
                            } ?: "Paused"
                            else -> "Focus with ${pref.name}"
                        },
                        color = if (session?.completed == true) Color(0xFFF2CD6B) else Color(0xFFAEC5B1),
                        fontSize = 11.sp,
                        fontWeight = if (session?.completed == true) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
