package app.plainwright.note.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.plainwright.note.R
import app.plainwright.note.data.Note
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Checklist
import app.plainwright.note.model.Repeat
import app.plainwright.note.model.DayLabel
import app.plainwright.note.model.dayLabel
import app.plainwright.note.model.displayTitle
import app.plainwright.note.model.previewText
import java.time.format.DateTimeFormatter

private val THIS_YEAR = DateTimeFormatter.ofPattern("d MMM")
private val OTHER_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy")

/** "Today", "Yesterday", "3 Dec" or "3 Dec 2025". */
@Composable
fun dayText(millis: Long, now: Long): String = when (val label = dayLabel(millis, now)) {
    DayLabel.Today -> stringResource(R.string.today)
    DayLabel.Yesterday -> stringResource(R.string.yesterday)
    is DayLabel.ThisYear -> label.date.format(THIS_YEAR)
    is DayLabel.OtherYear -> label.date.format(OTHER_YEAR)
}

/**
 * One note in a list or grid. [footer] replaces the usual date line (the Trash uses it for "days left").
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteCard(
    note: Note,
    now: Long,
    grid: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    footer: String? = null,
    /** What a tap does and what a long press does, read out by TalkBack ("Double-tap to open"). */
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    /** The name of the folder it is in, to show at the bottom, or null to leave it out. */
    folder: String? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .semantics { this.selected = selected }
            .combinedClickable(
                onClickLabel = onClickLabel,
                onLongClickLabel = onLongClickLabel,
                onClick = onClick,
                onLongClick = onLongClick,
            ),
        shape = shape,
        color = noteBackground(note.color),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val title = note.displayTitle()
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = title.ifEmpty { stringResource(if (note.locked) R.string.locked_note_title else R.string.untitled) },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = if (title.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (note.locked) {
                    Icon(
                        Icons.Outlined.Lock,
                        contentDescription = stringResource(R.string.locked),
                        modifier = Modifier.padding(start = 8.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when {
                    selected -> Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.padding(start = 8.dp).size(20.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    note.pinned -> Icon(
                        Icons.Filled.PushPin,
                        contentDescription = stringResource(R.string.pinned),
                        modifier = Modifier.padding(start = 8.dp).size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            var progress: String? = null
            // A locked note shows its title and nothing of what is in it.
            if (!note.locked) when (note.kind) {
                NoteKind.TEXT -> {
                    val preview = note.previewText()
                    if (preview.isNotEmpty()) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = if (grid) 8 else 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                NoteKind.CHECKLIST -> {
                    val items = Checklist.ordered(Checklist.parse(note.body).filter { it.text.isNotBlank() })
                    // The first item already serves as the title when the note has none.
                    val shown = if (note.title.isBlank()) items.drop(1) else items
                    shown.take(if (grid) 6 else 3).forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (item.checked) Icons.Filled.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.text,
                                modifier = Modifier.padding(start = 8.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                            )
                        }
                    }
                    if (items.isNotEmpty()) {
                        progress = stringResource(R.string.checklist_progress, items.count { it.checked }, items.size)
                    }
                }
            }

            val reminder = note.reminderAt
            if (reminder != null) {
                val text = withRepeat(reminderText(reminder, now), Repeat.parse(note.reminderRepeat)?.unit)
                val spoken = stringResource(R.string.reminder_named, text)
                Row(
                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = spoken },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Outlined.Alarm,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = text,
                        modifier = Modifier.padding(start = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            val date = footer ?: dayText(note.updatedAt, now)
            Text(
                text = listOfNotNull(date, progress, folder).joinToString("  ·  "),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
