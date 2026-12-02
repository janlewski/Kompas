package app.kompas.ui.tour

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.ui.theme.rememberReducedMotion
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TourOverlay(tour: TourController) {
    val index = tour.step ?: return
    BackHandler { tour.skip() }
    val target = tour.current ?: return
    val bounds = tour.bounds[target] ?: return
    val reduced = rememberReducedMotion()
    val duration = if (reduced) 0 else 280
    val spec = tween<Float>(duration, easing = FastOutSlowInEasing)
    val left by animateFloatAsState(bounds.left, spec, label = "tour left")
    val top by animateFloatAsState(bounds.top, spec, label = "tour top")
    val right by animateFloatAsState(bounds.right, spec, label = "tour right")
    val bottom by animateFloatAsState(bounds.bottom, spec, label = "tour bottom")
    val scrim = MaterialTheme.colorScheme.scrim.copy(alpha = 0.62f)
    val ring = MaterialTheme.colorScheme.inversePrimary
    val density = LocalDensity.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(index) { focus.requestFocus() }
    val description = stringResource(target.description)
    val targetName = stringResource(target.nameResource)
    val pane = stringResource(R.string.tour_pane_title)
    val announcement = stringResource(R.string.tour_announcement, index + 1, tour.targets.size, description, targetName)
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenHeight = with(density) { maxHeight.toPx() }
        val interaction = remember { MutableInteractionSource() }
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .clickable(interactionSource = interaction, indication = null) {}) {
            drawRect(scrim)
            val pad = 6.dp.toPx()
            val start = Offset(left - pad, top - pad)
            val size = Size((right - left + 2 * pad).coerceAtLeast(0f), (bottom - top + 2 * pad).coerceAtLeast(0f))
            val radius = CornerRadius(24.dp.toPx())
            drawRoundRect(androidx.compose.ui.graphics.Color.Transparent, start, size, radius, blendMode = BlendMode.Clear)
            drawRoundRect(ring, start, size, radius, style = Stroke(2.dp.toPx()))
        }
        var cardHeight by remember { mutableIntStateOf(0) }
        val gap = with(density) { 16.dp.toPx() }
        val y = if ((top + bottom) / 2 < screenHeight / 2) bottom + gap else top - cardHeight - gap
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .offset { IntOffset(0, y.coerceIn(0f, (screenHeight - cardHeight).coerceAtLeast(0f)).roundToInt()) }
                .onSizeChanged { cardHeight = it.height }
                .focusRequester(focus).focusable()
                .semantics { paneTitle = pane; contentDescription = announcement; liveRegion = LiveRegionMode.Polite },
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.heightIn(max = maxHeight).verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text(stringResource(R.string.tour_step_counter, index + 1, tour.targets.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(description, style = MaterialTheme.typography.bodyLarge)
                FlowRow(horizontalArrangement = Arrangement.End, verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = tour::skip) { Text(stringResource(R.string.tour_skip)) }
                    if (index > 0) TextButton(onClick = tour::back) { Text(stringResource(R.string.action_back)) }
                    Button(onClick = tour::next) { Text(stringResource(if (index == tour.targets.lastIndex) R.string.action_done else R.string.action_next)) }
                }
            }
        }
    }
}

private val TourTarget.description: Int get() = when (this) {
    TourTarget.Sleep -> R.string.tour_step_sleep
    TourTarget.Ratings -> R.string.tour_step_ratings
    TourTarget.Notes -> R.string.tour_step_notes
    TourTarget.Save -> R.string.tour_step_save
    TourTarget.Nav -> R.string.tour_step_nav
}
private val TourTarget.nameResource: Int get() = when (this) {
    TourTarget.Sleep -> R.string.tour_target_sleep
    TourTarget.Ratings -> R.string.tour_target_ratings
    TourTarget.Notes -> R.string.tour_target_notes
    TourTarget.Save -> R.string.tour_target_save
    TourTarget.Nav -> R.string.tour_target_nav
}
