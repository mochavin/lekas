package app.lekas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lekas.domain.Format
import app.lekas.domain.ListView
import app.lekas.domain.TaskLists
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.SerifTitle
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

@Composable
fun LekasScreen(vm: MainViewModel, quickAddRequest: MutableState<Boolean>, openTaskRequest: MutableState<Long?>) {
    val c = Lekas.colors
    val open by vm.open.collectAsStateWithLifecycle()
    val done by vm.done.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val today by vm.today.collectAsStateWithLifecycle()
    val now by vm.now.collectAsStateWithLifecycle()

    var view by rememberSaveable { mutableStateOf(ListView.Today) }
    var quickAdd by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showReschedule by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(quickAddRequest.value) {
        if (quickAddRequest.value) { quickAdd = true; quickAddRequest.value = false }
    }
    LaunchedEffect(openTaskRequest.value) {
        openTaskRequest.value?.let { editing = it; openTaskRequest.value = null }
    }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        vm.messages.collect { u ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val r = snackbar.showSnackbar(u.message, actionLabel = "Urungkan", duration = SnackbarDuration.Short)
                if (r == SnackbarResult.ActionPerformed) vm.undo(u)
            }
        }
    }

    val sections = remember(view, open, done, today) { TaskLists.sections(view, open, done, today) }
    val doneToday = remember(done, today) { TaskLists.doneToday(done, today) }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(
                title = view.title,
                subtitle = when (view) {
                    ListView.Today -> Format.longDate(today)
                    ListView.Upcoming -> "${open.count { it.date != null }} tugas terjadwal"
                    ListView.Inbox -> "${open.count { it.date == null }} tugas tanpa tanggal"
                    ListView.Done -> "${done.size} tugas selesai"
                },
                doneActive = view == ListView.Done,
                onDone = { view = if (view == ListView.Done) ListView.Today else ListView.Done },
                onSettings = { showSettings = true },
            )

            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 96.dp)) {
                if (view != ListView.Upcoming && sections.all { it.tasks.isEmpty() }) {
                    item("empty") {
                        when (view) {
                            ListView.Today -> Empty("Semua beres.", "Nikmati harimu.")
                            ListView.Inbox -> Empty("Inbox kosong.", "Tugas tanpa tanggal muncul di sini.")
                            else -> Empty("Belum ada.", "Tugas yang kamu selesaikan tersimpan di sini.")
                        }
                    }
                }
                sections.forEach { s ->
                    if (s.label.isNotEmpty()) item("h-${s.key}") {
                        SectionHeader(s.label, muted = s.muted, action = if (s.overdue) "Jadwalkan ulang" else null) {
                            showReschedule = true
                        }
                    }
                    items(s.tasks, key = { "t-${s.key}-${it.id}" }) { t ->
                        TaskRow(
                            task = t, today = today, now = now, timeOnly = s.timeOnly,
                            onCheck = { if (t.done) vm.reopen(t.id) else vm.complete(t.id) },
                            onClick = { editing = t.id },
                            onSwipeRight = { vm.moveTo(t.id, today.plusDays(1)) },
                            onSwipeLeft = { vm.delete(t.id) },
                        )
                    }
                }
                if (view == ListView.Today && doneToday > 0) item("done-footer") {
                    Text(
                        "$doneToday selesai hari ini →", fontSize = 12.sp, color = c.muted, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 18.dp).clickable { view = ListView.Done }.padding(10.dp),
                    )
                }
            }
            BottomNav(view) { view = it }
        }

        if (view != ListView.Done) Box(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 78.dp)
                .size(56.dp).shadow(10.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                .background(c.fab).clickable { quickAdd = true },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Add, "Tambah tugas", tint = c.fabInk) }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 70.dp)) { data ->
            Snackbar(
                data, shape = RoundedCornerShape(12.dp), containerColor = c.fab, contentColor = c.fabInk,
                actionColor = c.fabInk, modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }

    if (quickAdd) QuickAddSheet(
        defaultDate = if (view == ListView.Inbox) null else today,
        defaultRemind = settings.defaultRemind,
        onAdd = vm::add,
        onDismiss = { quickAdd = false },
    )

    editing?.let { id ->
        val t = open.find { it.id == id }
        if (t != null) EditSheet(
            task = t, today = today, defaultRemind = settings.defaultRemind,
            onSave = { vm.save(it); editing = null },
            onDelete = { vm.delete(id); editing = null },
            onDismiss = { editing = null },
        )
    }

    if (showSettings) SettingsSheet(
        settings = settings,
        onChange = vm::updateSettings,
        onClearHistory = vm::clearHistory,
        onDismiss = { showSettings = false },
    )

    if (showReschedule) RescheduleSheet(today, onPick = { vm.rescheduleOverdue(it); showReschedule = false }) { showReschedule = false }
}

@Composable
private fun Header(title: String, subtitle: String, doneActive: Boolean, onDone: () -> Unit, onSettings: () -> Unit) {
    val c = Lekas.colors
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 10.dp, top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f)) {
            Text(title, style = SerifTitle, color = c.ink)
            Text(subtitle, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(top = 4.dp))
        }
        IconButton(onClick = onDone) { Icon(Icons.Outlined.TaskAlt, "Tugas selesai", tint = if (doneActive) c.accent else c.ink2) }
        IconButton(onClick = onSettings) { Icon(Icons.Outlined.Tune, "Pengaturan", tint = c.ink2) }
    }
}

@Composable
private fun Empty(big: String, small: String) {
    val c = Lekas.colors
    Column(Modifier.fillMaxWidth().padding(top = 90.dp, start = 32.dp, end = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(big, style = SerifTitle.copy(fontSize = 28.sp, fontStyle = FontStyle.Italic), color = c.ink2)
        Text(small, fontSize = 13.sp, color = c.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun BottomNav(view: ListView, onSelect: (ListView) -> Unit) {
    val c = Lekas.colors
    Column(Modifier.fillMaxWidth().background(c.bg)) {
        HorizontalDivider(color = c.line)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(62.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(Icons.Outlined.Today, "Hari ini", view == ListView.Today) { onSelect(ListView.Today) }
            NavItem(Icons.Outlined.CalendarMonth, "Akan datang", view == ListView.Upcoming) { onSelect(ListView.Upcoming) }
            NavItem(Icons.Outlined.Inbox, "Inbox", view == ListView.Inbox) { onSelect(ListView.Inbox) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    val c = Lekas.colors
    Column(
        Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = if (on) c.ink else c.muted, modifier = Modifier.size(22.dp))
        Text(label, fontSize = 10.5.sp, color = if (on) c.ink else c.muted, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal)
        Box(Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape).background(if (on) c.accent else Color.Transparent))
    }
}

@Composable
private fun RescheduleSheet(today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val c = Lekas.colors
    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.sheet, dragHandle = { BottomSheetDefaults.DragHandle(color = c.line) }) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 16.dp)) {
            Text("Jadwalkan ulang", style = SerifTitle.copy(fontSize = 26.sp), color = c.ink)
            Text("Pindahkan semua tugas terlambat ke…", fontSize = 12.5.sp, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            FieldRow(Icons.Outlined.Today, "Hari ini", Format.dayName(today.dayOfWeek)) { onPick(today) }
            FieldRow(Icons.Outlined.CalendarMonth, "Besok", Format.dayName(today.plusDays(1).dayOfWeek)) { onPick(today.plusDays(1)) }
            FieldRow(Icons.Outlined.CalendarMonth, "Minggu depan", Format.shortDate(nextMonday, today)) { onPick(nextMonday) }
        }
    }
}
