package app.lekas.ui

import app.lekas.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.RecurrenceScope
import app.lekas.data.Repeat
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.Strings
import app.lekas.ui.theme.Lekas
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.TextStyle as JavaTextStyle
import java.time.temporal.TemporalAdjusters

@Composable
fun EditSheet(
    task: Task,
    today: LocalDate,
    defaultRemind: Int?,
    occurrenceDate: LocalDate? = null,
    onSave: (Task, RecurrenceScope) -> Unit,
    onDelete: (RecurrenceScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    val initialDate = occurrenceDate ?: task.date
    val initialDisplayed = remember(task.id, initialDate) { task.copy(date = initialDate) }
    val isRecurringOriginal = task.repeat != null
    val isPrimaryOccurrence = initialDate == task.date

    var title by remember(task.id, initialDate) { mutableStateOf(task.title) }
    var description by remember(task.id, initialDate) { mutableStateOf(task.description) }
    var date by remember(task.id, initialDate) { mutableStateOf(initialDate) }
    var time by remember(task.id, initialDate) { mutableStateOf(task.time) }
    var deadlineDate by remember(task.id, initialDate) { mutableStateOf(task.deadlineDate) }
    var deadlineTime by remember(task.id, initialDate) { mutableStateOf(task.deadlineTime) }
    var repeat by remember(task.id, initialDate) { mutableStateOf(task.repeat) }
    var repeatUntil by remember(task.id, initialDate) { mutableStateOf(task.repeatUntil) }
    var remind by remember(task.id, initialDate) { mutableStateOf(task.remindMinutes) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDeadlineDate by remember { mutableStateOf(false) }
    var pickDeadlineTime by remember { mutableStateOf(false) }
    var pickUntil by remember { mutableStateOf(false) }
    var pickDayOfMonth by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<Task?>(null) }
    var pendingDelete by remember { mutableStateOf(false) }
    var sheetDismissedForPrompt by remember { mutableStateOf(false) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var closing by remember { mutableStateOf(false) }
    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        if (sheetDismissedForPrompt) then()
        else scope.launch { sheetState.hide() }.invokeOnCompletion { then() }
    }

    fun build(): Task {
        val d = date ?: if (time != null || repeat != null) today else null
        val until = if (repeat != null) repeatUntil else null
        val dlDate = if (repeat == null) deadlineDate else null
        val dlTime = if (dlDate != null) deadlineTime else null
        return task.copy(
            title = title.trim().ifEmpty { task.title },
            description = description.trim(),
            date = d,
            time = time,
            deadlineDate = dlDate,
            deadlineTime = dlTime,
            repeat = repeat,
            repeatUntil = until,
            remindMinutes = if (time != null) remind else null,
        )
    }

    fun needsSaveScope(updated: Task): Boolean =
        isRecurringOriginal && !(isPrimaryOccurrence && updated.repeat == null)

    if (!sheetDismissedForPrompt) {
        LekasModalSheet(
            // Ditutup dengan geser/ketuk luar: simpan otomatis kalau ada perubahan.
            onDismissRequest = {
                val updated = build()
                when {
                    updated == initialDisplayed -> onDismiss()
                    needsSaveScope(updated) -> {
                        sheetDismissedForPrompt = true
                        pendingSave = updated
                    }
                    else -> onSave(updated, RecurrenceScope.THIS_AND_FOLLOWING)
                }
            },
            sheetState = sheetState,
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Medium, color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                    decorationBox = { inner ->
                        Box {
                            if (title.isEmpty()) Text(
                                stringResource(R.string.field_title),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.muted,
                            )
                            inner()
                        }
                    },
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.Notes,
                        contentDescription = null,
                        tint = if (description.isBlank()) c.muted else c.ink2,
                        modifier = Modifier.padding(top = 2.dp).size(16.dp),
                    )
                    BasicTextField(
                        value = description,
                        onValueChange = { description = it },
                        maxLines = 6,
                        textStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = c.ink2),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            Box {
                                if (description.isEmpty()) Text(
                                    stringResource(R.string.desc_placeholder),
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = c.muted,
                                )
                                inner()
                            }
                        },
                    )
                }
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

                if (repeat == null) {
                    FieldRow(
                        Icons.Outlined.Flag,
                        stringResource(R.string.field_deadline),
                        deadlineDate?.let { Format.dateLabel(it, null, today) } ?: stringResource(R.string.no_deadline),
                    ) { pickDeadlineDate = true }
                    if (deadlineDate != null) {
                        FieldRow(
                            Icons.Outlined.Schedule,
                            stringResource(R.string.field_deadline_time),
                            deadlineTime?.let(Format::hm) ?: stringResource(R.string.no_time),
                        ) { pickDeadlineTime = true }
                    }
                }

                val currentWeekly = (repeat as? Repeat.Weekly) ?: Repeat.Weekly((date ?: today).dayOfWeek)
                val currentMonthly = (repeat as? Repeat.Monthly)?.let { Repeat.Monthly(it.dayOfMonth ?: (date ?: today).dayOfMonth) }
                    ?: Repeat.Monthly((date ?: today).dayOfMonth)
                ChoiceRow(
                    Icons.Rounded.Repeat, stringResource(R.string.field_repeat),
                    value = repeat?.let {
                        when (it) {
                            is Repeat.Weekly -> currentWeekly
                            is Repeat.Monthly -> currentMonthly
                            else -> it
                        }
                    },
                    options = listOf(null, Repeat.Daily, Repeat.Weekdays, currentWeekly, currentMonthly),
                    labelOf = { Format.repeatLabel(it) },
                ) { picked ->
                    repeat = picked
                    if (picked != null) {
                        if (date == null) date = today
                        deadlineDate = null
                        deadlineTime = null
                    } else {
                        repeatUntil = null
                    }
                }

                // Pemilih hari untuk mingguan (bisa pilih 1 atau lebih hari, misal Selasa & Kamis).
                (repeat as? Repeat.Weekly)?.let { weekly ->
                    WeekdayPickerRow(weekly.days) { nextDays ->
                        repeat = Repeat.Weekly(nextDays)
                    }
                }

                // Pemilih tanggal untuk bulanan (1..31).
                (repeat as? Repeat.Monthly)?.let { monthly ->
                    val dom = monthly.dayOfMonth ?: (date ?: today).dayOfMonth
                    FieldRow(
                        null,
                        stringResource(R.string.repeat_day_of_month),
                        stringResource(R.string.repeat_day_of_month_val, dom),
                    ) { pickDayOfMonth = true }
                }

                if (repeat != null) {
                    FieldRow(
                        Icons.Outlined.EventBusy,
                        stringResource(R.string.field_repeat_until),
                        repeatUntil?.let { Format.shortDate(it, today) } ?: stringResource(R.string.repeat_never),
                    ) { pickUntil = true }
                }

                ChoiceRow(
                    Icons.Outlined.NotificationsNone, stringResource(R.string.field_reminder),
                    value = if (time == null) null else remind,
                    options = Format.REMIND_OPTIONS,
                    labelOf = { if (time == null) Strings.get(R.string.set_time_first) else Format.remindLabel(it) },
                    enabled = time != null,
                ) { remind = it }

                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        if (isRecurringOriginal) pendingDelete = true
                        else close { onDelete(RecurrenceScope.THIS_AND_FOLLOWING) }
                    }) { Text(stringResource(R.string.delete), color = c.over) }
                    if (date != null || time != null) TextButton(onClick = { date = null; time = null; repeat = null; repeatUntil = null }) {
                        Text(stringResource(R.string.no_date), color = c.ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    PrimaryButton(stringResource(R.string.save), enabled = title.isNotBlank()) {
                        val updated = build()
                        if (updated == initialDisplayed) close(onDismiss)
                        else if (needsSaveScope(updated)) pendingSave = updated
                        else close { onSave(updated, RecurrenceScope.THIS_AND_FOLLOWING) }
                    }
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
            modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
            colors = DatePickerDefaults.colors(containerColor = c.sheet),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDate = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel), color = c.ink2) } },
        ) {
            DialogDimEffect()
            DatePicker(state)
        }
    }

    if (pickDeadlineDate) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (deadlineDate ?: date ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDeadlineDate = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
            colors = DatePickerDefaults.colors(containerColor = c.sheet),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { deadlineDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickDeadlineDate = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (deadlineDate != null) {
                        TextButton(onClick = { deadlineDate = null; deadlineTime = null; pickDeadlineDate = false }) {
                            Text(stringResource(R.string.no_deadline), color = c.ink2)
                        }
                    }
                    TextButton(onClick = { pickDeadlineDate = false }) { Text(stringResource(R.string.cancel), color = c.ink2) }
                }
            },
        ) {
            DialogDimEffect()
            DatePicker(state)
        }
    }

    if (pickDeadlineTime) {
        val initial = deadlineTime ?: LocalTime.of(17, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickDeadlineTime = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    deadlineTime = LocalTime.of(state.hour, state.minute)
                    if (deadlineDate == null) deadlineDate = date ?: today
                    pickDeadlineTime = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (deadlineTime != null) TextButton(onClick = { deadlineTime = null; pickDeadlineTime = false }) {
                        Text(stringResource(R.string.no_time), color = c.ink2)
                    }
                    TextButton(onClick = { pickDeadlineTime = false }) { Text(stringResource(R.string.cancel), color = c.ink2) }
                }
            },
            text = {
                DialogDimEffect()
                TimePicker(state)
            },
        )
    }

    if (pickUntil) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (repeatUntil ?: (date ?: today).plusMonths(1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickUntil = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
            colors = DatePickerDefaults.colors(containerColor = c.sheet),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { repeatUntil = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    pickUntil = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (repeatUntil != null) {
                        TextButton(onClick = { repeatUntil = null; pickUntil = false }) {
                            Text(stringResource(R.string.repeat_never), color = c.ink2)
                        }
                    }
                    TextButton(onClick = { pickUntil = false }) { Text(stringResource(R.string.cancel), color = c.ink2) }
                }
            },
        ) {
            DialogDimEffect()
            DatePicker(state)
        }
    }

    if (pickDayOfMonth) {
        val current = (repeat as? Repeat.Monthly)?.dayOfMonth ?: (date ?: today).dayOfMonth
        DayOfMonthDialog(
            selected = current,
            onPick = { d ->
                repeat = Repeat.Monthly(d)
                pickDayOfMonth = false
            },
            onDismiss = { pickDayOfMonth = false },
        )
    }

    if (pickTime) {
        val initial = time ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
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
            text = {
                DialogDimEffect()
                TimePicker(state)
            },
        )
    }

    pendingSave?.let { updated ->
        RecurrenceScopeDialog(
            title = stringResource(R.string.scope_edit_title),
            onPick = { chosenScope ->
                pendingSave = null
                close { onSave(updated, chosenScope) }
            },
            onDismiss = {
                pendingSave = null
                if (sheetDismissedForPrompt) onDismiss()
            },
        )
    }

    if (pendingDelete) {
        RecurrenceScopeDialog(
            title = stringResource(R.string.scope_delete_title),
            onPick = { chosenScope ->
                pendingDelete = false
                close { onDelete(chosenScope) }
            },
            onDismiss = { pendingDelete = false },
        )
    }
}

@Composable
private fun WeekdayPickerRow(selected: Set<DayOfWeek>, onChange: (Set<DayOfWeek>) -> Unit) {
    val c = Lekas.colors
    Column {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DayOfWeek.entries.forEach { d ->
                val on = d in selected
                val label = d.getDisplayName(JavaTextStyle.NARROW, Strings.locale)
                val fullName = d.getDisplayName(JavaTextStyle.FULL, Strings.locale)
                Box(
                    Modifier.size(34.dp)
                        .clip(CircleShape)
                        .background(if (on) c.accent else Color.Transparent)
                        .then(if (!on) Modifier.border(1.dp, c.line, CircleShape) else Modifier)
                        .semantics(mergeDescendants = true) {
                            contentDescription = fullName
                            this.selected = on
                        }
                        .clickable {
                            val next = if (on) selected - d else selected + d
                            if (next.isNotEmpty()) onChange(next)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) c.bg else c.ink2,
                    )
                }
            }
        }
        HorizontalDivider(color = c.line)
    }
}

@Composable
private fun DayOfMonthDialog(selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val c = Lekas.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
        containerColor = c.sheet,
        title = {
            DialogDimEffect()
            Text(stringResource(R.string.repeat_pick_day_title), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (1..31).chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        week.forEach { day ->
                            val on = day == selected
                            Box(
                                Modifier.weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (on) c.accent else Color.Transparent)
                                    .clickable { onPick(day) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    day.toString(),
                                    fontSize = 13.sp,
                                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (on) c.bg else c.ink,
                                )
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                Text(
                    stringResource(R.string.repeat_pick_day_hint),
                    fontSize = 12.sp,
                    color = c.muted,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.ink2) } },
    )
}
