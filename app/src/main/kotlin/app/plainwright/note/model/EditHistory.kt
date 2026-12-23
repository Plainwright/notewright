package app.plainwright.note.model

/**
 * What Undo and Redo go back and forth through, for one open note. Typing is grouped, so one Undo takes back a word or so
 * and not a letter; anything else is a step of its own. [cost] is about how many letters a state holds: a very long note
 * keeps fewer steps, so the history can't fill the phone's memory.
 */
class EditHistory<T>(private val cost: (T) -> Int) {
    private val past = ArrayDeque<T>()
    private val future = ArrayDeque<T>()
    private var size = 0L
    private var group: String? = null
    private var lastAt = 0L

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Call before a change, with the state it changes. Changes with the same [group], soon after each other, are one step. */
    fun changing(state: T, group: String?, now: Long) {
        future.clear()
        val goesOn = group != null && group == this.group && now - lastAt in 0..PAUSE && past.isNotEmpty()
        this.group = group
        lastAt = now
        if (goesOn) return
        past.addLast(state)
        size += cost(state)
        while (past.size > 1 && (past.size > MAX_STEPS || size > MAX_LETTERS)) size -= cost(past.removeFirst())
    }

    /** The state before the last step, with [current] kept for Redo, or null when there is nothing to undo. */
    fun undo(current: T): T? {
        val state = past.removeLastOrNull() ?: return null
        size -= cost(state)
        future.addLast(current)
        group = null
        return state
    }

    fun redo(current: T): T? {
        val state = future.removeLastOrNull() ?: return null
        past.addLast(current)
        size += cost(current)
        group = null
        return state
    }

    fun clear() {
        past.clear()
        future.clear()
        size = 0
        group = null
    }

    companion object {
        /** A pause in typing this long starts a new step. */
        const val PAUSE = 1_500L
        const val MAX_STEPS = 300
        const val MAX_LETTERS = 4_000_000L
    }
}
