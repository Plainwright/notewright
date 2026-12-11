package app.plainwright.note.ui

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.FormatColorReset
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.plainwright.note.R

/**
 * The eight note colours. Soft in light mode, deep in dark mode, so text stays easy to read on both. They live in
 * colour resources (values and values-night) so the home-screen widgets show exactly the same colours.
 */
object NoteColors {
    data class Swatch(@param:ColorRes val color: Int, @param:StringRes val name: Int)

    /** Index 0 is "no colour"; a note's colour field is an index into this list. */
    val all = listOf(
        Swatch(R.color.note_bg_0, R.string.color_none),
        Swatch(R.color.note_bg_1, R.string.color_red),
        Swatch(R.color.note_bg_2, R.string.color_orange),
        Swatch(R.color.note_bg_3, R.string.color_yellow),
        Swatch(R.color.note_bg_4, R.string.color_green),
        Swatch(R.color.note_bg_5, R.string.color_teal),
        Swatch(R.color.note_bg_6, R.string.color_blue),
        Swatch(R.color.note_bg_7, R.string.color_purple),
        Swatch(R.color.note_bg_8, R.string.color_gray),
    )

    /** The colour resource for colour [index]; an unknown index counts as no colour. */
    @ColorRes
    fun resource(index: Int): Int = (all.getOrNull(index) ?: all[0]).color
}

/** The background of a note in colour [index]; in the app, notes without a colour use the card colour. */
@Composable
fun noteBackground(index: Int): Color =
    if (index in 1..NoteColors.all.lastIndex) colorResource(NoteColors.all[index].color)
    else MaterialTheme.colorScheme.surfaceContainer

/** A row of round colour buttons. [selected] is the chosen index, or null for none. */
@Composable
fun ColorSwatches(selected: Int?, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NoteColors.all.forEachIndexed { index, swatch ->
            val name = stringResource(swatch.name)
            val isSelected = selected == index
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(noteBackground(index))
                    .border(
                        BorderStroke(
                            if (isSelected) 3.dp else 1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        CircleShape,
                    )
                    .clickable(role = Role.RadioButton) { onPick(index) }
                    .semantics {
                        contentDescription = name
                        this.selected = isSelected
                    },
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isSelected -> Icon(Icons.Filled.Check, contentDescription = null)
                    index == 0 -> Icon(
                        Icons.Outlined.FormatColorReset,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
