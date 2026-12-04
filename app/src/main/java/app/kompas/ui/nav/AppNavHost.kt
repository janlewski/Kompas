package app.kompas.ui.nav

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.clearAndSetSemantics
import app.kompas.ui.tour.LocalTour
import app.kompas.ui.tour.TourController
import app.kompas.ui.tour.TourOverlay
import app.kompas.ui.tour.TourTarget
import app.kompas.ui.tour.tourTarget
import app.kompas.ui.components.KompasSheet
import app.kompas.R
import app.kompas.ui.material.KompasBackdrop
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.LocalKompasBackdrop
import app.kompas.ui.material.LocalKompasMaterial
import app.kompas.ui.theme.LocalKompasColors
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
    tourOffered: Boolean? = true,
    onTourOffered: suspend () -> Unit = {},
    setupDenied: Boolean = false,
    onSetupDeniedShown: suspend () -> Unit = {},
    restoreNotice: Int? = null,
    onRestoreNoticeShown: () -> Unit = {},
    dateLine: String,
    checkInLine: String,
    today: @Composable () -> Unit,
    history: @Composable () -> Unit,
    trends: @Composable () -> Unit,
    meds: @Composable () -> Unit,
    reminders: @Composable () -> Unit,
    status: @Composable () -> Unit,
    backup: @Composable () -> Unit,
    settings: @Composable (AppDestination, () -> Unit, (AppDestination) -> Unit) -> Unit,
    help: @Composable () -> Unit,
    navController: NavHostController = rememberNavController(),
) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = AppDestination.fromRoute(backStack?.destination?.route)
    val tour = remember { TourController() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var offerDismissed by remember { mutableStateOf(false) }
    var pendingStart by remember { mutableStateOf(false) }
    LaunchedEffect(pendingStart, destination, tour.targets) {
        if (pendingStart && destination == AppDestination.Today && tour.targets.isNotEmpty()) {
            tour.start()
            pendingStart = false
        }
    }
    var menuOpen by remember { mutableStateOf(false) }
    BackHandler(enabled = menuOpen) { menuOpen = false }

    fun open(target: AppDestination) {
        menuOpen = false
        if (target == AppDestination.Help) {
            if (destination != AppDestination.Today && !navController.popBackStack(AppDestination.Today.route, false)) {
                navController.navigate(AppDestination.Today.route) { launchSingleTop = true }
            }
            pendingStart = true
            return
        }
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

    val snackbar = remember { SnackbarHostState() }
    val restoreNoticeText = restoreNotice?.let { stringResource(it) }
    LaunchedEffect(restoreNoticeText) {
        if (restoreNoticeText != null) {
            snackbar.showSnackbar(restoreNoticeText)
            onRestoreNoticeShown()
        }
    }
    val deniedText = stringResource(app.kompas.R.string.notif_denied_snackbar)
    val statusText = stringResource(app.kompas.R.string.menu_status)
    LaunchedEffect(setupDenied) {
        if (setupDenied) {
            if (snackbar.showSnackbar(deniedText, statusText) == SnackbarResult.ActionPerformed) open(AppDestination.Status)
            onSetupDeniedShown()
        }
    }
    val backdrop = remember { KompasBackdrop() }
    val layer = rememberGraphicsLayer()
    backdrop.layer = layer
    val density = LocalDensity.current
    var topPx by remember { mutableIntStateOf(0) }
    var bottomPx by remember { mutableIntStateOf(0) }
    val topPad = with(density) { topPx.toDp() }
    val bottomPad = if (destination.tab) with(density) { bottomPx.toDp() } else 0.dp
    val glass = LocalKompasMaterial.current == KompasMaterial.Glass
    val chrome = ShellChrome(
        top = topPad,
        bottom = if (destination.tab) bottomPad else 0.dp,
        contentUnderBars = glass && destination == AppDestination.Today,
    )
    CompositionLocalProvider(
        LocalKompasBackdrop provides backdrop,
        LocalShellChrome provides chrome,
        LocalTour provides tour,
    ) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().then(if (tour.step != null) Modifier.clearAndSetSemantics {} else Modifier).background(MaterialTheme.colorScheme.surface)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
                        .drawWithContent {
                            layer.record(
                                density = this,
                                layoutDirection = layoutDirection,
                                size = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                            ) {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(layer)
                        },
                ) {
                    if (glass) AmbientWash()
                    NavHost(
                        navController = navController,
                        startDestination = AppDestination.Today.route,
                        modifier = Modifier.padding(
                            top = if (chrome.contentUnderBars) 0.dp else topPad,
                            bottom = if (chrome.contentUnderBars) 0.dp else bottomPad,
                        ),
                    ) {
                        composable(AppDestination.Today.route) { today() }
                        composable(AppDestination.History.route) { history() }
                        composable(AppDestination.Trends.route) { trends() }
                        composable(AppDestination.Meds.route) { meds() }
                        composable(AppDestination.Reminders.route) { reminders() }
                        composable(AppDestination.Status.route) { status() }
                        composable(AppDestination.Backup.route) { backup() }
                        listOf(AppDestination.Settings, AppDestination.Look, AppDestination.SettingsTiles,
                            AppDestination.SettingsPresets, AppDestination.SettingsHelp,
                            AppDestination.SettingsAbout, AppDestination.SettingsDelete).forEach { page ->
                            composable(page.route) { settings(page, { open(AppDestination.Help) }, ::open) }
                        }
                        composable(AppDestination.Help.route) { help() }
                    }
                }
                KompasTopBar(
                    title = stringResource(destination.label),
                    subtitle = if (destination == AppDestination.Today) dateLine else null,
                    detail = if (destination == AppDestination.Today) checkInLine else null,
                    onBack = if (destination.tab) null else ({ navController.popBackStack() }),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .onSizeChanged { topPx = it.height },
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
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomPad))
                if (destination.tab) {
                    KompasNavBar(
                        selected = destination,
                        onSelect = ::open,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .onSizeChanged { bottomPx = it.height }
                            .tourTarget(TourTarget.Nav),
                    )
                }
            }
            TourOverlay(tour)
            val showOffer = tourOffered == false && !offerDismissed && destination == AppDestination.Today && tour.step == null
            fun answer(start: Boolean) {
                offerDismissed = true
                scope.launch { onTourOffered() }
                if (start) pendingStart = true
            }
            KompasSheet(
                visible = showOffer,
                title = stringResource(R.string.tour_offer_title),
                body = stringResource(R.string.tour_offer_body),
                primaryLabel = stringResource(R.string.tour_show_me),
                secondaryLabel = stringResource(R.string.tour_not_now),
                onPrimary = { answer(true) },
                onSecondary = { answer(false) },
                onDismiss = { answer(false) },
            )
        }
    }
}

@Composable
private fun AmbientWash() {
    val colors = LocalKompasColors.current
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .size(280.dp)
                .align(Alignment.TopEnd)
                .offset(x = 40.dp, y = (-60).dp)
                .blur(46.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .background(colors.ambientA, CircleShape),
        )
        Box(
            Modifier
                .size(300.dp)
                .align(Alignment.BottomStart)
                .offset(x = (-40).dp, y = 80.dp)
                .blur(50.dp, edgeTreatment = BlurredEdgeTreatment.Unbounded)
                .background(colors.ambientB, CircleShape),
        )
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
