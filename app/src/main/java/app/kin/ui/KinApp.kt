package app.kin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import app.kin.features.KinViewModel
import app.kin.domain.TaskEntry
import app.kin.domain.TaskEntryAction
import app.kin.features.PipFocusState
import app.kin.domain.BreakEntry
import kotlinx.coroutines.flow.first

private data class Destination(val route: String, val title: String, val icon: ImageVector, val selectedIcon: ImageVector)

@Composable
fun KinApp(vm: KinViewModel, requestedRoute: String?, requestId: Int = 0, taskEntry: TaskEntry? = null,
           compact: State<Boolean>, timer: State<PipFocusState>, enterPip: () -> Unit, pipSettings: () -> Unit,
           breakEntry: BreakEntry? = null, completedFocusId: Long? = null, openFocusSetup: Boolean = false) {
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val permissionsReviewed by vm.permissionSetupReviewed.collectAsStateWithLifecycle()
    val pref = preferences
    KinTheme(pref?.darkMode ?: false) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (pref == null || permissionsReviewed == null) Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                CircularProgressIndicator()
            } else if (!pref.onboarded) {
                Onboarding(vm, pref)
            } else if (permissionsReviewed != true) {
                PermissionSetupScreen(vm) { vm.action {
                    vm.app.preferences.markPermissionSetupReviewed()
                } }
            } else {
                val nav = rememberNavController()
                var handledRequest by rememberSaveable { mutableIntStateOf(-1) }
                val snackbar = remember { SnackbarHostState() }
                val error by vm.error.collectAsStateWithLifecycle()
                LaunchedEffect(error) { error?.let { snackbar.showSnackbar(it); vm.clearError() } }
                val destinations = listOf(
                    Destination("home", androidx.compose.ui.res.stringResource(app.kin.R.string.nav_home), Icons.Outlined.Home, Icons.Filled.Home),
                    Destination("tasks", androidx.compose.ui.res.stringResource(app.kin.R.string.nav_tasks), Icons.Outlined.CheckCircle, Icons.Filled.CheckCircle),
                    Destination("focus", androidx.compose.ui.res.stringResource(app.kin.R.string.nav_focus), Icons.Outlined.Timer, Icons.Filled.Timer),
                    Destination("world", androidx.compose.ui.res.stringResource(app.kin.R.string.nav_companion), Icons.Outlined.AutoAwesome, Icons.Filled.AutoAwesome)
                )
                val entry by nav.currentBackStackEntryAsState()
                fun go(route: String) { nav.navigate(route) { launchSingleTop = true; popUpTo("home") { saveState = true }; restoreState = true } }
                Box(Modifier.fillMaxSize()) {
                    // Keep the NavHost installed while pinned so expanding returns to the same route.
                    Scaffold(modifier = if (compact.value) Modifier.size(0.dp).clearAndSetSemantics { } else Modifier.fillMaxSize(),
                        snackbarHost = { if (!compact.value) SnackbarHost(snackbar) }, bottomBar = {
                        if (!compact.value) Column {
                            HorizontalDivider(color = KinPalette.current.cardBorder.copy(alpha = 0.7f))
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceBright, tonalElevation = 0.dp) {
                                destinations.forEach { dest ->
                                    val selected = entry?.destination?.route == dest.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { go(dest.route) },
                                        icon = {
                                            if (dest.route == "world") {
                                                KinSparkleIcon(
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    size = 21.dp,
                                                    outlined = !selected
                                                )
                                            } else {
                                                Icon(if (selected) dest.selectedIcon else dest.icon, dest.title)
                                            }
                                        },
                                        label = { Text(dest.title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }) { padding ->
                        NavHost(nav, startDestination = "home",
                            modifier = Modifier.padding(padding),
                            enterTransition = { if (pref.reducedMotion) EnterTransition.None else fadeIn(tween(200)) + slideInHorizontally(tween(200)) { it / 24 } },
                            exitTransition = { if (pref.reducedMotion) ExitTransition.None else fadeOut(tween(100)) },
                            popEnterTransition = { if (pref.reducedMotion) EnterTransition.None else fadeIn(tween(200)) },
                            popExitTransition = { if (pref.reducedMotion) ExitTransition.None else fadeOut(tween(100)) }) {
                            composable("home") {
                                HomeScreen(vm, pref, { go("tasks") }, { go("focus") }, { go("more") }, { go("world") })
                            }
                            composable("tasks") { TasksScreen(vm, { go("focus") },
                                taskEntry?.takeIf { it.action == TaskEntryAction.OPTIONS }?.taskId, requestId) }
                            composable("world") { WorldScreen(vm, pref, openChat = { go("chat") }) }
                            composable("chat") { ChatScreen(vm, pref, onBack = { nav.popBackStack() }) }
                            composable("more") { SettingsScreen(vm, pref, { go("focus") }, onBack = { nav.popBackStack() }) }
                            composable("focus") { if (!compact.value) FocusScreen(vm, pref, timer.value, enterPip, pipSettings) }
                        }
                        LaunchedEffect(requestedRoute, requestId) {
                            requestedRoute?.takeIf { it in listOf("tasks", "focus", "world", "more") }?.let {
                                // Scaffold subcomposes its content during layout. Wait for NavHost
                                // to install its graph rather than racing the first layout pass.
                                nav.currentBackStackEntryFlow.first()
                                if (handledRequest != requestId) {
                                    handledRequest = requestId
                                    completedFocusId?.let { id -> vm.requestCompletedBreak(id) }
                                    if (taskEntry?.action == TaskEntryAction.START) vm.reminderStart(taskEntry.taskId)
                                    if (it == "focus" && openFocusSetup) vm.focusSetupRequested.value = true
                                    go(it)
                                }
                            }
                        }
                    }
                    if (compact.value) FocusPipContent(vm, pref, timer)
                    else BreakCycleHost(vm, pref, breakEntry, requestId, { go("focus") }, currentRoute = entry?.destination?.route)
                }
            }
        }
    }
}
