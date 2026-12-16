package app.lekas.ui

import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.BackHandler
import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.Repeat
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.QuickParser
import app.lekas.ui.theme.Lekas
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Menyorot bagian teks yang dikenali parser (tanggal, jam, pengulangan). */
internal data class Highlight(val ranges: List<IntRange>, val fg: Color, val bg: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val b = AnnotatedString.Builder(text)
        ranges.forEach { r ->
            if (r.last < text.length) b.addStyle(SpanStyle(color = fg, background = bg, fontWeight = FontWeight.SemiBold), r.first, r.last + 1)
        }
        return TransformedText(b.toAnnotatedString(), OffsetMapping.Identity)
    }
}

@Composable
fun QuickAddSheet(defaultDate: LocalDate?, defaultRemind: Int?, onAdd: (Task) -> Unit, onDismiss: () -> Unit) {
    val c = Lekas.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        keyboard?.hide()
        visible.targetState = false
    }
    // Setelah animasi keluar selesai, baru benar-benar ditutup.
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (closing && visible.isIdle && !visible.currentState) onDismiss()
    }
    BackHandler { close() }

    // Panel sendiri (bukan ModalBottomSheet) yang menempel di atas keyboard lewat insets IME,
    // jadi panel dan keyboard naik bersamaan dalam satu gerakan.
    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(180))) {
            Box(
                Modifier.fillMaxSize().background(c.scrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() }
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars)),
            enter = fadeIn(tween(160)) + slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it / 2 },
            exit = fadeOut(tween(140)) + slideOutVertically(tween(180)) { it / 3 },
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .shadow(16.dp, SheetShape)
                    .clip(SheetShape)
                    .background(c.sheet)
                    .topSheetBorder(c.sheetBorder, SheetCornerRadius)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(top = 10.dp)
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.sheetBorder))
                QuickAddContent(defaultDate, defaultRemind) { task ->
                    onAdd(task)
                    close()
                }
            }
        }
    }
}

@Composable
fun QuickAddContent(defaultDate: LocalDate?, defaultRemind: Int?, onAdd: (Task) -> Unit) {
    val c = Lekas.colors
    var value by remember { mutableStateOf(TextFieldValue("")) }
    var ignored by remember { mutableStateOf<List<IntRange>>(emptyList()) }
    var textLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var description by remember { mutableStateOf("") }
    var remindOverride by remember { mutableStateOf<Int?>(null) }
    var remindTouched by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    // Tanggal, jam, tenggat, dan pengulangan yang dipilih manual lewat chip; menimpa hasil parser. Pair.first = sudah dipilih.
    var manualDate by remember { mutableStateOf<Pair<Boolean, LocalDate?>>(false to null) }
    var manualTime by remember { mutableStateOf<Pair<Boolean, LocalTime?>>(false to null) }
    var manualDeadlineDate by remember { mutableStateOf<Pair<Boolean, LocalDate?>>(false to null) }
    var manualDeadlineTime by remember { mutableStateOf<Pair<Boolean, LocalTime?>>(false to null) }
    var manualRepeat by remember { mutableStateOf<Pair<Boolean, Repeat?>>(false to null) }
    var dateMenu by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var deadlineMenu by remember { mutableStateOf(false) }
    var pickDeadlineDate by remember { mutableStateOf(false) }
    var pickDeadlineTime by remember { mutableStateOf(false) }
    var repeatMenu by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val parsed = remember(value.text, ignored) { QuickParser.parse(value.text, LocalDateTime.now(), ignored) }
    val currentRanges by rememberUpdatedState(parsed.ranges)
    fun dismissRange(r: IntRange) {
        if (r !in ignored) ignored = ignored + listOf(r)
    }
    val today = LocalDate.now()
    val repeat = if (manualRepeat.first) manualRepeat.second else parsed.repeat
    val deadlineDate = if (repeat != null) null else if (manualDeadlineDate.first) manualDeadlineDate.second else parsed.deadlineDate
    val deadlineTime = if (deadlineDate == null) null else if (manualDeadlineTime.first) manualDeadlineTime.second else parsed.deadlineTime
    val date = if (manualDate.first) manualDate.second else parsed.date ?: if (deadlineDate != null) null else defaultDate
    val time = if (manualTime.first) manualTime.second else parsed.time
    val remind = if (remindTouched) remindOverride else defaultRemind
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun submit() {
        if (parsed.title.isBlank() || submitted) return
        submitted = true
        keyboard?.hide()
        val effectiveDate = date ?: if (time != null || repeat != null) today else null
        onAdd(
            Task(
                title = parsed.title,
                description = description.trim(),
                date = effectiveDate,
                time = time,
                deadlineDate = deadlineDate,
                deadlineTime = deadlineTime,
                repeat = repeat,
                remindMinutes = if (time != null) remind else null,
            )
        )
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 14.dp)) {
        BasicTextField(
            value = value,
            onValueChange = { next ->
                if (next.text != value.text) {
                    val dismissed = if (value.selection.collapsed && next.selection.collapsed) {
                        QuickParser.backspaceDismissRange(
                            value.text, value.selection.start,
                            next.text, next.selection.start,
                            parsed.ranges,
                        )
                    } else null
                    if (dismissed != null) {
                        dismissRange(dismissed)
                        value = value.copy(composition = null)
                    } else {
                        ignored = QuickParser.adjustIgnored(value.text, next.text, ignored)
                        value = next
                    }
                } else {
                    if (next.selection.collapsed && next.selection != value.selection) {
                        val pos = next.selection.start
                        val hit = parsed.ranges.firstOrNull { r ->
                            pos in r.first..r.last || (pos == r.last + 1 && value.selection.start !in r.first..(r.last + 1))
                        }
                        if (hit != null) dismissRange(hit)
                    }
                    value = next
                }
            },
            onTextLayout = { textLayout = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 17.sp, color = c.ink),
            cursorBrush = SolidColor(c.accent),
            visualTransformation = Highlight(parsed.ranges, c.bg, c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus)
                .padding(top = 8.dp, bottom = 2.dp)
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
                        if (!moved && layout != null && !layout.didOverflowWidth) {
                            val hit = currentRanges.firstOrNull { r ->
                                if (r.last >= layout.layoutInput.text.length) return@firstOrNull false
                                val startBox = layout.getBoundingBox(r.first)
                                val endBox = layout.getBoundingBox(r.last)
                                upPos.x in startBox.left..endBox.right && upPos.y in startBox.top..endBox.bottom
                            }
                            if (hit != null) dismissRange(hit)
                        }
                    }
                },
            decorationBox = { inner ->
                Box {
                    if (value.text.isEmpty()) Text(stringResource(R.string.qa_placeholder), fontSize = 17.sp, color = c.muted)
                    inner()
                }
            },
        )
        BasicTextField(
            value = description,
            onValueChange = { description = it },
            maxLines = 4,
            textStyle = TextStyle(fontSize = 13.5.sp, lineHeight = 19.sp, color = c.ink2),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 4.dp),
            decorationBox = { inner ->
                Box {
                    if (description.isEmpty()) Text(stringResource(R.string.desc_placeholder), fontSize = 13.5.sp, lineHeight = 19.sp, color = c.muted)
                    inner()
                }
            },
        )

        FlowRow(
            Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box {
                val isDefault = !manualDate.first && parsed.date == null
                when {
                    date == null -> Chip(Icons.Outlined.Inbox, stringResource(R.string.view_inbox), c.ink2, Color.Transparent) { dateMenu = true }
                    isDefault -> Chip(
                        Icons.Outlined.CalendarToday,
                        Format.dateLabel(date, null, today) + stringResource(R.string.qa_default),
                        c.ink2, Color.Transparent,
                    ) { dateMenu = true }
                    // Tanggal yang dikenali/dipilih: chip penuh warna aksen supaya jelas.
                    else -> Chip(Icons.Outlined.CalendarToday, Format.dateLabel(date, null, today), c.bg, c.accent) { dateMenu = true }
                }
                DateMenu(
                    expanded = dateMenu, today = today,
                    onDismiss = { dateMenu = false },
                    onPick = { manualDate = true to it; dateMenu = false },
                    onPickCustom = { dateMenu = false; pickDate = true },
                )
            }
            if (time != null) {
                Chip(Icons.Outlined.Schedule, Format.hm(time), c.bg, c.accent) { pickTime = true }
            } else {
                Chip(Icons.Outlined.Schedule, stringResource(R.string.field_time), c.ink2, Color.Transparent) { pickTime = true }
            }
            if (repeat == null) {
                Box {
                    if (deadlineDate != null) {
                        val pastDl = date != null && (date > deadlineDate || (date == deadlineDate && time != null && deadlineTime != null && time > deadlineTime))
                        Chip(
                            Icons.Outlined.Flag,
                            Format.dateLabel(deadlineDate, deadlineTime, today),
                            c.bg,
                            if (pastDl) c.over else c.accent,
                        ) { deadlineMenu = true }
                    } else {
                        Chip(Icons.Outlined.Flag, stringResource(R.string.field_deadline), c.ink2, Color.Transparent) { deadlineMenu = true }
                    }
                    DeadlineMenu(
                        expanded = deadlineMenu,
                        today = today,
                        hasDeadline = deadlineDate != null,
                        deadlineTime = deadlineTime,
                        onDismiss = { deadlineMenu = false },
                        onPick = { picked ->
                            manualDeadlineDate = true to picked
                            if (picked == null) manualDeadlineTime = true to null
                            deadlineMenu = false
                        },
                        onPickCustom = { deadlineMenu = false; pickDeadlineDate = true },
                        onPickTime = { deadlineMenu = false; pickDeadlineTime = true },
                    )
                }
            }
            if (repeat != null) {
                Box {
                    Chip(Icons.Rounded.Repeat, Format.repeatLabel(repeat), c.ink2, Color.Transparent) { repeatMenu = true }
                    val baseDate = date ?: today
                    val options = listOf(null, Repeat.Daily, Repeat.Weekdays, Repeat.Weekly(baseDate.dayOfWeek), Repeat.Monthly(baseDate.dayOfMonth))
                    DropdownMenu(
                        expanded = repeatMenu,
                        onDismissRequest = { repeatMenu = false },
                        containerColor = c.sheet,
                        shadowElevation = 8.dp,
                        border = BorderStroke(1.dp, c.sheetBorder),
                    ) {
                        options.forEach { opt ->
                            DropdownMenuItem(
                                text = { Text(Format.repeatLabel(opt), color = if (opt == repeat) c.accent else c.ink) },
                                onClick = {
                                    manualRepeat = true to opt
                                    if (opt != null && date == null) manualDate = true to today
                                    repeatMenu = false
                                },
                            )
                        }
                    }
                }
            }
            if (time != null) Chip(Icons.Outlined.NotificationsNone, Format.remindLabel(remind), c.ink2, Color.Transparent) {
                val opts = Format.REMIND_OPTIONS
                remindOverride = opts[(opts.indexOf(remind) + 1) % opts.size]
                remindTouched = true
            }
        }

        if (pickDate) LekasDatePicker(date ?: today, onDismiss = { pickDate = false }) {
            manualDate = true to it; pickDate = false
        }

        if (pickDeadlineDate) LekasDatePicker(deadlineDate ?: today, onDismiss = { pickDeadlineDate = false }) {
            manualDeadlineDate = true to it; pickDeadlineDate = false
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
                        manualDeadlineTime = true to LocalTime.of(state.hour, state.minute)
                        if (deadlineDate == null) manualDeadlineDate = true to today
                        pickDeadlineTime = false
                    }) { Text(stringResource(R.string.ok), color = c.accent) }
                },
                dismissButton = {
                    Row {
                        if (deadlineTime != null) TextButton(onClick = { manualDeadlineTime = true to null; pickDeadlineTime = false }) {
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

        if (pickTime) {
            val initial = time ?: LocalTime.of(9, 0)
            val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
            AlertDialog(
                onDismissRequest = { pickTime = false },
                modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
                containerColor = c.sheet,
                confirmButton = {
                    TextButton(onClick = {
                        manualTime = true to LocalTime.of(state.hour, state.minute)
                        if (date == null) manualDate = true to today
                        pickTime = false
                    }) { Text(stringResource(R.string.ok), color = c.accent) }
                },
                dismissButton = {
                    Row {
                        if (time != null) TextButton(onClick = { manualTime = true to null; pickTime = false }) {
                            Text(stringResource(R.string.no_time), color = c.ink2)
                        }
                        TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel), color = c.ink2) }
                    }
                },
                text = {
                    DialogDimEffect()
                    TimePicker(state)
                },
            )
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Spacer(Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.qa_add), enabled = parsed.title.isNotBlank() && !submitted) { submit() }
        }
    }
}
