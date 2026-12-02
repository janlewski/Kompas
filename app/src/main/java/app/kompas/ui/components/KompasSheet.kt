package app.kompas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import android.os.Build
import android.view.WindowManager
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import app.kompas.ui.material.KompasMaterial
import app.kompas.ui.material.LocalKompasMaterial
import app.kompas.ui.material.KompasSurface
import app.kompas.ui.material.KompasSurfaceKind
import app.kompas.ui.nav.ShellTags
import app.kompas.ui.theme.KompasFullShape
import app.kompas.ui.theme.KompasSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KompasSheet(
    visible: Boolean,
    title: String,
    body: String,
    primaryLabel: String,
    secondaryLabel: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    val view = LocalView.current
    val material = LocalKompasMaterial.current
    val blurPx = with(LocalDensity.current) { 20.dp.roundToPx() }
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        if (Build.VERSION.SDK_INT < 31) return@SideEffect
        val manager = view.context.getSystemService(WindowManager::class.java)
        val radius = if (material == KompasMaterial.Glass && manager.isCrossWindowBlurEnabled) blurPx else 0
        window.setBackgroundBlurRadius(radius)
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = Color.Transparent,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.30f),
        dragHandle = null,
        tonalElevation = 0.dp,
    ) {
        KompasSurface(kind = KompasSurfaceKind.Sheet, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        top = 14.dp,
                        end = 20.dp,
                        bottom = 18.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(KompasSpacing.space3),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 32.dp, height = 4.dp)
                        .background(MaterialTheme.colorScheme.outline, KompasFullShape),
                )
                Text(text = title, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledPill(
                    text = primaryLabel,
                    onClick = onPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(ShellTags.SHEET_PRIMARY),
                )
                TextPill(
                    text = secondaryLabel,
                    onClick = onSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(ShellTags.SHEET_SECONDARY),
                )
            }
        }
    }
}
