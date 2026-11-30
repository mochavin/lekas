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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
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
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.QuickParser
import app.lekas.ui.theme.Lekas
import java.time.LocalDate
import java.time.LocalDateTime

/** Menyorot bagian teks yang dikenali parser (tanggal, jam, pengulangan). */
private data class Highlight(val ranges: List<IntRange>, val fg: Color, val bg: Color) : VisualTransformation {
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
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (c.isDark) 0.5f else 0.28f))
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
                    .shadow(16.dp, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .background(c.sheet)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .padding(top = 10.dp)
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(RoundedCornerShape(2.dp)).background(c.line))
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
    var description by remember { mutableStateOf("") }
    var remindOverride by remember { mutableStateOf<Int?>(null) }
    var remindTouched by remember { mutableStateOf(false) }
    var submitted by remember { mutableStateOf(false) }
    // Tanggal yang dipilih manual lewat chip; menimpa hasil parser. Pair.first = sudah dipilih.
    var manualDate by remember { mutableStateOf<Pair<Boolean, LocalDate?>>(false to null) }
    var dateMenu by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val parsed = remember(value.text) { QuickParser.parse(value.text, LocalDateTime.now()) }
    val today = LocalDate.now()
    val date = if (manualDate.first) manualDate.second else parsed.date ?: defaultDate
    val remind = if (remindTouched) remindOverride else defaultRemind
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    fun submit() {
        if (parsed.title.isBlank() || submitted) return
        submitted = true
        keyboard?.hide()
        onAdd(
            Task(
                title = parsed.title, description = description.trim(), date = date, time = parsed.time, repeat = parsed.repeat,
                remindMinutes = if (parsed.time != null) remind else null,
            )
        )
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 14.dp)) {
        BasicTextField(
            value = value,
            onValueChange = { value = it },
            singleLine = true,
            textStyle = TextStyle(fontSize = 17.sp, color = c.ink),
            cursorBrush = SolidColor(c.accent),
            visualTransformation = Highlight(parsed.ranges, c.bg, c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focus).padding(top = 8.dp, bottom = 2.dp),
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
                        Format.dateLabel(date, parsed.time, today) + stringResource(R.string.qa_default),
                        c.ink2, Color.Transparent,
                    ) { dateMenu = true }
                    // Tanggal yang dikenali/dipilih: chip penuh warna aksen supaya jelas.
                    else -> Chip(Icons.Outlined.CalendarToday, Format.dateLabel(date, parsed.time, today), c.bg, c.accent) { dateMenu = true }
                }
                DateMenu(
                    expanded = dateMenu, today = today,
                    onDismiss = { dateMenu = false },
                    onPick = { manualDate = true to it; dateMenu = false },
                    onPickCustom = { dateMenu = false; pickDate = true },
                )
            }
            parsed.repeat?.let { Chip(Icons.Rounded.Repeat, Format.repeatLabel(it), c.ink2, Color.Transparent) }
            if (parsed.time != null) Chip(Icons.Outlined.NotificationsNone, Format.remindLabel(remind), c.ink2, Color.Transparent) {
                val opts = Format.REMIND_OPTIONS
                remindOverride = opts[(opts.indexOf(remind) + 1) % opts.size]
                remindTouched = true
            }
        }

        if (pickDate) LekasDatePicker(date ?: today, onDismiss = { pickDate = false }) {
            manualDate = true to it; pickDate = false
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            Spacer(Modifier.weight(1f))
            PrimaryButton(stringResource(R.string.qa_add), enabled = parsed.title.isNotBlank() && !submitted) { submit() }
        }
    }
}
