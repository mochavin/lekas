package app.lekas.widget

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.lekas.LekasApp
import app.lekas.R
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.domain.CalendarGrid
import app.lekas.domain.Format
import app.lekas.reminders.Notifications
import app.lekas.ui.EditTaskActivity
import app.lekas.ui.QuickAddActivity
import app.lekas.ui.SheetCornerRadius
import app.lekas.ui.SheetShape
import app.lekas.ui.SyncSystemBars
import app.lekas.ui.TaskRow
import app.lekas.ui.topSheetBorder
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.LekasTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Overlay ringkas di atas home screen saat tanggal di widget kalender diketuk. */
class CalendarDayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LekasApp
        val date = intent.getStringExtra(EXTRA_DATE)
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: LocalDate.now()

        setContent {
            val open by app.repo.open.collectAsStateWithLifecycle(emptyList())
            val settings by app.settings.flow.collectAsStateWithLifecycle(Settings())
            val today = LocalDate.now()
            val now = LocalTime.now()
            val tasks = remember(date, open, today, settings.taskOrder) {
                CalendarGrid.tasksForDate(date, open, today, settings.taskOrder)
            }
            LekasTheme(settings.theme, settings.accent, settings.textScale) {
                SyncSystemBars()
                CalendarDaySheet(
                    date = date,
                    today = today,
                    now = now,
                    tasks = tasks,
                    onCheck = { t -> app.appScope.launch { app.repo.complete(t.id, t.date) } },
                    onEdit = { t ->
                        startActivity(
                            Intent(this@CalendarDayActivity, EditTaskActivity::class.java)
                                .setData(Notifications.taskUri(t.id))
                                .apply { t.date?.let { putExtra(EditTaskActivity.EXTRA_OCCURRENCE_DATE, it.toString()) } }
                        )
                    },
                    onAdd = {
                        startActivity(
                            Intent(this@CalendarDayActivity, QuickAddActivity::class.java)
                                .putExtra(QuickAddActivity.EXTRA_DATE, date.toString())
                        )
                    },
                    onDismiss = { finish() },
                )
            }
        }
    }

    companion object {
        const val EXTRA_DATE = "date"
    }
}

@Composable
private fun CalendarDaySheet(
    date: LocalDate,
    today: LocalDate,
    now: LocalTime,
    tasks: List<Task>,
    onCheck: (Task) -> Unit,
    onEdit: (Task) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Lekas.colors
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    var closing by remember { mutableStateOf(false) }
    fun close() {
        if (closing) return
        closing = true
        visible.targetState = false
    }
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (closing && visible.isIdle && !visible.currentState) onDismiss()
    }
    BackHandler { close() }

    val header = remember(date, today) {
        val base = Format.dayHeader(date, today)
        if (date.year != today.year) "$base ${date.year}" else base
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(180))) {
            Box(
                Modifier.fillMaxSize()
                    .background(c.scrim)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close() }
            )
        }
        AnimatedVisibility(
            visible,
            modifier = Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars),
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
                    .padding(top = 10.dp, bottom = 14.dp)
            ) {
                Box(
                    Modifier.align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(c.sheetBorder)
                )
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        header,
                        modifier = Modifier.weight(1f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (date == today) c.accent else c.ink,
                    )
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(c.fab)
                            .clickable(onClick = onAdd)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = c.fabInk, modifier = Modifier.size(16.dp))
                        Text(stringResource(R.string.qa_add), color = c.fabInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider(color = c.line)
                if (tasks.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(stringResource(R.string.calendar_empty_day), color = c.muted, fontSize = 13.5.sp)
                    }
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(tasks, key = { "${it.id}:${it.date}" }) { task ->
                            TaskRow(
                                task = task,
                                today = today,
                                now = now,
                                timeOnly = !date.isBefore(today),
                                background = c.sheet,
                                onCheck = { onCheck(task) },
                                onClick = { onEdit(task) },
                            )
                        }
                    }
                }
                Spacer(Modifier.size(2.dp))
            }
        }
    }
}
