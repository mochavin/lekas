package app.lekas.ui

import app.lekas.domain.Strings
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.annotation.RequiresApi
import android.os.LocaleList
import android.os.Build
import android.app.LocaleManager
import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.Settings
import app.lekas.domain.Format
import app.lekas.domain.TaskGroup
import app.lekas.ui.theme.AccentColor
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.SerifTitle
import app.lekas.ui.theme.TextScale
import app.lekas.ui.theme.ThemeMode
import java.time.LocalTime

@Composable
fun SettingsSheet(
    settings: Settings,
    hasHistory: Boolean,
    onChange: ((Settings) -> Settings) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    var confirmClear by remember { mutableStateOf(false) }
    var pickMorning by remember { mutableStateOf(false) }

    LekasModalSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 20.dp)
        ) {
            Text(stringResource(R.string.settings_title), style = SerifTitle.copy(fontSize = 28.sp), color = c.ink)

            Group(stringResource(R.string.group_appearance))
            Text(stringResource(R.string.theme), fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).padding(3.dp),
            ) {
                ThemeMode.entries.forEach { m ->
                    val on = settings.theme == m
                    Text(
                        stringResource(m.label), fontSize = 13.sp, maxLines = 1, softWrap = false,
                        color = if (on) c.ink else c.muted,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (on) c.line else c.sheet)
                            .clickable { onChange { it.copy(theme = m) } }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            Text(stringResource(R.string.text_size), fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).padding(3.dp),
            ) {
                TextScale.entries.forEach { t ->
                    val on = settings.textScale == t
                    Text(
                        stringResource(t.label), fontSize = 13.sp, maxLines = 1, softWrap = false,
                        color = if (on) c.ink else c.muted,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (on) c.line else c.sheet)
                            .clickable { onChange { it.copy(textScale = t) } }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            Text(stringResource(R.string.accent), fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AccentColor.entries.forEach { a ->
                    val on = settings.accent == a
                    val color = if (c.isDark) a.dark else a.light
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable { onChange { it.copy(accent = a) } },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .border(2.dp, if (on) c.ink else c.sheet, CircleShape)
                                .padding(4.dp).clip(CircleShape).background(color),
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Rounded.Check, stringResource(a.label), tint = c.bg, modifier = Modifier.size(16.dp)) }
                        Text(stringResource(a.label), fontSize = 10.5.sp, color = if (on) c.ink else c.muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= 33) {
                Spacer(Modifier.height(14.dp))
                LanguageRow()
            }

            Group(stringResource(R.string.group_task_order))
            TaskOrderSection(settings.taskOrder) { next -> onChange { it.copy(taskOrder = next) } }

            Group(stringResource(R.string.group_reminders))
            ChoiceRow(null, stringResource(R.string.default_reminder), settings.defaultRemind, Format.REMIND_OPTIONS, { Format.remindLabel(it) }) { v ->
                onChange { it.copy(defaultRemind = v) }
            }
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.morning_summary), fontSize = 14.sp, color = c.ink)
                        Text(stringResource(R.string.morning_summary_desc), fontSize = 11.5.sp, color = c.muted)
                    }
                    Switch(
                        checked = settings.morningSummary,
                        onCheckedChange = { v -> onChange { it.copy(morningSummary = v) } },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = c.accent, checkedThumbColor = c.bg,
                            uncheckedTrackColor = c.line, uncheckedThumbColor = c.muted, uncheckedBorderColor = c.line,
                        ),
                    )
                }
                HorizontalDivider(color = c.line)
            }
            FieldRow(null, stringResource(R.string.morning_time), Format.hm(settings.morningTime), enabled = settings.morningSummary) { pickMorning = true }

            Group(stringResource(R.string.group_history))
            ChoiceRow(null, stringResource(R.string.keep_history), settings.keepDays, Format.KEEP_OPTIONS, { Format.keepLabel(it) }) { v ->
                onChange { it.copy(keepDays = v) }
            }
            TextButton(
                onClick = { confirmClear = true },
                enabled = hasHistory,
                modifier = Modifier.padding(top = 6.dp),
            ) {
                Text(stringResource(R.string.clear_history), color = if (hasHistory) c.over else c.muted)
            }

            HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 18.dp, bottom = 12.dp))
            Text(
                "${stringResource(R.string.time_format)}: ${stringResource(R.string.time_24h)} · ${stringResource(R.string.week_start)}: ${Format.dayName(java.time.DayOfWeek.MONDAY)}",
                fontSize = 11.5.sp,
                color = c.muted,
            )
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
        containerColor = c.sheet,
        title = {
            DialogDimEffect()
            Text(stringResource(R.string.clear_history_title), color = c.ink)
        },
        text = { Text(stringResource(R.string.clear_history_body), color = c.ink2) },
        confirmButton = { TextButton(onClick = { onClearHistory(); confirmClear = false }) { Text(stringResource(R.string.delete), color = c.over) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel), color = c.ink2) } },
    )

    if (pickMorning) {
        val state = rememberTimePickerState(settings.morningTime.hour, settings.morningTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickMorning = false },
            modifier = Modifier.border(1.dp, c.sheetBorder, AlertDialogDefaults.shape),
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(state.hour, state.minute)
                    onChange { it.copy(morningTime = t) }
                    pickMorning = false
                }) { Text(stringResource(R.string.ok), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { pickMorning = false }) { Text(stringResource(R.string.cancel), color = c.ink2) } },
            text = {
                DialogDimEffect()
                TimePicker(state)
            },
        )
    }
}

@Composable
private fun Group(label: String) {
    Text(
        label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp,
        color = Lekas.colors.muted, modifier = Modifier.padding(top = 24.dp, bottom = 2.dp),
    )
}

@Composable
private fun TaskOrderSection(order: List<TaskGroup>, onChange: (List<TaskGroup>) -> Unit) {
    val c = Lekas.colors
    val items = TaskGroup.normalize(order)
    Text(
        stringResource(R.string.task_order_desc),
        fontSize = 11.5.sp,
        color = c.muted,
        modifier = Modifier.padding(top = 2.dp, bottom = 8.dp),
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, c.line, RoundedCornerShape(14.dp)),
    ) {
        items.forEachIndexed { i, group ->
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${i + 1}.",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = c.muted,
                    modifier = Modifier.width(22.dp),
                )
                Text(
                    stringResource(group.label),
                    fontSize = 14.sp,
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        val next = items.toMutableList()
                        next[i] = next[i - 1].also { next[i - 1] = next[i] }
                        onChange(next)
                    },
                    enabled = i > 0,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.cd_move_up),
                        tint = if (i > 0) c.ink2 else c.line,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = {
                        val next = items.toMutableList()
                        next[i] = next[i + 1].also { next[i + 1] = next[i] }
                        onChange(next)
                    },
                    enabled = i < items.lastIndex,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_move_down),
                        tint = if (i < items.lastIndex) c.ink2 else c.line,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            if (i < items.lastIndex) HorizontalDivider(color = c.line)
        }
    }
    if (items != TaskGroup.DEFAULT) {
        TextButton(
            onClick = { onChange(TaskGroup.DEFAULT) },
            modifier = Modifier.padding(top = 2.dp),
        ) {
            Text(stringResource(R.string.reset_default), color = c.accent, fontSize = 12.5.sp)
        }
    }
}

/** Bahasa aplikasi (Android 13+): ikuti sistem, English, atau Bahasa Indonesia. */
@RequiresApi(33)
@Composable
private fun LanguageRow() {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(LocaleManager::class.java) }
    val current = manager.applicationLocales.takeIf { !it.isEmpty }?.get(0)?.language
        ?.let { if (it == "id") "in" else it }
    ChoiceRow(
        null, stringResource(R.string.language), current, listOf(null, "en", "in"),
        labelOf = {
            when (it) {
                null -> Strings.get(R.string.language_system)
                "en" -> "English"
                else -> "Bahasa Indonesia"
            }
        },
    ) { tag ->
        manager.applicationLocales = if (tag == null) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
    }
}
