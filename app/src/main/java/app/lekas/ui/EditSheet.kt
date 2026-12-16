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
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.RecurrenceScope
import app.lekas.data.Repeat
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.QuickParser
import app.lekas.domain.Strings
import app.lekas.ui.theme.Lekas
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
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

    val parsedNow = remember(task.id, initialDate) { LocalDateTime.now() }
    var titleValue by remember(task.id, initialDate) { mutableStateOf(TextFieldValue(task.title)) }
    // Abaikan kata kunci yang sudah ada di judul awal agar tidak menimpa jadwal lama secara tak sengaja.
    var ignored by remember(task.id, initialDate) {
        mutableStateOf(QuickParser.parse(task.title, parsedNow, baseDate = initialDate, inferDate = false).ranges)
    }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var description by remember(task.id, initialDate) { mutableStateOf(task.description) }
    var date by remember(task.id, initialDate) { mutableStateOf(initialDate) }
    var time by remember(task.id, initialDate) { mutableStateOf(task.time) }
    var deadlineDate by remember(task.id, initialDate) { mutableStateOf(task.deadlineDate) }
    var deadlineTime by remember(task.id, initialDate) { mutableStateOf(task.deadlineTime) }
    var repeat by remember(task.id, initialDate) { mutableStateOf(task.repeat) }
    var repeatUntil by remember(task.id, initialDate) { mutableStateOf(task.repeatUntil) }
    var remind by remember(task.id, initialDate) { mutableStateOf(task.remindMinutes) }
    var remindTouched by remember(task.id, initialDate) { mutableStateOf(false) }
    var ignoreParsedDate by remember(task.id, initialDate) { mutableStateOf(false) }
    var ignoreParsedTime by remember(task.id, initialDate) { mutableStateOf(false) }
    var ignoreParsedDeadlineDate by remember(task.id, initialDate) { mutableStateOf(false) }
    var ignoreParsedDeadlineTime by remember(task.id, initialDate) { mutableStateOf(false) }
    var ignoreParsedRepeat by remember(task.id, initialDate) { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDeadlineDate by remember { mutableStateOf(false) }
    var pickDeadlineTime by remember { mutableStateOf(false) }
    var pickUntil by remember { mutableStateOf(false) }
    var pickDayOfMonth by remember { mutableStateOf(false) }
    var pendingSave by remember { mutableStateOf<Task?>(null) }
    var pendingDelete by remember { mutableStateOf(false) }
    var sheetDismissedForPrompt by remember { mutableStateOf(false) }

    val parsed = remember(titleValue.text, ignored, date) {
        QuickParser.parse(titleValue.text, LocalDateTime.now(), ignored, baseDate = date, inferDate = false)
    }
    val currentRanges by rememberUpdatedState(parsed.ranges)
    fun dismissRange(r: IntRange) {
        if (r !in ignored) ignored = ignored + listOf(r)
    }
    LaunchedEffect(parsed.date) { ignoreParsedDate = false }
    LaunchedEffect(parsed.time) { ignoreParsedTime = false }
    LaunchedEffect(parsed.deadlineDate) { ignoreParsedDeadlineDate = false }
    LaunchedEffect(parsed.deadlineTime) { ignoreParsedDeadlineTime = false }
    LaunchedEffect(parsed.repeat) { ignoreParsedRepeat = false }

    val effectiveRepeat = if (!ignoreParsedRepeat && parsed.repeat != null) parsed.repeat else repeat
    val effectiveDeadlineDate = if (effectiveRepeat != null) null else if (!ignoreParsedDeadlineDate && parsed.deadlineDate != null) parsed.deadlineDate else deadlineDate
    val effectiveDeadlineTime = if (effectiveDeadlineDate == null) null else if (!ignoreParsedDeadlineTime && parsed.deadlineTime != null) parsed.deadlineTime else deadlineTime
    val effectiveDate = if (!ignoreParsedDate && parsed.date != null) parsed.date else date
    val effectiveTime = if (!ignoreParsedTime && parsed.time != null) parsed.time else time
    val shownDate = effectiveDate ?: if (effectiveTime != null || effectiveRepeat != null) today else null
    val effectiveRemind = if (effectiveTime != null && time == null && remind == null && !remindTouched) defaultRemind else remind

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
        val finalTitle = parsed.title.trim().ifEmpty { task.title }
        val until = if (effectiveRepeat != null) repeatUntil else null
        val dlDate = if (effectiveRepeat == null) effectiveDeadlineDate else null
        val dlTime = if (dlDate != null) effectiveDeadlineTime else null
        return task.copy(
            title = finalTitle,
            description = description.trim(),
            date = shownDate,
            time = effectiveTime,
            deadlineDate = dlDate,
            deadlineTime = dlTime,
            repeat = effectiveRepeat,
            repeatUntil = until,
            remindMinutes = if (effectiveTime != null) effectiveRemind else null,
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
                    value = titleValue,
                    onValueChange = { next ->
                        if (next.text != titleValue.text) {
                            val dismissed = if (titleValue.selection.collapsed && next.selection.collapsed) {
                                QuickParser.backspaceDismissRange(
                                    titleValue.text, titleValue.selection.start,
                                    next.text, next.selection.start,
                                    parsed.ranges,
                                )
                            } else null
                            if (dismissed != null) {
                                dismissRange(dismissed)
                                titleValue = titleValue.copy(composition = null)
                            } else {
                                ignored = QuickParser.adjustIgnored(titleValue.text, next.text, ignored)
                                titleValue = next
                            }
                        } else {
                            if (next.selection.collapsed && next.selection != titleValue.selection) {
                                val pos = next.selection.start
                                val hit = parsed.ranges.firstOrNull { r ->
                                    pos in r.first..r.last || (pos == r.last + 1 && titleValue.selection.start !in r.first..(r.last + 1))
                                }
                                if (hit != null) dismissRange(hit)
                            }
                            titleValue = next
                        }
                    },
                    onTextLayout = { textLayout = it },
                    textStyle = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Medium, color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    visualTransformation = Highlight(parsed.ranges, c.bg, c.accent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                val downPos = down.position
                                var moved = false
                                var upPos = downPos
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if ((change.position - downPos).getDistance() > viewConfiguration.touchSlop) moved = true
                                    if (!change.pressed) {
                                        upPos = change.position
                                        break
                                    }
                                }
                                val layout = textLayout
                                if (!moved && layout != null) {
                                    val offset = layout.getOffsetForPosition(upPos)
                                    val hit = currentRanges.firstOrNull { r ->
                                        offset in r.first..r.last &&
                                            r.last < layout.layoutInput.text.length &&
                                            layout.getBoundingBox(offset).contains(upPos)
                                    }
                                    if (hit != null) dismissRange(hit)
                                }
                            }
                        },
                    decorationBox = { inner ->
                        Box {
                            if (titleValue.text.isEmpty()) Text(
                                stringResource(R.string.field_title),
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Medium,
                                color = c.muted,
                            )
                            inner()
                        }
                    },
                )
                // Pratinjau hasil parsing tepat di bawah judul agar tetap terlihat saat keyboard terbuka.
                val parsedDateActive = !ignoreParsedDate && parsed.date != null
                val parsedTimeActive = !ignoreParsedTime && parsed.time != null
                val parsedDeadlineActive = effectiveRepeat == null && (
                    (!ignoreParsedDeadlineDate && parsed.deadlineDate != null) ||
                        (!ignoreParsedDeadlineTime && parsed.deadlineTime != null)
                    )
                val parsedRepeatActive = !ignoreParsedRepeat && parsed.repeat != null
                if (parsedDateActive || parsedTimeActive || parsedDeadlineActive || parsedRepeatActive) {
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (parsedDateActive) {
                            Chip(Icons.Outlined.CalendarToday, Format.dateLabel(parsed.date!!, null, today), c.bg, c.accent) { pickDate = true }
                        }
                        if (parsedTimeActive) {
                            Chip(Icons.Outlined.Schedule, Format.hm(parsed.time!!), c.bg, c.accent) { pickTime = true }
                        }
                        if (parsedDeadlineActive && effectiveDeadlineDate != null) {
                            val pastDl = shownDate != null && (shownDate > effectiveDeadlineDate || (shownDate == effectiveDeadlineDate && effectiveTime != null && effectiveDeadlineTime != null && effectiveTime > effectiveDeadlineTime))
                            Chip(
                                Icons.Outlined.Flag,
                                Format.dateLabel(effectiveDeadlineDate, effectiveDeadlineTime, today),
                                c.bg,
                                if (pastDl) c.over else c.accent,
                            ) { pickDeadlineDate = true }
                        }
                        if (parsedRepeatActive) {
                            Chip(Icons.Rounded.Repeat, Format.repeatLabel(parsed.repeat), c.bg, c.accent)
                        }
                    }
                }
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
                        val on = shownDate == d
                        Chip(null, label, if (on) c.bg else c.ink2, if (on) c.accent else Color.Transparent) {
                            date = d
                            ignoreParsedDate = true
                        }
                    }
                }
                FieldRow(Icons.Outlined.CalendarToday, stringResource(R.string.field_date), shownDate?.let { Format.dateLabel(it, null, today) } ?: stringResource(R.string.no_date)) { pickDate = true }
                FieldRow(Icons.Outlined.Schedule, stringResource(R.string.field_time), effectiveTime?.let(Format::hm) ?: stringResource(R.string.no_time)) { pickTime = true }

                if (effectiveRepeat == null) {
                    FieldRow(
                        Icons.Outlined.Flag,
                        stringResource(R.string.field_deadline),
                        effectiveDeadlineDate?.let { Format.dateLabel(it, null, today) } ?: stringResource(R.string.no_deadline),
                    ) { pickDeadlineDate = true }
                    if (effectiveDeadlineDate != null) {
                        FieldRow(
                            Icons.Outlined.Schedule,
                            stringResource(R.string.field_deadline_time),
                            effectiveDeadlineTime?.let(Format::hm) ?: stringResource(R.string.no_time),
                        ) { pickDeadlineTime = true }
                    }
                }

                val currentWeekly = (effectiveRepeat as? Repeat.Weekly) ?: Repeat.Weekly((shownDate ?: today).dayOfWeek)
                val currentMonthly = (effectiveRepeat as? Repeat.Monthly)?.let { Repeat.Monthly(it.dayOfMonth ?: (shownDate ?: today).dayOfMonth) }
                    ?: Repeat.Monthly((shownDate ?: today).dayOfMonth)
                ChoiceRow(
                    Icons.Rounded.Repeat, stringResource(R.string.field_repeat),
                    value = effectiveRepeat?.let {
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
                    ignoreParsedRepeat = true
                    if (picked != null) {
                        if (shownDate == null) {
                            date = today
                            ignoreParsedDate = true
                        }
                        deadlineDate = null
                        deadlineTime = null
                        ignoreParsedDeadlineDate = true
                        ignoreParsedDeadlineTime = true
                    } else {
                        repeatUntil = null
                    }
                }

                // Pemilih hari untuk mingguan (bisa pilih 1 atau lebih hari, misal Selasa & Kamis).
                (effectiveRepeat as? Repeat.Weekly)?.let { weekly ->
                    WeekdayPickerRow(weekly.days) { nextDays ->
                        repeat = Repeat.Weekly(nextDays)
                        ignoreParsedRepeat = true
                    }
                }

                // Pemilih tanggal untuk bulanan (1..31).
                (effectiveRepeat as? Repeat.Monthly)?.let { monthly ->
                    val dom = monthly.dayOfMonth ?: (shownDate ?: today).dayOfMonth
                    FieldRow(
                        null,
                        stringResource(R.string.repeat_day_of_month),
                        stringResource(R.string.repeat_day_of_month_val, dom),
                    ) { pickDayOfMonth = true }
                }

                if (effectiveRepeat != null) {
                    FieldRow(
                        Icons.Outlined.EventBusy,
                        stringResource(R.string.field_repeat_until),
                        repeatUntil?.let { Format.shortDate(it, today) } ?: stringResource(R.string.repeat_never),
                    ) { pickUntil = true }
                }

                ChoiceRow(
                    Icons.Outlined.NotificationsNone, stringResource(R.string.field_reminder),
                    value = if (effectiveTime == null) null else effectiveRemind,
                    options = Format.REMIND_OPTIONS,
                    labelOf = { if (effectiveTime == null) Strings.get(R.string.set_time_first) else Format.remindLabel(it) },
                    enabled = effectiveTime != null,
                ) {
                    remind = it
                    remindTouched = true
                }

                Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = {
                        if (isRecurringOriginal) pendingDelete = true
                        else close { onDelete(RecurrenceScope.THIS_AND_FOLLOWING) }
                    }) { Text(stringResource(R.string.delete), color = c.over) }
                    if (shownDate != null || effectiveTime != null) TextButton(onClick = {
                        date = null
                        time = null
                        repeat = null
                        repeatUntil = null
                        ignoreParsedDate = true
                        ignoreParsedTime = true
                        ignoreParsedRepeat = true
                    }) {
                        Text(stringResource(R.string.no_date), color = c.ink2)
                    }
                    Spacer(Modifier.weight(1f))
                    PrimaryButton(stringResource(R.string.save), enabled = parsed.title.isNotBlank()) {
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
            initialSelectedDateMillis = (shownDate ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
            colors = DatePickerDefaults.colors(containerColor = c.sheet),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        ignoreParsedDate = true
                    }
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
            initialSelectedDateMillis = (effectiveDeadlineDate ?: shownDate ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { pickDeadlineDate = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
            colors = DatePickerDefaults.colors(containerColor = c.sheet),
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        deadlineDate = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
                        ignoreParsedDeadlineDate = true
                    }
                    pickDeadlineDate = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (effectiveDeadlineDate != null) {
                        TextButton(onClick = {
                            deadlineDate = null
                            deadlineTime = null
                            ignoreParsedDeadlineDate = true
                            ignoreParsedDeadlineTime = true
                            pickDeadlineDate = false
                        }) {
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
        val initial = effectiveDeadlineTime ?: LocalTime.of(17, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickDeadlineTime = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    deadlineTime = LocalTime.of(state.hour, state.minute)
                    ignoreParsedDeadlineTime = true
                    if (effectiveDeadlineDate == null) {
                        deadlineDate = shownDate ?: today
                        ignoreParsedDeadlineDate = true
                    }
                    pickDeadlineTime = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (effectiveDeadlineTime != null) TextButton(onClick = {
                        deadlineTime = null
                        ignoreParsedDeadlineTime = true
                        pickDeadlineTime = false
                    }) {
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
            initialSelectedDateMillis = (repeatUntil ?: (shownDate ?: today).plusMonths(1)).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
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
        val current = (effectiveRepeat as? Repeat.Monthly)?.dayOfMonth ?: (shownDate ?: today).dayOfMonth
        DayOfMonthDialog(
            selected = current,
            onPick = { d ->
                repeat = Repeat.Monthly(d)
                ignoreParsedRepeat = true
                pickDayOfMonth = false
            },
            onDismiss = { pickDayOfMonth = false },
        )
    }

    if (pickTime) {
        val initial = effectiveTime ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    if (effectiveTime == null && remind == null && !remindTouched) remind = defaultRemind
                    time = LocalTime.of(state.hour, state.minute)
                    ignoreParsedTime = true
                    if (shownDate == null) {
                        date = today
                        ignoreParsedDate = true
                    }
                    pickTime = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = {
                Row {
                    if (effectiveTime != null) TextButton(onClick = {
                        time = null
                        ignoreParsedTime = true
                        pickTime = false
                    }) { Text(stringResource(R.string.no_time), color = c.ink2) }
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
