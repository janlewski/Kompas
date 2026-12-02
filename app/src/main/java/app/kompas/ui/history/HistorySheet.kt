package app.kompas.ui.history

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.LocalKompasMaterial
import app.kompas.ui.today.TodaySheet

/** Keep entry actions readable even when cross-window blur is ineffective. */
@Composable
internal fun HistorySheet(
    visible: Boolean,
    title: String,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    CompositionLocalProvider(LocalKompasMaterial provides KompasMaterial.Solid) {
        TodaySheet(visible = visible, title = title, onDismiss = onDismiss, content = content)
    }
}
