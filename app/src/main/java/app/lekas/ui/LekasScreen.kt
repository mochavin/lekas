package app.lekas.ui

import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.graphicsLayer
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
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editingDate by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<Pair<Long, LocalDate?>?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showReschedule by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(quickAddRequest.value) {
        if (quickAddRequest.value) { quickAdd = true; quickAddRequest.value = false }
    }
    LaunchedEffect(openTaskRequest.value) {
        openTaskRequest.value?.let { editingId = it; editingDate = null; openTaskRequest.value = null }
    }

    val snackbar = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.action_undo)
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        vm.messages.collect { u ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val hasUndo = u.restore.isNotEmpty() || u.removeIds.isNotEmpty()
                val r = snackbar.showSnackbar(
                    u.message,
                    actionLabel = if (hasUndo) undoLabel else null,
                    duration = if (hasUndo) SnackbarDuration.Long else SnackbarDuration.Short,
                )
                if (r == SnackbarResult.ActionPerformed && hasUndo) vm.undo(u)
            }
        }
    }

    val doneToday = remember(done, today) { TaskLists.doneToday(done, today) }
    val hasOverdue = remember(open, today, now) { open.any { TaskLists.isOverdue(it, today, now) } }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(
                title = stringResource(view.title),
                subtitle = when (view) {
                    ListView.Today -> Format.longDate(today)
                    ListView.Upcoming -> open.count { it.date != null || it.deadlineDate != null }.let { pluralStringResource(R.plurals.sub_scheduled, it, it) }
                    ListView.Inbox -> open.count { it.date == null }.let { pluralStringResource(R.plurals.sub_inbox, it, it) }
                    ListView.Done -> pluralStringResource(R.plurals.sub_done, done.size, done.size)
                },
                doneActive = view == ListView.Done,
                onDone = { view = if (view == ListView.Done) ListView.Today else ListView.Done },
                onSettings = { showSettings = true },
            )

            AnimatedContent(
                targetState = view,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    (fadeIn(tween(220, delayMillis = 70)) + slideInVertically(tween(260, delayMillis = 70)) { it / 30 })
                        .togetherWith(fadeOut(tween(90)))
                },
                label = "view",
            ) { v ->
                val sections = remember(v, open, done, today, settings.taskOrder) {
                    TaskLists.sections(v, open, done, today, taskOrder = settings.taskOrder)
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
                    if (v != ListView.Upcoming && sections.all { it.tasks.isEmpty() }) {
                        item("empty") {
                            Box(Modifier.animateItem()) {
                                when (v) {
                                    ListView.Today -> Empty(stringResource(R.string.empty_today_title), stringResource(R.string.empty_today_body))
                                    ListView.Inbox -> Empty(stringResource(R.string.empty_inbox_title), stringResource(R.string.empty_inbox_body))
                                    else -> Empty(stringResource(R.string.empty_done_title), stringResource(R.string.empty_done_body))
                                }
                            }
                        }
                    }
                    sections.forEach { s ->
                        if (s.label.isNotEmpty()) item("h-${s.key}") {
                            SectionHeader(
                                s.label, muted = s.muted, action = if (s.overdue) stringResource(R.string.action_reschedule) else null,
                                modifier = Modifier.animateItem(),
                            ) { showReschedule = true }
                        }
                        items(s.tasks, key = { "t-${it.id}-${it.date ?: "none"}" }) { t ->
                            val tomorrow = today.plusDays(1)
                            TaskRow(
                                task = t, today = today, now = now, timeOnly = s.timeOnly,
                                modifier = Modifier.animateItem(),
                                onCheck = { if (t.done) vm.reopen(t.id) else vm.complete(t.id, t.date) },
                                onClick = { editingId = t.id; editingDate = t.date?.toString() },
                                onSwipeRight = if (t.date == tomorrow) null else { { vm.moveTo(t.id, tomorrow, t.date) } },
                                onSwipeLeft = {
                                    if (t.repeat != null) pendingDelete = t.id to t.date
                                    else vm.delete(t.id)
                                },
                            )
                        }
                    }
                    if (v == ListView.Today && doneToday > 0) item("done-footer") {
                        Text(
                            pluralStringResource(R.plurals.done_today_footer, doneToday, doneToday) + " →", fontSize = 12.sp, color = c.muted, textAlign = TextAlign.Center,
                            modifier = Modifier.animateItem().fillMaxWidth().padding(top = 18.dp)
                                .clickable { view = ListView.Done }.padding(10.dp),
                        )
                    }
                }
            }
            BottomNav(view, hasOverdue) { view = it }
        }

        val fabLift by animateDpAsState(if (snackbar.currentSnackbarData != null) 66.dp else 0.dp, tween(200), label = "fabLift")
        AnimatedVisibility(
            visible = view != ListView.Done,
            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 18.dp, bottom = 78.dp + fabLift),
            enter = scaleIn(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = scaleOut(tween(140)) + fadeOut(tween(140)),
        ) {
            val press = remember { MutableInteractionSource() }
            val pressed by press.collectIsPressedAsState()
            val scale by animateFloatAsState(if (pressed) 0.92f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "fab")
            Box(
                Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
                    .size(56.dp).shadow(10.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp))
                    .background(c.fab).clickable(interactionSource = press, indication = null) { quickAdd = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, stringResource(R.string.cd_add_task), tint = c.fabInk) }
        }

        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 70.dp)) { data ->
            Snackbar(
                data, shape = RoundedCornerShape(12.dp), containerColor = c.fab, contentColor = c.fabInk,
                actionColor = c.fabInk, modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        // Overlay tambah cepat di atas semua konten (ikut naik bersama keyboard).
        if (quickAdd) QuickAddSheet(
            defaultDate = if (view == ListView.Inbox) null else today,
            defaultRemind = settings.defaultRemind,
            onAdd = vm::add,
            onDismiss = { quickAdd = false },
        )
    }


    editingId?.let { id ->
        val t = open.find { it.id == id }
        val occDate = editingDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (t != null) EditSheet(
            task = t, today = today, defaultRemind = settings.defaultRemind,
            occurrenceDate = occDate,
            onSave = { updated, scope -> vm.save(updated, occDate, scope); editingId = null; editingDate = null },
            onDelete = { scope -> vm.delete(id, occDate, scope); editingId = null; editingDate = null },
            onDismiss = { editingId = null; editingDate = null },
        )
    }

    pendingDelete?.let { (id, occDate) ->
        RecurrenceScopeDialog(
            title = stringResource(R.string.scope_delete_title),
            onPick = { scope ->
                vm.delete(id, occDate, scope)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }

    if (showSettings) SettingsSheet(
        settings = settings,
        hasHistory = done.isNotEmpty(),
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
            Crossfade(title, animationSpec = tween(200), label = "title") { Text(it, style = SerifTitle, color = c.ink) }
            Crossfade(subtitle, animationSpec = tween(200), label = "subtitle") {
                Text(it, fontSize = 12.sp, color = c.muted, modifier = Modifier.padding(top = 4.dp))
            }
        }
        val doneTint by animateColorAsState(if (doneActive) c.accent else c.ink2, label = "doneTint")
        IconButton(onClick = onDone) { Icon(Icons.Outlined.TaskAlt, stringResource(R.string.cd_completed), tint = doneTint) }
        IconButton(onClick = onSettings) { Icon(Icons.Outlined.Tune, stringResource(R.string.cd_settings), tint = c.ink2) }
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
private fun BottomNav(view: ListView, hasOverdue: Boolean, onSelect: (ListView) -> Unit) {
    val c = Lekas.colors
    Column(Modifier.fillMaxWidth().background(c.bg)) {
        HorizontalDivider(color = c.line)
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().height(62.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NavItem(Icons.Outlined.Today, stringResource(R.string.view_today), view == ListView.Today, badge = hasOverdue && view != ListView.Today) { onSelect(ListView.Today) }
            NavItem(Icons.Outlined.CalendarMonth, stringResource(R.string.view_upcoming), view == ListView.Upcoming) { onSelect(ListView.Upcoming) }
            NavItem(Icons.Outlined.Inbox, stringResource(R.string.view_inbox), view == ListView.Inbox) { onSelect(ListView.Inbox) }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, on: Boolean, badge: Boolean = false, onClick: () -> Unit) {
    val c = Lekas.colors
    Column(
        Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val tint by animateColorAsState(if (on) c.ink else c.muted, tween(200), label = "navTint")
        val dot by animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.6f), label = "navDot")
        Box {
            Icon(icon, label, tint = tint, modifier = Modifier.size(22.dp))
            if (badge) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(c.over)
                )
            }
        }
        Text(label, fontSize = 10.5.sp, color = tint, fontWeight = if (on) FontWeight.Medium else FontWeight.Normal)
        Box(
            Modifier.padding(top = 2.dp).size(4.dp).graphicsLayer { scaleX = dot; scaleY = dot; alpha = dot }
                .clip(CircleShape).background(c.accent)
        )
    }
}

@Composable
private fun RescheduleSheet(today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val c = Lekas.colors
    val nextMonday = today.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val pick = { d: LocalDate -> scope.launch { state.hide() }.invokeOnCompletion { onPick(d) } }
    LekasModalSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 16.dp)) {
            Text(stringResource(R.string.resched_title), style = SerifTitle.copy(fontSize = 26.sp), color = c.ink)
            Text(stringResource(R.string.resched_body), fontSize = 12.5.sp, color = c.muted, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            FieldRow(Icons.Outlined.Today, stringResource(R.string.rel_today), Format.dayName(today.dayOfWeek)) { pick(today) }
            FieldRow(Icons.Outlined.CalendarMonth, stringResource(R.string.rel_tomorrow), Format.dayName(today.plusDays(1).dayOfWeek)) { pick(today.plusDays(1)) }
            FieldRow(Icons.Outlined.CalendarMonth, stringResource(R.string.next_week), Format.shortDate(nextMonday, today)) { pick(nextMonday) }
        }
    }
}
