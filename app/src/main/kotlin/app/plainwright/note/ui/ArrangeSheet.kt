package app.plainwright.note.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SortByAlpha
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.plainwright.note.R
import app.plainwright.note.model.SortOrder
import app.plainwright.note.model.ViewMode

/** One sheet with three tabs, Colour, Sort and View, the way ColorNote users expect it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArrangeSheet(
    sort: SortOrder,
    view: ViewMode,
    colorFilter: Int?,
    onSort: (SortOrder) -> Unit,
    onView: (ViewMode) -> Unit,
    onColorFilter: (Int?) -> Unit,
    onDismiss: () -> Unit,
) {
    var tab by rememberSaveable { mutableIntStateOf(1) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PrimaryTabRow(selectedTabIndex = tab) {
            listOf(
                Icons.Outlined.Palette to R.string.color,
                Icons.Outlined.Schedule to R.string.sort,
                Icons.Outlined.ViewAgenda to R.string.view,
            ).forEachIndexed { index, (icon, label) ->
                Tab(
                    selected = tab == index,
                    onClick = { tab = index },
                    text = { Text(stringResource(label)) },
                    icon = { Icon(icon, contentDescription = null) },
                )
            }
        }
        Column(Modifier.fillMaxWidth().heightIn(min = 280.dp).padding(top = 8.dp, bottom = 32.dp)) {
            when (tab) {
                0 -> Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
                    FilterChip(
                        selected = colorFilter == null,
                        onClick = { onColorFilter(null) },
                        label = { Text(stringResource(R.string.all_colors)) },
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                    ColorSwatches(selected = colorFilter, onPick = { onColorFilter(it) })
                }
                1 -> Column(Modifier.selectableGroup()) {
                    Choice(Icons.Outlined.Schedule, R.string.sort_changed, sort == SortOrder.CHANGED) { onSort(SortOrder.CHANGED) }
                    Choice(Icons.Outlined.Today, R.string.sort_created, sort == SortOrder.CREATED) { onSort(SortOrder.CREATED) }
                    Choice(Icons.Outlined.SortByAlpha, R.string.sort_title, sort == SortOrder.TITLE) { onSort(SortOrder.TITLE) }
                    Choice(Icons.Outlined.Palette, R.string.sort_color, sort == SortOrder.COLOR) { onSort(SortOrder.COLOR) }
                }
                else -> Column(Modifier.selectableGroup()) {
                    Choice(Icons.AutoMirrored.Outlined.ViewList, R.string.view_list, view == ViewMode.LIST) { onView(ViewMode.LIST) }
                    Choice(Icons.Outlined.GridView, R.string.view_grid, view == ViewMode.GRID) { onView(ViewMode.GRID) }
                }
            }
        }
    }
}

@Composable
private fun Choice(icon: ImageVector, label: Int, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(label), modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(selected = selected, onClick = null)
    }
}
