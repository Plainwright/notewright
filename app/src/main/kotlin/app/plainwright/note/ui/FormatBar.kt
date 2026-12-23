package app.plainwright.note.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.plainwright.note.R
import app.plainwright.note.data.NoteKind
import app.plainwright.note.model.Look
import app.plainwright.note.model.Mark

/** Undo and Redo, and for a text note bold, italic, heading and lists. It sits right above the keyboard. */
@Composable
fun FormatBar(vm: EditorViewModel, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = vm::undo, enabled = vm.canUndo) {
            Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = stringResource(R.string.undo))
        }
        IconButton(onClick = vm::redo, enabled = vm.canRedo) {
            Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = stringResource(R.string.redo))
        }
        if (vm.state.kind == NoteKind.TEXT) {
            val now = vm.lookNow
            LookButton(Icons.Outlined.FormatBold, R.string.bold, now.bold) { vm.toggleLook(Look.BOLD) }
            LookButton(Icons.Outlined.FormatItalic, R.string.italic, now.italic) { vm.toggleLook(Look.ITALIC) }
            LookButton(Icons.Outlined.Title, R.string.heading, now.heading) { vm.toggleHeading() }
            LookButton(Icons.AutoMirrored.Outlined.FormatListBulleted, R.string.bullets, now.bullets) { vm.toggleList(numbered = false) }
            LookButton(Icons.Outlined.FormatListNumbered, R.string.numbers, now.numbers) { vm.toggleList(numbered = true) }
        }
    }
}

@Composable
private fun LookButton(icon: ImageVector, label: Int, on: Boolean, onToggle: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .padding(4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (on) colors.primary else Color.Transparent)
            .toggleable(value = on, role = Role.Checkbox) { onToggle() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = stringResource(label), tint = if (on) colors.onPrimary else colors.onSurface)
    }
}

/** Shows bold, italic and headings while the text itself stays the plain words, letter for letter. */
@Composable
fun rememberMarksShown(marks: List<Mark>): VisualTransformation = remember(marks) {
    if (marks.isEmpty()) {
        VisualTransformation.None
    } else {
        VisualTransformation { text ->
            val spans = marks.mapNotNull { m ->
                // The words and the marks change together, but a frame may still draw the words from before.
                val end = minOf(m.end, text.length)
                if (m.start < end) AnnotatedString.Range(style(m.look), m.start, end) else null
            }
            TransformedText(AnnotatedString(text.text, spans), OffsetMapping.Identity)
        }
    }
}

private fun style(look: Look): SpanStyle = when (look) {
    Look.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    Look.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    Look.HEADING -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 1.35.em)
}
