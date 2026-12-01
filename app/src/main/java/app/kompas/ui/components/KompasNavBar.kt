package app.kompas.ui.components

import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.ShowChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.kompas.ui.material.KompasRim
import app.kompas.ui.material.KompasSurface
import app.kompas.ui.material.KompasSurfaceKind
import app.kompas.ui.nav.AppDestination
import app.kompas.ui.nav.ShellTags
import app.kompas.ui.theme.KompasSpacing

@Composable
fun KompasNavBar(
    selected: AppDestination,
    onSelect: (AppDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    KompasSurface(
        kind = KompasSurfaceKind.Bar,
        rim = KompasRim.Top,
        modifier = modifier.fillMaxWidth(),
    ) {
        NavigationBar(
            containerColor = Color.Transparent,
            windowInsets = NavigationBarDefaults.windowInsets,
        ) {
            AppDestination.tabs.forEach { destination ->
                val isSelected = destination == selected
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelect(destination) },
                    alwaysShowLabel = true,
                    modifier = Modifier
                        .defaultMinSize(
                            minWidth = KompasSpacing.minTouchTarget,
                            minHeight = KompasSpacing.minTouchTarget,
                        )
                        .testTag(ShellTags.tab(destination)),
                    icon = {
                        Icon(
                            imageVector = destination.tabIcon(),
                            contentDescription = null,
                        )
                    },
                    label = {
                        Text(
                            text = stringResource(destination.label),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = scheme.onPrimaryContainer,
                        selectedTextColor = scheme.onSurface,
                        indicatorColor = scheme.primaryContainer,
                        unselectedIconColor = scheme.onSurfaceVariant,
                        unselectedTextColor = scheme.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

private fun AppDestination.tabIcon(): ImageVector = when (this) {
    AppDestination.Today -> Icons.Outlined.CalendarMonth
    AppDestination.History -> Icons.AutoMirrored.Outlined.FormatListBulleted
    AppDestination.Trends -> Icons.AutoMirrored.Outlined.ShowChart
    AppDestination.Meds -> Icons.Outlined.Medication
    else -> Icons.Outlined.CalendarMonth
}
