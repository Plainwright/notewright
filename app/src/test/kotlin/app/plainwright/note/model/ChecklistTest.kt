package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ChecklistTest {
    @Test
    fun formatAndParseGiveBackTheSameItems() {
        val items = listOf(ChecklistItem("Milk"), ChecklistItem("Bread", checked = true), ChecklistItem("[x] not a tick"))
        assertEquals(items, Checklist.parse(Checklist.format(items)))
    }

    @Test
    fun plainLinesBecomeOpenItems() {
        assertEquals(listOf(ChecklistItem("Eggs"), ChecklistItem("Tea", true)), Checklist.parse("Eggs\n[X] Tea"))
        assertEquals(emptyList<ChecklistItem>(), Checklist.parse(""))
    }

    @Test
    fun tickedItemsGoBelowOpenOnesInTheirOwnOrder() {
        val items = listOf(ChecklistItem("a", true), ChecklistItem("b"), ChecklistItem("c", true), ChecklistItem("d"))
        assertEquals(listOf("b", "d", "a", "c"), Checklist.ordered(items).map { it.text })
    }

    @Test
    fun noteAndChecklistTurnIntoEachOther() {
        val items = Checklist.fromText("  Milk \n\nBread\n")
        assertEquals(listOf(ChecklistItem("Milk"), ChecklistItem("Bread")), items)
        assertEquals("Milk\nBread", Checklist.toText(items))
    }

    @Test
    fun newLinesInsideAnItemDontBreakTheList() {
        assertEquals("[ ] a b", Checklist.format(listOf(ChecklistItem("a\nb"))))
    }
}
