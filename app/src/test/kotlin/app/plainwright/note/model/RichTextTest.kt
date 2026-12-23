package app.plainwright.note.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class RichTextTest {
    private fun rich(text: String, marks: String? = null) = RichText.of(text, marks)

    /** Types [key] at [at], as the keyboard does, and returns the text, its marks and the cursor. */
    private fun RichText.key(at: Int, key: String, looks: Set<Look>? = null): Edited =
        typed(text.replaceRange(at, at, key), at + key.length, looks)

    private fun RichText.backspace(at: Int): Edited = typed(text.removeRange(at - 1, at), at - 1)

    @Test
    fun boldGrowsWhileYouTypeInItAndStaysPutAroundIt() {
        val r = rich("make milk now", "b5-9")
        assertEquals("b5-10", r.key(9, "s").rich.encodeMarks())
        assertEquals("b5-10", r.key(7, "x").rich.encodeMarks())
        // In front of it, the letter follows the ordinary text before it.
        assertEquals("b6-10", r.key(5, "x").rich.encodeMarks())
        assertEquals("b6-10", r.key(0, "x").rich.encodeMarks())
        assertEquals("b5-8", r.backspace(9).rich.encodeMarks())
        assertNull(r.typed("make now", 5).rich.encodeMarks())
    }

    @Test
    fun aPickedLookCountsForWhatIsTypedNext() {
        val on = rich("ab").key(2, "c", setOf(Look.BOLD)).rich
        assertEquals("b2-3", on.encodeMarks())
        // Turned off in the middle of bold text, the new letter splits it.
        assertEquals("b0-2;b3-5", rich("abcd", "b0-4").key(2, "x", emptySet()).rich.encodeMarks())
    }

    @Test
    fun boldTurnsOnAndOffForASelection() {
        val on = rich("one two three").toggle(Look.BOLD, 4, 7)
        assertEquals("b4-7", on.encodeMarks())
        assertEquals("b0-13", on.toggle(Look.BOLD, 0, 13).encodeMarks())
        assertEquals("b4-5;b6-7", on.toggle(Look.BOLD, 5, 6).encodeMarks())
        assertNull(on.toggle(Look.BOLD, 4, 7).encodeMarks())
        assertTrue(on.lookNow(4, 7).bold)
        assertFalse(on.lookNow(3, 7).bold)
        assertTrue(on.lookNow(7, 7).bold)
    }

    @Test
    fun headingsCoverTheirLineAndEndWithIt() {
        val h = rich("Plan\nwords").toggleHeading(2, 2)
        assertEquals("h0-4", h.encodeMarks())
        assertEquals("h0-5", h.key(4, "s").rich.encodeMarks())
        assertEquals("h0-5", h.key(0, "A").rich.encodeMarks())
        // Enter after it starts ordinary text; Enter before it pushes it down.
        assertEquals("h0-4", h.key(4, "\n").rich.encodeMarks())
        assertEquals("h1-5", h.key(0, "\n").rich.encodeMarks())
        assertEquals("h0-2", h.key(2, "\n").rich.encodeMarks())
        assertNull(h.toggleHeading(0, 0).encodeMarks())
        assertNull(h.typed("words", 0).rich.encodeMarks())
        // Joined onto an ordinary line, it is ordinary text.
        assertNull(rich("a\nPlan", "h2-6").backspace(2).rich.encodeMarks())
        // An empty heading waits for its words.
        assertEquals("h0-1", rich("").toggleHeading(0, 0).key(0, "P").rich.encodeMarks())
    }

    @Test
    fun enterGoesOnWithAListAndEndsAnEmptyOne() {
        val list = rich("• milk")
        val next = list.key(6, "\n")
        assertEquals("• milk\n• ", next.rich.text)
        assertEquals(9, next.start)
        val ended = next.rich.key(9, "\n")
        assertEquals("• milk\n", ended.rich.text)
        assertEquals(7, ended.start)
        assertEquals("• mi\n• lk", list.key(4, "\n").rich.text)
        assertEquals("\n• milk", list.key(0, "\n").rich.text)
    }

    @Test
    fun numbersCountOnThroughTheRestOfTheList() {
        val r = rich("1. a\n2. b\n3. c\nend").key(4, "\n")
        assertEquals("1. a\n2. \n3. b\n4. c\nend", r.rich.text)
        assertEquals(8, r.start)
        val long = (1..9).joinToString("\n") { "$it. x" }
        assertTrue(rich(long).key(4, "\n").rich.text.endsWith("9. x\n10. x"))
    }

    @Test
    fun backspaceAfterABulletTakesTheWholeBullet() {
        val r = rich("a\n• b").backspace(4)
        assertEquals("a\nb", r.rich.text)
        assertEquals(2, r.start)
        assertEquals("b", rich("12. b").backspace(4).rich.text)
        assertEquals("• ", rich("• b").backspace(3).rich.text)
    }

    @Test
    fun listsTurnOnAndOffAndChangeKind() {
        val r = rich("milk\n\nbread", "b0-4;h6-11")
        val bullets = r.toggleList(numbered = false, start = 0, end = 11)
        assertEquals("• milk\n\n• bread", bullets.rich.text)
        assertEquals("b2-6;h8-15", bullets.rich.encodeMarks())
        assertEquals(15, bullets.end)
        val numbers = bullets.rich.toggleList(numbered = true, start = 0, end = 15)
        assertEquals("1. milk\n\n2. bread", numbers.rich.text)
        val off = numbers.rich.toggleList(numbered = true, start = 0, end = 17)
        assertEquals(r, off.rich)
        val empty = rich("").toggleList(numbered = false, start = 0, end = 0)
        assertEquals("• ", empty.rich.text)
        assertEquals(2, empty.start)
        assertTrue(empty.rich.lookNow(2, 2).bullets)
    }

    @Test
    fun theCursorTellsWhichOfTheSameLettersIsNew() {
        assertEquals(Change(0, 0, "a"), Change.between("aa", "aaa", 1))
        assertEquals(Change(2, 2, "a"), Change.between("aa", "aaa", 3))
        assertEquals(Change(1, 2, ""), Change.between("aaa", "aa", 1))
        // A cursor that doesn't fit the change still gives the right text.
        assertEquals(Change(1, 2, "x"), Change.between("abc", "axc", 0))
    }

    @Test
    fun storedMarksThatDontFitAreLeftOut() {
        assertEquals("b0-2", rich("ab", "b0-2;b1-9;q0-1;h1-2;i;b-1-2;b2-1").encodeMarks())
        assertNull(rich("ab", "rubbish").encodeMarks())
        assertEquals("b0-4;i1-2;h5-7", rich("abcd\nxy", "i1-2;b0-2;b2-4;h5-6").encodeMarks())
    }

    /** Thousands of random edits: the words are always exactly what was typed, and the marks always fit them. */
    @Test
    fun marksAlwaysFitWhateverYouDo() {
        val random = Random(4)
        val keys = listOf("a", "b ", "\n", "word", "x\ny\n", ". ", "1. ", "• ")
        repeat(300) {
            var r = RichText("")
            repeat(60) {
                val a = random.nextInt(r.text.length + 1)
                val b = random.nextInt(a, r.text.length + 1)
                r = when (random.nextInt(8)) {
                    0 -> r.toggle(Look.BOLD, a, b)
                    1 -> r.toggle(Look.ITALIC, a, b)
                    2 -> r.toggleHeading(a, b)
                    3 -> r.toggleList(random.nextBoolean(), a, b).also { assertTrue(it.start in 0..it.rich.text.length && it.end in it.start..it.rich.text.length) }.rich
                    4 -> r.replace(a, b, "").also { edited -> assertEquals(r.text.removeRange(a, b), edited.text) }
                    else -> {
                        val key = keys[random.nextInt(keys.size)]
                        val typed = r.text.replaceRange(a, b, key)
                        assertEquals(typed, r.replace(a, b, key).text)
                        r.typed(typed, a + key.length).also { assertTrue(it.start in 0..it.rich.text.length) }.rich
                    }
                }
                assertEquals(r, RichText.of(r.text, r.encodeMarks()))
            }
        }
    }
}
