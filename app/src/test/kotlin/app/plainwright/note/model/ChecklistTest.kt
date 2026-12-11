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
    fun enterSplitsAnItemAndPastedLinesBecomeItems() {
        assertEquals(listOf("Milk"), Checklist.splitTyped("Milk"))
        // Enter at the end starts an empty item; Enter in the middle moves the rest down.
        assertEquals(listOf("Milk", ""), Checklist.splitTyped("Milk\n"))
        assertEquals(listOf("Mi", "lk"), Checklist.splitTyped("Mi\nlk"))
        // A pasted list: one item per line, blank lines in between dropped, Windows line ends too.
        assertEquals(listOf("Eggs", "Milk", "Tea"), Checklist.splitTyped("Eggs\r\nMilk\n\n  \nTea"))
        assertEquals(listOf("", "Milk", ""), Checklist.splitTyped("\nMilk\n\n"))
    }

    @Test
    fun newLinesInsideAnItemDontBreakTheList() {
        assertEquals("[ ] a b", Checklist.format(listOf(ChecklistItem("a\nb"))))
    }
}
