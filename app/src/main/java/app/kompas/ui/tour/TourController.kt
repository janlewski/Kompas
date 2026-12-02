package app.kompas.ui.tour

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.relocation.BringIntoViewRequester

enum class TourTarget { Sleep, Ratings, Notes, Save, Nav }

class TourController {
    val requesters = mutableMapOf<TourTarget, BringIntoViewRequester>()
    val bounds = mutableStateMapOf<TourTarget, Rect>()
    var targets by mutableStateOf<List<TourTarget>>(emptyList())
    var step by mutableStateOf<Int?>(null)
    val current: TourTarget? get() = step?.let { targets.getOrNull(it) }
    fun start() { step = 0 }
    fun skip() { step = null }
    fun next() { step = step?.let { if (it + 1 < targets.size) it + 1 else null } }
    fun back() { step = step?.let { (it - 1).coerceAtLeast(0) } }
}

val LocalTour = staticCompositionLocalOf<TourController?> { null }
