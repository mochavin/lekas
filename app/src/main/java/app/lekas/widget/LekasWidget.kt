package app.lekas.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextDecoration
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.lekas.LekasApp
import app.lekas.R
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.ListView
import app.lekas.domain.TaskGroup
import app.lekas.domain.TaskLists
import app.lekas.reminders.Notifications
import app.lekas.ui.EditTaskActivity
import app.lekas.ui.QuickAddActivity
import app.lekas.ui.theme.ThemeMode
import app.lekas.ui.theme.lekasColors
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import androidx.glance.color.ColorProvider as DayNightColor

/** Tampilan yang bisa dipilih di widget. */
val WIDGET_VIEWS = listOf(ListView.Upcoming, ListView.Today, ListView.Inbox)

class LekasWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LekasApp
        val initialOpen = app.repo.openList()
        val initialSettings = app.settings.current()
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            // Data dibaca langsung dari database (Flow), jadi widget selalu ikut berubah tanpa perlu refresh manual.
            val open by app.repo.open.collectAsState(initialOpen)
            val settings by app.settings.flow.collectAsState(initialSettings)
            val view = currentState(ViewKey)?.let { n -> WIDGET_VIEWS.find { it.name == n } } ?: ListView.Upcoming
            val checking = currentState(CheckingKey).orEmpty()
            WidgetContent(appWidgetId, view, open, checking, settings, LocalDate.now(), LocalTime.now())
        }
    }

    companion object {
        val ViewKey = stringPreferencesKey("view")
        /** Tugas yang baru dicentang dan sedang menampilkan animasi centang. */
        val CheckingKey = stringSetPreferencesKey("checking")
        val TaskIdKey = ActionParameters.Key<Long>("taskId")
        val OccurrenceDateKey = ActionParameters.Key<String>("occurrenceDate")

        suspend fun refresh(context: Context) = LekasWidget().updateAll(context)
    }
}

class LekasWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LekasWidget()
}

/** Warna widget dari token yang sama dengan aplikasi, termasuk warna aksen pilihan. */
internal class WidgetColors(settings: Settings) {
    /** Faktor ukuran teks dari Pengaturan. */
    val k = settings.textScale.factor
    private val l = lekasColors(false, settings.accent)
    private val d = lekasColors(true, settings.accent)
    private val mode = settings.theme
    private fun p(light: Color, dark: Color): ColorProvider = when (mode) {
        ThemeMode.System -> DayNightColor(day = light, night = dark)
        ThemeMode.Light -> ColorProvider(light)
        ThemeMode.Dark -> ColorProvider(dark)
    }
    val surface = p(l.surface, d.surface)
    val ink = p(l.ink, d.ink)
    val ink2 = p(l.ink2, d.ink2)
    val muted = p(l.muted, d.muted)
    val faint = p(l.muted.copy(alpha = 0.4f), d.muted.copy(alpha = 0.4f))
    val line = p(l.line, d.line)
    val accent = p(l.accent, d.accent)
    val onAccent = p(l.bg, d.bg)
    val over = p(l.over, d.over)
}

private sealed interface WidgetItem {
    val id: Long
    data class Header(override val id: Long, val label: String, val muted: Boolean, val overdue: Boolean) : WidgetItem
    data class Item(override val id: Long, val task: Task, val timeOnly: Boolean) : WidgetItem
}

private fun widgetItemId(task: Task): Long {
    val dayOffset = task.date?.toEpochDay()?.mod(100_000L) ?: 0L
    return task.id * 100_000L + dayOffset
}

private fun widgetCheckKey(task: Task): String = "${task.id}:${task.date ?: ""}"

private fun widgetItems(view: ListView, open: List<Task>, today: LocalDate, taskOrder: List<TaskGroup>): List<WidgetItem> {
    var headerId = -1L
    return TaskLists.sections(view, open, emptyList(), today, days = 7, taskOrder = taskOrder).flatMap { s ->
        buildList {
            if (s.label.isNotEmpty()) add(WidgetItem.Header(headerId--, s.label, s.muted, s.overdue))
            s.tasks.forEach { add(WidgetItem.Item(widgetItemId(it), it, s.timeOnly)) }
        }
    }
}

@Composable
private fun WidgetContent(
    appWidgetId: Int,
    view: ListView,
    open: List<Task>,
    checking: Set<String>,
    settings: Settings,
    today: LocalDate,
    now: LocalTime,
) {
    val context = LocalContext.current
    val c = WidgetColors(settings)
    val rows = widgetItems(view, open, today, settings.taskOrder)

    Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(c.surface)) {
        Row(
            GlanceModifier.fillMaxWidth().padding(start = 6.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                GlanceModifier.defaultWeight().cornerRadius(12.dp).padding(horizontal = 10.dp, vertical = 6.dp).clickable(
                    actionStartActivity(
                        Intent(context, WidgetMenuActivity::class.java)
                            .setData(Uri.parse("lekas://widget/$appWidgetId"))
                            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            .putExtra(WidgetMenuActivity.EXTRA_CURRENT, view.name)
                    )
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(context.getString(view.title), style = TextStyle(color = c.accent, fontSize = (16f * c.k).sp, fontWeight = FontWeight.Bold))
                Image(
                    ImageProvider(R.drawable.ic_chevron_down), contentDescription = context.getString(R.string.widget_choose_view),
                    colorFilter = ColorFilter.tint(c.accent), modifier = GlanceModifier.size(20.dp).padding(start = 2.dp),
                )
            }
            Box(
                GlanceModifier.size(38.dp).cornerRadius(19.dp).background(c.accent).clickable(
                    actionStartActivity(
                        Intent(context, QuickAddActivity::class.java)
                            .putExtra(QuickAddActivity.EXTRA_INBOX, view == ListView.Inbox)
                    )
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_add), context.getString(R.string.cd_add_task), colorFilter = ColorFilter.tint(c.onAccent), modifier = GlanceModifier.size(20.dp))
            }
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))

        if (rows.isEmpty()) {
            Box(GlanceModifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    context.getString(if (view == ListView.Inbox) R.string.empty_inbox_title else R.string.empty_today_title),
                    style = TextStyle(color = c.muted, fontSize = (13f * c.k).sp),
                )
            }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(rows, itemId = { it.id }) { row ->
                    when (row) {
                        is WidgetItem.Header -> HeaderRow(row, c)
                        is WidgetItem.Item -> TaskRowW(row, widgetCheckKey(row.task) in checking, c, today, now)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderRow(h: WidgetItem.Header, c: WidgetColors) {
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                h.label, modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = if (h.muted) c.muted else c.ink2, fontSize = (12f * c.k).sp, fontWeight = if (h.muted) FontWeight.Normal else FontWeight.Medium),
            )
            if (h.overdue) Text(
                LocalContext.current.getString(R.string.action_reschedule),
                modifier = GlanceModifier.clickable(actionRunCallback<RescheduleOverdueAction>()),
                style = TextStyle(color = c.accent, fontSize = (12f * c.k).sp, fontWeight = FontWeight.Bold),
            )
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))
    }
}

@Composable
private fun TaskRowW(item: WidgetItem.Item, checked: Boolean, c: WidgetColors, today: LocalDate, now: LocalTime) {
    val context = LocalContext.current
    val t = item.task
    val desc = Format.descriptionPreview(t.description)
    val label = Format.dateLabel(t.date, t.time, today, item.timeOnly && t.date == today)
    val dlLabel = Format.deadlineLabel(t.deadlineDate, t.deadlineTime, today)
    val meta = listOfNotNull(
        label.ifEmpty { null },
        if (dlLabel.isNotEmpty()) "⚑ $dlLabel" else null,
        if (t.repeat != null) "↻" else null,
    ).joinToString("  ")
    val metaColor = when {
        checked -> c.muted
        TaskLists.isOverdue(t, today, now) || TaskLists.isDatePastDeadline(t) -> c.over
        t.date == today || TaskLists.isDeadlineDueToday(t, today) -> c.accent
        else -> c.muted
    }
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.Top) {
            Box(
                GlanceModifier.size(44.dp).clickable(
                    actionRunCallback<CompleteAction>(
                        actionParametersOf(
                            LekasWidget.TaskIdKey to t.id,
                            LekasWidget.OccurrenceDateKey to (t.date?.toString() ?: ""),
                        )
                    )
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(ImageProvider(R.drawable.ic_circle_fill), null, colorFilter = ColorFilter.tint(c.accent), modifier = GlanceModifier.size(22.dp))
                        Image(ImageProvider(R.drawable.ic_check_small), context.getString(R.string.msg_done), colorFilter = ColorFilter.tint(c.onAccent), modifier = GlanceModifier.size(22.dp))
                    }
                } else {
                    Image(ImageProvider(R.drawable.ic_circle), context.getString(R.string.cd_mark_done), colorFilter = ColorFilter.tint(c.muted), modifier = GlanceModifier.size(22.dp))
                }
            }
            Column(
                GlanceModifier.defaultWeight().padding(top = 11.dp, bottom = 10.dp).clickable(
                    actionStartActivity(
                        Intent(context, EditTaskActivity::class.java)
                            .setData(Notifications.taskUri(t.id))
                            .apply { t.date?.let { putExtra(EditTaskActivity.EXTRA_OCCURRENCE_DATE, it.toString()) } }
                    )
                ),
            ) {
                Text(
                    t.title, maxLines = 2,
                    style = TextStyle(
                        color = if (checked) c.muted else c.ink, fontSize = (14f * c.k).sp,
                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                )
                if (desc.isNotEmpty()) Text(
                    desc, maxLines = 1,
                    style = TextStyle(color = c.muted, fontSize = (11.5f * c.k).sp),
                )
                if (meta.isNotEmpty()) Text(meta, style = TextStyle(color = metaColor, fontSize = (11.5f * c.k).sp))
            }
            Spacer(GlanceModifier.width(2.dp))
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))
    }
}

/**
 * Centang dari widget: langsung tampilkan lingkaran terisi + coret (umpan balik instan),
 * jeda sebentar supaya terlihat, lalu simpan. Daftar ikut berubah lewat Flow database.
 */
class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[LekasWidget.TaskIdKey] ?: return
        val dateStr = parameters[LekasWidget.OccurrenceDateKey].orEmpty()
        val occDate = dateStr.takeIf { it.isNotEmpty() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val key = "$id:$dateStr"
        updateAppWidgetState(context, glanceId) { it[LekasWidget.CheckingKey] = it[LekasWidget.CheckingKey].orEmpty() + key }
        LekasWidget().update(context, glanceId)
        delay(450)
        (context.applicationContext as LekasApp).repo.complete(id, occDate)
        updateAppWidgetState(context, glanceId) { it[LekasWidget.CheckingKey] = it[LekasWidget.CheckingKey].orEmpty() - key }
        LekasWidget().update(context, glanceId)
    }
}

class RescheduleOverdueAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        (context.applicationContext as LekasApp).repo.rescheduleOverdue(LocalDate.now())
    }
}
