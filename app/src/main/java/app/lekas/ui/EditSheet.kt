package app.lekas.ui

import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.Repeat
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.Strings
import app.lekas.ui.theme.Lekas
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.temporal.TemporalAdjusters
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

@Composable
fun EditSheet(
    task: Task,
    today: LocalDate,
    defaultRemind: Int?,
    onSave: (Task) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    var title by remember(task.id) { mutableStateOf(task.title) }
    var date by remember(task.id) { mutableStateOf(task.date) }
    var time by remember(task.id) { mutableStateOf(task.time) }
    var repeat by remember(task.id) { mutableStateOf(task.repeat) }
    var remind by remember(task.id) { mutableStateOf(task.remindMinutes) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch { sheetState.hide() }.invokeOnCompletion { then() }
    }

    fun build(): Task {
        val d = date ?: if (time != null || repeat != null) today else null
        val r = repeat?.let { if (it is Repeat.Weekly && d != null) Repeat.Weekly(d.dayOfWeek) else it }
        return task.copy(title = title.trim().ifEmpty { task.title }, date = d, time = time, repeat = r, remindMinutes = if (time != null) remind else null)
    }

    ModalBottomSheet(
        // Ditutup dengan geser/ketuk luar: simpan otomatis kalau ada perubahan.
        onDismissRequest = { build().let { if (it != task) onSave(it) else onDismiss() } },
        sheetState = sheetState,
        containerColor = c.sheet,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.line) },
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            BasicTextField(
                value = title,
                onValueChange = { title = it },
                textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Medium, color = c.ink),
                cursorBrush = SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
            FlowRow(
                Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    today to stringResource(R.string.rel_today),
                    today.plusDays(1) to stringResource(R.string.rel_tomorrow),
                    nextMonday to stringResource(R.string.next_week),
                ).forEach { (d, label) ->
                    val on = date == d
                    Chip(null, label, if (on) c.bg else c.ink2, if (on) c.accent else Color.Transparent) { date = d }
                }
            }
            FieldRow(Icons.Outlined.CalendarToday, stringResource(R.string.field_date), date?.let { Format.dateLabel(it, null, today) } ?: stringResource(R.string.no_date)) { pickDate = true }
            FieldRow(Icons.Outlined.Schedule, stringResource(R.string.field_time), time?.let(Format::hm) ?: stringResource(R.string.no_time)) { pickTime = true }

            val weekly = Repeat.Weekly((date ?: today).dayOfWeek)
            val monthly = Repeat.Monthly((date ?: today).dayOfMonth)
            ChoiceRow(
                Icons.Rounded.Repeat, stringResource(R.string.field_repeat),
                value = repeat?.let {
                    when (it) {
                        is Repeat.Weekly -> weekly
                        is Repeat.Monthly -> monthly
                        else -> it
                    }
                },
                options = listOf(null, Repeat.Daily, Repeat.Weekdays, weekly, monthly),
                labelOf = { Format.repeatLabel(it) },
            ) { repeat = it; if (it != null && date == null) date = today }

            ChoiceRow(
                Icons.Outlined.NotificationsNone, stringResource(R.string.field_reminder),
                value = if (time == null) null else remind,
                options = Format.REMIND_OPTIONS,
                labelOf = { if (time == null) Strings.get(R.string.set_time_first) else Format.remindLabel(it) },
                enabled = time != null,
            ) { remind = it }

            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { close(onDelete) }) { Text(stringResource(R.string.delete), color = c.over) }
                if (date != null || time != null) TextButton(onClick = { date = null; time = null; repeat = null }) {
                    Text(stringResource(R.string.no_date), color = c.ink2)
                }
                Spacer(Modifier.weight(1f))
                PrimaryButton(stringResource(R.string.save), enabled = title.isNotBlank()) {
                    val updated = build()
                    close { onSave(updated) }
                }
            }
        }
    }

    if (pickDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel), color = c.ink2) } },
        ) { DatePicker(state) }
    }

    if (pickTime) {
        val initial = time ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    if (time == null && remind == null) remind = defaultRemind
                    time = LocalTime.of(state.hour, state.minute)
                    if (date == null) date = today
                    pickTime = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (time != null) TextButton(onClick = { time = null; pickTime = false }) { Text(stringResource(R.string.no_time), color = c.ink2) }
                    TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel), color = c.ink2) }
                }
            },
            text = { TimePicker(state) },
        )
    }
}
