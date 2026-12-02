package app.kompas.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.kompas.ui.components.KompasMenu
import app.kompas.ui.components.KompasMenuItem
import app.kompas.ui.components.KompasNavBar
import app.kompas.ui.components.KompasTopBar

@Composable
fun AppNavHost(
    dateLine: String,
    checkInLine: String,
    today: @Composable () -> Unit,
    history: @Composable () -> Unit,
    trends: @Composable () -> Unit,
    meds: @Composable () -> Unit,
    reminders: @Composable () -> Unit,
    status: @Composable () -> Unit,
    backup: @Composable () -> Unit,
    settings: @Composable () -> Unit,
    help: @Composable () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = AppDestination.fromRoute(backStack?.destination?.route)
    var menuOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = menuOpen) { menuOpen = false }

    fun open(target: AppDestination) {
        menuOpen = false
        if (target.tab) {
            navController.navigate(target.route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(target.route) { launchSingleTop = true }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            KompasTopBar(
                title = stringResource(destination.label),
                subtitle = if (destination == AppDestination.Today) dateLine else null,
                detail = if (destination == AppDestination.Today) checkInLine else null,
                onBack = if (destination.tab) null else ({ navController.popBackStack() }),
                actions = {
                    if (destination.tab) {
                        KompasMenu(
                            expanded = menuOpen,
                            onOpen = { menuOpen = true },
                            onDismiss = { menuOpen = false },
                            items = menuItems(::open),
                        )
                    }
                },
            )
        },
        bottomBar = {
            if (destination.tab) {
                KompasNavBar(selected = destination, onSelect = ::open)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AppDestination.Today.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(AppDestination.Today.route) { today() }
            composable(AppDestination.History.route) { history() }
            composable(AppDestination.Trends.route) { trends() }
            composable(AppDestination.Meds.route) { meds() }
            composable(AppDestination.Reminders.route) { reminders() }
            composable(AppDestination.Status.route) { status() }
            composable(AppDestination.Backup.route) { backup() }
            composable(AppDestination.Settings.route) { settings() }
            composable(AppDestination.Help.route) { help() }
        }
    }
}

private fun menuItems(open: (AppDestination) -> Unit): List<KompasMenuItem> = listOf(
    AppDestination.Reminders,
    AppDestination.Status,
    AppDestination.Backup,
    AppDestination.Settings,
    AppDestination.Help,
).map { destination ->
    KompasMenuItem(
        label = destination.label,
        tag = ShellTags.menu(destination),
        onClick = { open(destination) },
    )
}
