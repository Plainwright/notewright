package app.plainwright.note.ui

import android.text.format.DateFormat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import app.plainwright.note.R
import app.plainwright.note.model.QuickReminder
import app.plainwright.note.model.ReminderDay
import app.plainwright.note.model.ReminderTimes
import app.plainwright.note.model.RepeatUnit
import app.plainwright.note.model.reminderDay
import app.plainwright.note.reminder.Reminders
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val THIS_YEAR = DateTimeFormatter.ofPattern("EEE d MMM")
private val OTHER_YEAR = DateTimeFormatter.ofPattern("EEE d MMM yyyy")
private val TIME_24 = DateTimeFormatter.ofPattern("HH:mm")
private val TIME_12 = DateTimeFormatter.ofPattern("h:mm a")

/** A reminder's time as the phone shows clock times: "09:00" or "9:00 AM". */
@Composable
fun reminderClock(at: Long): String {
    val format = if (DateFormat.is24HourFormat(LocalContext.current)) TIME_24 else TIME_12
    return Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalTime().format(format)
}

/** "Today, 18:00", "Tomorrow, 09:00", "Wed 23 Dec, 09:00" or "Sun 3 Jan 2027, 09:00". */
@Composable
fun reminderText(at: Long, now: Long): String {
    val day = when (val label = reminderDay(at, now)) {
        ReminderDay.Today -> stringResource(R.string.today)
        ReminderDay.Tomorrow -> stringResource(R.string.tomorrow)
        is ReminderDay.ThisYear -> label.date.format(THIS_YEAR)
        is ReminderDay.OtherYear -> label.date.format(OTHER_YEAR)
    }
    return stringResource(R.string.reminder_day_time, day, reminderClock(at))
}

/** "Every week", or "Doesn't repeat" for null. */
@Composable
fun repeatText(unit: RepeatUnit?): String = stringResource(
    when (unit) {
        null -> R.string.repeat_never
        RepeatUnit.DAY -> R.string.repeat_day
        RepeatUnit.WEEKDAY -> R.string.repeat_weekday
        RepeatUnit.WEEK -> R.string.repeat_week
        RepeatUnit.MONTH -> R.string.repeat_month
        RepeatUnit.YEAR -> R.string.repeat_year
    },
)

/** [text], such as "Tomorrow, 09:00", with how the reminder repeats after it, if it does. */
@Composable
fun withRepeat(text: String, unit: RepeatUnit?): String =
    if (unit == null) text else stringResource(R.string.reminder_repeats, text, repeatText(unit))

/** The note's reminder under its title: tap it to change it, × to remove it. */
@Composable
fun ReminderChip(at: Long, repeat: RepeatUnit?, onChange: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val text = withRepeat(reminderText(at, System.currentTimeMillis()), repeat)
    val changeLabel = stringResource(R.string.change_reminder)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(min = 40.dp)
                    .clickable(onClickLabel = changeLabel, role = Role.Button, onClick = onChange)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Outlined.Alarm,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    stringResource(R.string.reminder_named, text),
                    // On a narrow phone a long one goes on over two lines, and × stays in sight.
                    modifier = Modifier.weight(1f, fill = false).padding(vertical = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.remove_reminder),
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Remind me: later today, tomorrow morning, next week, or a date and time you pick, once or repeating. [onRepeat] changes
 * how it repeats: at once when there is a reminder, else for the time picked next. With a reminder set, it can be
 * removed here too. Says plainly when reminders can't show, or may come late, with a way to change that.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderSheet(
    current: Long?,
    repeat: RepeatUnit?,
    onPick: (Long) -> Unit,
    onRepeat: (RepeatUnit?) -> Unit,
    onPickDate: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    // Coming back from Android's settings, check again.
    var checks by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { checks++ }
    val canNotify = remember(checks) { Reminders.canNotify(context) }
    val onTime = remember(checks) { Reminders.onTime(context) }
    val now = remember { System.currentTimeMillis() }
    val choices = remember(now) { ReminderTimes.choices(now) }
    var choosingRepeat by rememberSaveable { mutableStateOf(false) }
    if (choosingRepeat) {
        RepeatDialog(
            current = repeat,
            onPick = {
                choosingRepeat = false
                onRepeat(it)
            },
            onDismiss = { choosingRepeat = false },
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.remind_me),
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (current != null) {
                Text(
                    stringResource(R.string.reminder_named, withRepeat(reminderText(current, now), repeat)),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            choices.forEach { choice ->
                val (icon, label) = when (choice.kind) {
                    QuickReminder.LATER_TODAY -> Icons.Outlined.Today to R.string.remind_later_today
                    QuickReminder.TOMORROW -> Icons.Outlined.WbSunny to R.string.remind_tomorrow
                    QuickReminder.NEXT_WEEK -> Icons.Outlined.DateRange to R.string.remind_next_week
                }
                val detail = when (choice.kind) {
                    QuickReminder.NEXT_WEEK -> reminderText(choice.at, now)
                    else -> reminderClock(choice.at)
                }
                SheetRow(icon, stringResource(label), detail) { onPick(choice.at) }
            }
            SheetRow(Icons.Outlined.EditCalendar, stringResource(R.string.remind_pick), null, onPickDate)
            SheetRow(Icons.Outlined.Repeat, stringResource(R.string.repeat), repeatText(repeat)) { choosingRepeat = true }
            if (current != null) {
                HorizontalDivider()
                SheetRow(Icons.Outlined.NotificationsOff, stringResource(R.string.remove_reminder), null, onRemove)
            }
            when {
                !canNotify -> SheetNotice(
                    stringResource(R.string.notifications_off_short),
                    stringResource(R.string.open_settings),
                ) { Reminders.openNotificationSettings(context) }
                !onTime -> SheetNotice(
                    stringResource(R.string.reminders_late),
                    stringResource(R.string.reminders_allow_on_time),
                ) { Reminders.openOnTimeSettings(context) }
            }
        }
    }
}

/** How the reminder repeats. */
@Composable
private fun RepeatDialog(current: RepeatUnit?, onPick: (RepeatUnit?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.repeat)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                (listOf(null) + RepeatUnit.entries).forEach { unit ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = unit == current, role = Role.RadioButton) { onPick(unit) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        RadioButton(selected = unit == current, onClick = null)
                        Text(repeatText(unit), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SheetRow(icon: ImageVector, label: String, detail: String?, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SheetNotice(text: String, action: String, onAction: () -> Unit) {
    Column(Modifier.padding(start = 24.dp, end = 16.dp, top = 8.dp)) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = onAction, modifier = Modifier.padding(start = 0.dp)) { Text(action) }
    }
}

/**
 * Picks a date, then a time, for a reminder: first the calendar (from today on), then the clock. A time that has
 * already passed can't be set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderPicker(current: Long?, onSet: (Long) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val zone = remember { ZoneId.systemDefault() }
    val start = remember { ReminderTimes.suggested(current, System.currentTimeMillis(), zone) }
    // The day picked so far, and whether the clock is showing; both kept when the phone turns.
    var day by rememberSaveable { mutableLongStateOf(start.toLocalDate().toEpochDay()) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }

    if (!pickingTime) {
        val today = remember { LocalDate.now(zone) }
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = LocalDate.ofEpochDay(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = remember(today) {
                object : SelectableDates {
                    // The calendar works in UTC days.
                    override fun isSelectableDate(utcTimeMillis: Long) =
                        !Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate().isBefore(today)

                    override fun isSelectableYear(year: Int) = year >= today.year
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = dateState.selectedDateMillis ?: return@TextButton
                        day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        pickingTime = true
                    },
                    enabled = dateState.selectedDateMillis != null,
                ) { Text(stringResource(R.string.reminder_next)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
        ) {
            DatePicker(
                state = dateState,
                title = {
                    Text(
                        stringResource(R.string.reminder_pick_date),
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp),
                    )
                },
            )
        }
        return
    }

    val timeState = rememberTimePickerState(
        initialHour = start.hour,
        initialMinute = start.minute,
        is24Hour = DateFormat.is24HourFormat(context),
    )
    val at = ReminderTimes.at(LocalDate.ofEpochDay(day), LocalTime.of(timeState.hour, timeState.minute), zone)
    val inPast = at <= System.currentTimeMillis()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reminder_pick_time)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // The round clock needs room; on a phone turned sideways the typed-in time fits better.
                val tall = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.height.toDp() } >= 560.dp
                if (tall) TimePicker(timeState) else TimeInput(timeState)
                if (inPast) {
                    Text(
                        stringResource(R.string.reminder_in_past),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSet(at) }, enabled = !inPast) { Text(stringResource(R.string.reminder_set)) }
        },
        dismissButton = { TextButton(onClick = { pickingTime = false }) { Text(stringResource(R.string.back)) } },
    )
}

/** Said when a reminder was set but notifications are off, so it can't show. */
@Composable
fun NotificationsOffDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.notifications_off_title)) },
        text = { Text(stringResource(R.string.notifications_off_body)) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                Reminders.openNotificationSettings(context)
            }) { Text(stringResource(R.string.open_settings)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.not_now)) } },
    )
}
