package app.kompas.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kompas.R
import app.kompas.ui.material.KompasSurface
import app.kompas.ui.material.KompasSurfaceKind
import app.kompas.ui.nav.ShellTags

data class KompasMenuItem(
    @StringRes val label: Int,
    val tag: String,
    val onClick: () -> Unit,
)

@Composable
fun KompasMenu(
    expanded: Boolean,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    items: List<KompasMenuItem>,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onOpen,
        modifier = modifier
            .size(48.dp)
            .testTag(ShellTags.MENU),
    ) {
        Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = stringResource(R.string.menu_open),
        )
    }
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.width(236.dp),
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
    ) {
        KompasSurface(kind = KompasSurfaceKind.Menu, modifier = Modifier.fillMaxWidth()) {
            Column {
                items.forEach { item ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(item.label),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        onClick = item.onClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag(item.tag),
                    )
                }
            }
        }
    }
}
