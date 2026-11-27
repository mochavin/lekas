package app.lekas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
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
import app.lekas.ui.theme.AccentColor
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.SerifTitle
import app.lekas.ui.theme.TextScale
import app.lekas.ui.theme.ThemeMode
import java.time.LocalTime

@Composable
fun SettingsSheet(
    settings: Settings,
    onChange: ((Settings) -> Settings) -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    var confirmClear by remember { mutableStateOf(false) }
    var pickMorning by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.sheet,
        dragHandle = { BottomSheetDefaults.DragHandle(color = c.line) },
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp).padding(bottom = 20.dp)
        ) {
            Text("Pengaturan", style = SerifTitle.copy(fontSize = 28.sp), color = c.ink)

            Group("Tampilan")
            Text("Tema", fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).padding(3.dp),
            ) {
                ThemeMode.entries.forEach { m ->
                    val on = settings.theme == m
                    Text(
                        m.label, fontSize = 13.sp, color = if (on) c.ink else c.muted,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (on) c.line else c.sheet)
                            .clickable { onChange { it.copy(theme = m) } }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }

            Text("Ukuran teks", fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            Row(
                Modifier.clip(RoundedCornerShape(50)).border(1.dp, c.line, RoundedCornerShape(50)).padding(3.dp),
            ) {
                TextScale.entries.forEach { t ->
                    val on = settings.textScale == t
                    Text(
                        t.label, fontSize = 13.sp, color = if (on) c.ink else c.muted,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.clip(RoundedCornerShape(50))
                            .background(if (on) c.line else c.sheet)
                            .clickable { onChange { it.copy(textScale = t) } }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    )
                }
            }

            Text("Warna aksen", fontSize = 14.sp, color = c.ink, modifier = Modifier.padding(top = 18.dp, bottom = 10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AccentColor.entries.forEach { a ->
                    val on = settings.accent == a
                    val color = if (c.isDark) a.dark else a.light
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape)
                                .border(2.dp, if (on) c.ink else c.sheet, CircleShape)
                                .padding(4.dp).clip(CircleShape).background(color)
                                .clickable { onChange { it.copy(accent = a) } },
                            contentAlignment = Alignment.Center,
                        ) { if (on) Icon(Icons.Rounded.Check, a.label, tint = c.bg, modifier = Modifier.size(16.dp)) }
                        Text(a.label, fontSize = 10.5.sp, color = if (on) c.ink else c.muted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }

            Group("Pengingat")
            ChoiceRow(null, "Pengingat bawaan", settings.defaultRemind, Format.REMIND_OPTIONS, { Format.remindLabel(it) }) { v ->
                onChange { it.copy(defaultRemind = v) }
            }
            Column {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Ringkasan pagi", fontSize = 14.sp, color = c.ink)
                        Text("Notifikasi daftar tugas hari ini", fontSize = 11.5.sp, color = c.muted)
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
            FieldRow(null, "Jam ringkasan", Format.hm(settings.morningTime), enabled = settings.morningSummary) { pickMorning = true }

            Group("Riwayat selesai")
            ChoiceRow(null, "Simpan riwayat", settings.keepDays, Format.KEEP_OPTIONS, { Format.keepLabel(it) }) { v ->
                onChange { it.copy(keepDays = v) }
            }
            TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(top = 6.dp)) {
                Text("Hapus riwayat sekarang", color = c.over)
            }

            Group("Lainnya")
            FieldRow(null, "Format jam", "24 jam", enabled = false) {}
            FieldRow(null, "Awal minggu", "Senin", enabled = false) {}
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        containerColor = c.sheet,
        title = { Text("Hapus semua riwayat?", color = c.ink) },
        text = { Text("Tugas yang sudah selesai akan dihapus permanen.", color = c.ink2) },
        confirmButton = { TextButton(onClick = { onClearHistory(); confirmClear = false }) { Text("Hapus", color = c.over) } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Batal", color = c.ink2) } },
    )

    if (pickMorning) {
        val state = rememberTimePickerState(settings.morningTime.hour, settings.morningTime.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickMorning = false },
            containerColor = c.sheet,
            confirmButton = {
                TextButton(onClick = {
                    val t = LocalTime.of(state.hour, state.minute)
                    onChange { it.copy(morningTime = t) }
                    pickMorning = false
                }) { Text("OK", color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { pickMorning = false }) { Text("Batal", color = c.ink2) } },
            text = { TimePicker(state) },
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
