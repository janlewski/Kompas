package app.kompas.ui.tour

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.onGloballyPositioned

@Composable
fun Modifier.tourTarget(target: TourTarget): Modifier {
    val tour = LocalTour.current ?: return this
    val requester = remember(tour, target) { BringIntoViewRequester() }
    DisposableEffect(tour, target) {
        tour.requesters[target] = requester
        onDispose { tour.bounds.remove(target); tour.requesters.remove(target) }
    }
    return bringIntoViewRequester(requester).onGloballyPositioned { tour.bounds[target] = Rect(it.positionInRoot(), androidx.compose.ui.geometry.Size(it.size.width.toFloat(), it.size.height.toFloat())) }
}
