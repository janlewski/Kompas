package app.kompas.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
