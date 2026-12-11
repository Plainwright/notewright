package app.plainwright.note.ui

import androidx.compose.ui.unit.Density
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteGridCellsTest {
    private fun columns(availableDp: Int, spacingDp: Int = 10): IntArray =
        with(NoteGridCells()) { Density(1f).calculateCrossAxisCellSizes(availableDp, spacingDp) }

    @Test
    fun phonesHeldUprightGetTwoColumns() {
        assertArrayEquals(intArrayOf(144, 144), columns(298)) // a small 330dp phone
        assertArrayEquals(intArrayOf(185, 184), columns(379)) // a 411dp phone
    }

    @Test
    fun widerScreensGetMoreColumnsThatFillTheWidth() {
        val sideways = columns(768)
        assertArrayEquals(intArrayOf(250, 249, 249), sideways)
        assertEquals(768, sideways.sum() + 10 * (sideways.size - 1))
        assertEquals(5, columns(1248).size) // a tablet
    }
}
