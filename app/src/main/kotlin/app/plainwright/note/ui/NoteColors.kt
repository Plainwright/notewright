package app.plainwright.note.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.plainwright.note.R

/** The eight note colours. Soft in light mode, deep in dark mode, so text stays easy to read on both. */
object NoteColors {
    data class Swatch(val light: Color, val dark: Color, @param:StringRes val name: Int)

    /** Index 0 is "no colour"; a note's colour field is an index into this list. */
    val all = listOf(
        Swatch(Color.Unspecified, Color.Unspecified, R.string.color_none),
        Swatch(Color(0xFFF7D6D2), Color(0xFF5A2A26), R.string.color_red),
        Swatch(Color(0xFFFADFC2), Color(0xFF5C3A1D), R.string.color_orange),
        Swatch(Color(0xFFF5EBAF), Color(0xFF544D1F), R.string.color_yellow),
        Swatch(Color(0xFFDCEBC5), Color(0xFF33461F), R.string.color_green),
        Swatch(Color(0xFFCCEAE3), Color(0xFF1E4740), R.string.color_teal),
        Swatch(Color(0xFFD3E1F4), Color(0xFF233A56), R.string.color_blue),
        Swatch(Color(0xFFE2D8F2), Color(0xFF3B2E54), R.string.color_purple),
        Swatch(Color(0xFFE3E0D9), Color(0xFF3A3731), R.string.color_gray),
    )
}

/** The background of a note in colour [index]; notes without a colour use the card colour. */
@Composable
fun noteBackground(index: Int): Color {
    val swatch = NoteColors.all.getOrNull(index) ?: NoteColors.all[0]
    val c = if (isSystemInDarkTheme()) swatch.dark else swatch.light
    return if (c == Color.Unspecified) MaterialTheme.colorScheme.surfaceContainer else c
}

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
