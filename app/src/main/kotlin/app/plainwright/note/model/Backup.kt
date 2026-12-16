package app.plainwright.note.model

import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.time.Instant
import java.time.ZoneId

/**
 * A NoteWright backup: one JSON file with every note, archived and trashed ones included.
 *
 * The layout is shared by all Plainwright apps: `format` is always "plainwright-backup", `app` says which app
 * wrote it, and `formatVersion` goes up only when an older app could no longer read the file correctly.
 * Adding a field doesn't need a new version, because readers skip fields they don't know.
 */
object Backup {
    const val FORMAT = "plainwright-backup"
    const val FORMAT_VERSION = 1
    const val APP = "notewright"
    const val MIME_TYPE = "application/json"

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** The name the system file picker suggests, like "NoteWright backup 2026-12-10.json". */
    fun fileName(now: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        "NoteWright backup ${Instant.ofEpochMilli(now).atZone(zone).toLocalDate()}.json"

    fun write(notes: List<Note>, appVersion: String, now: Long): String = json.encodeToString(
        BackupFile.serializer(),
        BackupFile(
            format = FORMAT,
            formatVersion = FORMAT_VERSION,
            app = APP,
            appVersion = appVersion,
            exportedAt = Instant.ofEpochMilli(now).toString(),
            notes = notes.map { it.toBackup() },
        ),
    )

    /** Reads a backup file. Never throws: a file it can't use comes back as one of the [ReadResult] failures. */
    fun read(text: String): ReadResult {
        val root = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (e: Exception) {
            null
        } ?: return if (text.contains("\"$FORMAT\"")) ReadResult.Damaged else ReadResult.NotABackup

        if (root.string("format") != FORMAT) return ReadResult.NotABackup
        val app = root.string("app")
        if (app != APP) return ReadResult.OtherApp(app.orEmpty())
        val version = root["formatVersion"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
            ?: return ReadResult.Damaged
        if (version > FORMAT_VERSION) return ReadResult.NewerFormat
        if (version < 1) return ReadResult.Damaged

        val file = try {
            json.decodeFromJsonElement(BackupFile.serializer(), root)
        } catch (e: Exception) {
            return ReadResult.Damaged
        }
        // A note without an id can't be matched to anything; if an id shows up twice, the newer copy counts.
        val notes = file.notes
            .filter { it.id.isNotBlank() }
            .map { it.toNote() }
            .groupBy { it.id }
            .map { (_, copies) -> copies.maxBy { it.updatedAt } }
        return ReadResult.Ok(notes)
    }

    private fun JsonObject.string(key: String): String? =
        runCatching { this[key]?.jsonPrimitive?.contentOrNull }.getOrNull()

    private fun Note.toBackup() = BackupNote(
        id = id,
        kind = kind.name.lowercase(),
        title = title,
        body = body,
        color = color,
        pinned = pinned,
        archived = archived,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        reminderAt = reminderAt,
    )

    private fun BackupNote.toNote() = Note(
        id = id,
        kind = NoteKind.entries.firstOrNull { it.name.equals(kind, ignoreCase = true) } ?: NoteKind.TEXT,
        title = title,
        body = body,
        color = if (color in 0..MAX_COLOR) color else 0,
        pinned = pinned,
        createdAt = createdAt,
        updatedAt = updatedAt,
        deletedAt = deletedAt,
        archived = archived,
        // A note in the Trash never has a reminder.
        reminderAt = reminderAt.takeIf { deletedAt == null },
    )

    private const val MAX_COLOR = 8
}

sealed interface ReadResult {
    data class Ok(val notes: List<Note>) : ReadResult
    /** Not JSON, or JSON that isn't a Plainwright backup. */
    data object NotABackup : ReadResult
    /** A backup from another Plainwright app, named by [app]. */
    data class OtherApp(val app: String) : ReadResult
    /** Written by a newer NoteWright in a layout this one doesn't know. */
    data object NewerFormat : ReadResult
    /** Looks like a NoteWright backup but parts are missing or broken. */
    data object Damaged : ReadResult
}

/** What restoring a backup will do: write [write], and how many notes were [added], [updated] or [unchanged]. */
data class RestorePlan(val write: List<Note>, val added: Int, val updated: Int, val unchanged: Int)

/**
 * Restoring never deletes anything. A note the phone doesn't have is added. A note on both keeps the copy
 * that changed last (by `updatedAt`); when the phone's copy is as new or newer, it stays as it is.
 *
 * Reminders: a restored note keeps its reminder only while that is still to come at [now], so an old backup
 * doesn't set off reminders that went off long ago. When the backup's newer copy has no reminder to come but the
 * phone's copy has, the phone's reminder is kept: a reminder you still expect is never lost.
 */
fun planRestore(phone: List<Note>, backup: List<Note>, now: Long = System.currentTimeMillis()): RestorePlan {
    val byId = phone.associateBy { it.id }
    val write = mutableListOf<Note>()
    var added = 0
    var updated = 0
    var unchanged = 0
    for (note in backup) {
        val mine = byId[note.id]
        when {
            mine == null -> { write += note.copy(reminderAt = note.upcomingReminder(now)); added++ }
            note.updatedAt > mine.updatedAt -> {
                val reminder = if (note.deletedAt != null) null else note.upcomingReminder(now) ?: mine.upcomingReminder(now)
                write += note.copy(reminderAt = reminder)
                updated++
            }
            else -> unchanged++
        }
    }
    return RestorePlan(write, added, updated, unchanged)
}

/** This note's reminder if it is still to come at [now] and the note isn't in the Trash. */
private fun Note.upcomingReminder(now: Long): Long? = reminderAt?.takeIf { it > now && deletedAt == null }

@Serializable
private data class BackupFile(
    val format: String,
    val formatVersion: Int,
    val app: String,
    val appVersion: String = "",
    val exportedAt: String = "",
    val notes: List<BackupNote> = emptyList(),
)

/** One note in a backup. Times are milliseconds since 1970 (UTC), exactly as the phone stores them. */
@Serializable
private data class BackupNote(
    val id: String,
    /** "text" or "checklist". A checklist's body holds one item per line: "[ ] open" or "[x] done". */
    val kind: String = "text",
    val title: String = "",
    val body: String = "",
    /** 0 is no colour, 1 to 8 are red, orange, yellow, green, teal, blue, purple, grey. */
    val color: Int = 0,
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    /** When the note went to the Trash, or null. */
    val deletedAt: Long? = null,
    /** When to remind you of the note, or null. Added in NoteWright 0.0.6; older backups simply don't have it. */
    val reminderAt: Long? = null,
)
