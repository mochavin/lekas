package app.lekas.ui

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import java.time.temporal.TemporalAdjusters
import java.time.ZoneOffset
import java.time.LocalDate
import java.time.LocalTime
import java.time.Instant
import java.time.DayOfWeek
import app.lekas.data.RecurrenceScope
import app.lekas.domain.Format
import app.lekas.R
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.TextButton
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import app.lekas.ui.theme.Lekas

val SheetCornerRadius = 24.dp
val SheetShape = RoundedCornerShape(topStart = SheetCornerRadius, topEnd = SheetCornerRadius)

/** Garis tepi halus di sisi atas dan sudut membulat bottom sheet agar batas modal selalu jelas. */
fun Modifier.topSheetBorder(color: Color, radius: Dp = SheetCornerRadius, width: Dp = 1.dp): Modifier =
    drawWithContent {
        drawContent()
        val stroke = width.toPx()
        if (size.width <= stroke || size.height <= stroke) return@drawWithContent
        val half = stroke / 2f
        val r = radius.toPx().coerceIn(half, minOf(size.width / 2f, size.height))
        val path = Path().apply {
            arcTo(
                rect = Rect(half, half, r * 2f - half, r * 2f - half),
                startAngleDegrees = 180f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
            lineTo(size.width - r, half)
            arcTo(
                rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                startAngleDegrees = 270f,
                sweepAngleDegrees = 90f,
                forceMoveTo = false,
            )
        }
        drawPath(path, color = color, style = Stroke(width = stroke))
    }

/** Memastikan jendela dialog selalu meredupkan latar belakang, termasuk dari activity transparan widget. */
@Composable
fun DialogDimEffect() {
    val dim = if (Lekas.colors.isDark) 0.72f else 0.45f
    val view = LocalView.current
    SideEffect {
        (view.parent as? DialogWindowProvider)?.window?.let { w ->
            w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.setDimAmount(dim)
        }
    }
}

/** Menyelaraskan warna ikon status bar & navigation bar dengan tema Lekas yang aktif. */
@Composable
fun ComponentActivity.SyncSystemBars() {
    val dark = Lekas.colors.isDark
    DisposableEffect(dark) {
        val style = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT) { dark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        onDispose {}
    }
}

/** ModalBottomSheet standar Lekas dengan backdrop (scrim) dan garis tepi yang jelas di mode terang maupun gelap. */
@Composable
fun LekasModalSheet(
    onDismissRequest: () -> Unit,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Lekas.colors
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = Modifier.topSheetBorder(c.sheetBorder, SheetCornerRadius),
        sheetState = sheetState,
        shape = SheetShape,
        containerColor = c.sheet,
        scrimColor = c.scrim,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.sheetBorder) },
        content = content,
    )
}

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Lekas.colors
    val fill by animateColorAsState(if (checked) c.accent else Color.Transparent, tween(160), label = "fill")
    val ring by animateColorAsState(if (checked) c.accent else c.muted, tween(160), label = "ring")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (checked) {
            pop.animateTo(1.18f, tween(90))
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }
    val cd = stringResource(if (checked) R.string.cd_reopen else R.string.cd_mark_done)
    Box(
        modifier.size(40.dp).clip(CircleShape)
            .semantics(mergeDescendants = true) {
                contentDescription = cd
                role = Role.Checkbox
            }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(20.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(CircleShape).background(fill).border(1.5.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(checked, enter = scaleIn(tween(160)) + fadeIn(tween(120)), exit = fadeOut(tween(100))) {
                Icon(Icons.Rounded.Check, null, tint = c.bg, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
fun SectionHeader(
    label: String,
    muted: Boolean = false,
    action: String? = null,
    modifier: Modifier = Modifier,
    onAction: () -> Unit = {},
) {
    val c = Lekas.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label, modifier = Modifier.weight(1f), fontSize = 12.sp,
                fontWeight = if (muted) FontWeight.Normal else FontWeight.SemiBold,
                color = if (muted) c.muted else c.ink2,
            )
            if (action != null) Text(
                action, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp),
            )
        }
        HorizontalDivider(color = c.line)
    }
}

@Composable
fun MetaItem(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
        if (text.isNotEmpty()) Text(text, fontSize = 11.5.sp, color = color)
    }
}

@Composable
fun Chip(icon: ImageVector?, text: String, color: Color, background: Color, onClick: (() -> Unit)? = null) {
    val c = Lekas.colors
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(background)
            .then(if (background == Color.Transparent) Modifier.border(1.dp, c.line, RoundedCornerShape(50)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, fontSize = 12.sp, color = color)
    }
}

/** Baris pengaturan/isian: ikon, label, nilai di kanan. */
@Composable
fun FieldRow(icon: ImageVector?, label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lekas.colors
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) Icon(icon, null, tint = c.ink2, modifier = Modifier.size(18.dp))
            Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, color = if (enabled) c.ink else c.muted)
            Text(value, fontSize = 13.5.sp, color = if (enabled) c.ink2 else c.muted)
        }
        HorizontalDivider(color = c.line)
    }
}

/** [FieldRow] yang membuka menu pilihan. */
@Composable
fun <T> ChoiceRow(
    icon: ImageVector?,
    label: String,
    value: T,
    options: List<T>,
    labelOf: (T) -> String,
    enabled: Boolean = true,
    onPick: (T) -> Unit,
) {
    val c = Lekas.colors
    var open by remember { mutableStateOf(false) }
    Box {
        FieldRow(icon, label, labelOf(value), enabled) { open = true }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            containerColor = c.sheet,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, c.sheetBorder),
        ) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(labelOf(o), color = if (o == value) c.accent else c.ink) },
                    onClick = { open = false; onPick(o) },
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lekas.colors
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (enabled) c.fab else c.fab.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) { Text(text, color = c.fabInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold) }
}

/** Menu pilihan tanggal cepat: Hari ini, Besok, Minggu depan, Pilih tanggal…, Tanpa tanggal. */
@Composable
fun DateMenu(
    expanded: Boolean,
    today: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate?) -> Unit,
    onPickCustom: () -> Unit,
) {
    val c = Lekas.colors
    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, c.sheetBorder),
    ) {
        DateMenuItem(Icons.Outlined.Today, stringResource(R.string.rel_today), Format.dayName(today.dayOfWeek)) { onPick(today) }
        DateMenuItem(Icons.Outlined.WbSunny, stringResource(R.string.rel_tomorrow), Format.dayName(today.plusDays(1).dayOfWeek)) { onPick(today.plusDays(1)) }
        DateMenuItem(Icons.Outlined.DateRange, stringResource(R.string.next_week), Format.shortDate(nextMonday, today)) { onPick(nextMonday) }
        DateMenuItem(Icons.Outlined.CalendarMonth, stringResource(R.string.pick_date), "") { onPickCustom() }
        DateMenuItem(Icons.Outlined.Block, stringResource(R.string.no_date), "") { onPick(null) }
    }
}

/** Menu pilihan tenggat cepat: Hari ini, Besok, Minggu depan, Pilih tanggal…, (opsional) Pilih jam…, Tanpa tenggat. */
@Composable
fun DeadlineMenu(
    expanded: Boolean,
    today: LocalDate,
    hasDeadline: Boolean,
    deadlineTime: LocalTime?,
    onDismiss: () -> Unit,
    onPick: (LocalDate?) -> Unit,
    onPickCustom: () -> Unit,
    onPickTime: () -> Unit,
) {
    val c = Lekas.colors
    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        containerColor = c.sheet,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, c.sheetBorder),
    ) {
        DateMenuItem(Icons.Outlined.Today, stringResource(R.string.rel_today), Format.dayName(today.dayOfWeek)) { onPick(today) }
        DateMenuItem(Icons.Outlined.WbSunny, stringResource(R.string.rel_tomorrow), Format.dayName(today.plusDays(1).dayOfWeek)) { onPick(today.plusDays(1)) }
        DateMenuItem(Icons.Outlined.DateRange, stringResource(R.string.next_week), Format.shortDate(nextMonday, today)) { onPick(nextMonday) }
        DateMenuItem(Icons.Outlined.CalendarMonth, stringResource(R.string.pick_date), "") { onPickCustom() }
        if (hasDeadline) {
            DateMenuItem(Icons.Outlined.Schedule, stringResource(R.string.pick_time), deadlineTime?.let(Format::hm).orEmpty()) { onPickTime() }
        }
        DateMenuItem(Icons.Outlined.Block, stringResource(R.string.no_deadline), "") { onPick(null) }
    }
}

@Composable
private fun DateMenuItem(icon: ImageVector, label: String, hint: String, onClick: () -> Unit) {
    val c = Lekas.colors
    DropdownMenuItem(
        leadingIcon = { Icon(icon, null, tint = c.ink2, modifier = Modifier.size(18.dp)) },
        text = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = c.ink, fontSize = 14.sp)
                if (hint.isNotEmpty()) Text(hint, color = c.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 16.dp))
            }
        },
        onClick = onClick,
    )
}

@Composable
fun LekasDatePicker(initial: LocalDate, onDismiss: () -> Unit, onPick: (LocalDate) -> Unit) {
    val c = Lekas.colors
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, c.sheetBorder, DatePickerDefaults.shape),
        colors = DatePickerDefaults.colors(containerColor = c.sheet),
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    ?: onDismiss()
            }) { Text(stringResource(R.string.ok), color = c.accent) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.ink2) } },
    ) {
        DialogDimEffect()
        DatePicker(state)
    }
}

/** Dialog pilihan cakupan ala Google Calendar: hanya kejadian ini vs kejadian ini dan selanjutnya. */
@Composable
fun RecurrenceScopeDialog(
    title: String,
    onPick: (RecurrenceScope) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
        containerColor = c.sheet,
        title = {
            DialogDimEffect()
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable { onPick(RecurrenceScope.THIS_ONLY) }
                        .padding(vertical = 13.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.scope_this_only), fontSize = 15.sp, color = c.ink)
                }
                HorizontalDivider(color = c.line)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                        .clickable { onPick(RecurrenceScope.THIS_AND_FOLLOWING) }
                        .padding(vertical = 13.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.scope_this_and_following), fontSize = 15.sp, color = c.ink)
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = c.ink2) } },
    )
}
