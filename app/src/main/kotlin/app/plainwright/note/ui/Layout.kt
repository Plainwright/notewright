package app.plainwright.note.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Lists and notes never get wider than this, so lines stay easy to read on big phones turned sideways and tablets. */
private val READABLE_WIDTH = 720.dp

/**
 * Fills [modifier]'s space and hands [content] the side padding to use: at least [min], and more on wide screens,
 * so the content stays at most 720dp wide, in the middle. Scrolling still works across the whole width.
 */
@Composable
fun ReadableWidth(modifier: Modifier, min: Dp = 16.dp, content: @Composable (side: Dp) -> Unit) {
    BoxWithConstraints(modifier) {
        content(maxOf(min, (maxWidth - READABLE_WIDTH) / 2))
    }
}

/**
 * Grid columns: two on a phone held upright, however narrow, and more when the screen has room for columns
 * at least [minWidth] wide (a phone turned sideways, a foldable, a tablet).
 */
data class NoteGridCells(private val minWidth: Dp = 200.dp, private val minCount: Int = 2) : StaggeredGridCells {
    override fun Density.calculateCrossAxisCellSizes(availableSize: Int, spacing: Int): IntArray {
        val count = ((availableSize + spacing) / (minWidth.roundToPx() + spacing)).coerceAtLeast(minCount)
        val cells = (availableSize - spacing * (count - 1)).coerceAtLeast(0)
        val size = cells / count
        val extra = cells % count
        return IntArray(count) { size + if (it < extra) 1 else 0 }
    }
}
