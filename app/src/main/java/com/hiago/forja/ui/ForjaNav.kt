package com.hiago.forja.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sports
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.hiago.forja.MainViewModel
import com.hiago.forja.ui.calendar.CalendarScreen
import com.hiago.forja.ui.components.BarraFundo
import com.hiago.forja.ui.components.ForjaSnackbarHost
import com.hiago.forja.ui.exercises.ExerciseDetailScreen
import com.hiago.forja.ui.exercises.ExercisesScreen
import com.hiago.forja.ui.history.HistoryScreen
import com.hiago.forja.ui.history.ImportExportScreen
import com.hiago.forja.ui.routines.RoutineEditorScreen
import com.hiago.forja.ui.stats.StatsScreen
import com.hiago.forja.ui.theme.Laranja
import com.hiago.forja.ui.theme.LaranjaApagado
import com.hiago.forja.ui.theme.Linha
import com.hiago.forja.ui.workout.WorkoutEditorScreen
import com.hiago.forja.ui.workout.WorkoutHomeScreen
import com.hiago.forja.ui.workout.WorkoutSummaryScreen
import kotlinx.coroutines.flow.collectLatest

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Treino", Icons.Default.FitnessCenter),
    Tab("history", "Histórico", Icons.Default.History),
    Tab("exercises", "Exercícios", Icons.AutoMirrored.Filled.List),
    Tab("trainer", "Trainer", Icons.Default.Sports),
    Tab("stats", "Estatísticas", Icons.Default.BarChart),
)

object Routes {
    fun workout(id: Long) = "workout/$id"
    fun routine(id: Long) = "routine/$id"
    fun exercise(id: Long) = "exercise/$id"
    const val IMPORT = "import"
}

@Composable
fun ForjaNav() {
    val vm: MainViewModel = viewModel()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = tabs.any { it.route == current }

    // atalho do widget da tela inicial
    val widget by com.hiago.forja.MainActivity.pendingWidget.collectAsState()
    LaunchedEffect(widget) {
        val w = widget ?: return@LaunchedEffect
        com.hiago.forja.MainActivity.pendingWidget.value = null
        vm.handleWidget(w.action, w.id) { id ->
            nav.navigate(Routes.workout(id)) { popUpTo("home"); launchSingleTop = true }
        }
    }

    // "Desfazer" depois de apagar algo, e avisos curtos, em qualquer tela
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.undoEvents.collectLatest { ev ->
            val r = snackbar.showSnackbar(ev.message, actionLabel = "Desfazer", withDismissAction = true, duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) vm.undo(ev)
        }
    }
    LaunchedEffect(Unit) {
        vm.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { ForjaSnackbarHost(snackbar) },
        bottomBar = { if (showBar) TabBar(current) { nav.goTab(it) } },
    ) { inner ->
        Box(Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner)) {
            NavHost(nav, startDestination = "home") {
                composable("home") {
                    WorkoutHomeScreen(
                        vm, openWorkout = { nav.navigate(Routes.workout(it)) }, openRoutine = { nav.navigate(Routes.routine(it)) },
                        openCalendar = { nav.navigate("calendar") },
                    )
                }
                composable("history") {
                    HistoryScreen(
                        vm, openWorkout = { nav.navigate(Routes.workout(it)) }, openImport = { nav.navigate(Routes.IMPORT) },
                        openCalendar = { nav.navigate("calendar") },
                    )
                }
                composable("calendar") {
                    CalendarScreen(vm, onBack = { nav.popBackStack() }, openWorkout = { nav.navigate(Routes.workout(it)) })
                }
                composable("exercises") {
                    ExercisesScreen(vm, openExercise = { nav.navigate(Routes.exercise(it)) })
                }
                composable("stats") {
                    StatsScreen(
                        vm, openExercise = { nav.navigate(Routes.exercise(it)) }, openBody = { nav.navigate("body") },
                        openRecords = { nav.navigate("records") },
                    )
                }
                composable("records") {
                    com.hiago.forja.ui.stats.RecordsScreen(
                        vm, onBack = { nav.popBackStack() },
                        openExercise = { nav.navigate(Routes.exercise(it)) },
                        openWorkout = { nav.navigate(Routes.workout(it)) },
                    )
                }
                composable("trainer") {
                    com.hiago.forja.ui.trainer.TrainerScreen(
                        vm, openGenerator = { nav.navigate("generator") },
                        openWorkout = { nav.navigate(Routes.workout(it)) },
                        openExercise = { nav.navigate(Routes.exercise(it)) },
                        openRoutine = { nav.navigate(Routes.routine(it)) },
                        openSettings = { nav.navigate("trainer/settings") },
                        openScience = { nav.navigate("trainer/science") },
                    )
                }
                composable("trainer/settings") {
                    com.hiago.forja.ui.trainer.ProgramSettingsScreen(
                        vm, onBack = { nav.popBackStack() },
                        openScience = { nav.navigate("trainer/science") },
                        openNew = { nav.navigate("generator") },
                    )
                }
                composable("trainer/science") {
                    com.hiago.forja.ui.trainer.ScienceScreen(onBack = { nav.popBackStack() })
                }
                composable("generator") {
                    com.hiago.forja.ui.generator.GeneratorScreen(vm, onBack = { nav.popBackStack() }, onSaved = { nav.popBackStack() })
                }
                composable("body") {
                    com.hiago.forja.ui.body.BodyScreen(vm, onBack = { nav.popBackStack() })
                }
                composable("workout/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    WorkoutEditorScreen(
                        vm, it.arguments!!.getLong("id"),
                        onBack = { nav.popBackStack() },
                        openWorkout = { id -> nav.navigate(Routes.workout(id)) { popUpTo("home") } },
                        openRoutine = { id -> nav.navigate(Routes.routine(id)) },
                        openSummary = { id ->
                            nav.navigate("summary/$id") { popUpTo("workout/{id}") { inclusive = true } }
                        },
                    )
                }
                composable("summary/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    WorkoutSummaryScreen(
                        vm, it.arguments!!.getLong("id"),
                        onClose = { nav.popBackStack() },
                        openExercise = { id -> nav.navigate(Routes.exercise(id)) },
                    )
                }
                composable("routine/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    RoutineEditorScreen(vm, it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
                }
                composable("exercise/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    ExerciseDetailScreen(vm, it.arguments!!.getLong("id"), onBack = { nav.popBackStack() }, openWorkout = { id -> nav.navigate(Routes.workout(id)) })
                }
                composable(Routes.IMPORT) {
                    ImportExportScreen(vm, onBack = { nav.popBackStack() })
                }
            }
        }
    }
}

/** Barra das cinco abas. A aba aberta fica em laranja escuro, para não competir com o botão principal. */
@Composable
private fun TabBar(current: String?, onSelect: (String) -> Unit) {
    Column(Modifier.background(BarraFundo)) {
        HorizontalDivider(color = Linha)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 2.dp, vertical = 8.dp).selectableGroup()) {
            tabs.forEach { tab ->
                val on = current == tab.route
                val color = if (on) Laranja else MaterialTheme.colorScheme.onSurfaceVariant
                Column(
                    Modifier.weight(1f).selectable(on, role = Role.Tab) { onSelect(tab.route) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier.size(width = 52.dp, height = 30.dp).background(if (on) LaranjaApagado else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Icon(tab.icon, null, Modifier.size(22.dp), tint = color) }
                    Text(
                        tab.label, Modifier.padding(top = 2.dp), color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible,
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp),
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

private fun NavHostController.goTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
