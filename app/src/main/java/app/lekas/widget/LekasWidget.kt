package app.lekas.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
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
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.lekas.LekasApp
import app.lekas.R
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.ListView
import app.lekas.domain.TaskLists
import app.lekas.reminders.Notifications
import app.lekas.ui.MainActivity
import app.lekas.ui.QuickAddActivity
import app.lekas.ui.theme.ThemeMode
import app.lekas.ui.theme.lekasColors
import java.time.LocalDate
import java.time.LocalTime
import androidx.glance.color.ColorProvider as DayNightColor

/** Tampilan yang bisa dipilih di widget (ketuk judul untuk berganti). */
private val WIDGET_VIEWS = listOf(ListView.Upcoming, ListView.Today, ListView.Inbox)

class LekasWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LekasApp
        val open = app.repo.openList()
        val settings = app.settings.current()
        val today = LocalDate.now()
        val now = LocalTime.now()
        provideContent {
            val view = currentState(ViewKey)?.let { n -> WIDGET_VIEWS.find { it.name == n } } ?: ListView.Upcoming
            WidgetContent(view, open, settings, today, now)
        }
    }

    companion object {
        val ViewKey = stringPreferencesKey("view")
        val TaskIdKey = ActionParameters.Key<Long>("taskId")

        suspend fun refresh(context: Context) = LekasWidget().updateAll(context)
    }
}

class LekasWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LekasWidget()
}

/** Warna widget dari token yang sama dengan aplikasi (termasuk warna aksen pilihan). */
private class WidgetColors(settings: Settings) {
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
    val line = p(l.line, d.line)
    val accent = p(l.accent, d.accent)
    val over = p(l.over, d.over)
    val fab = p(l.fab, d.fab)
    val fabInk = p(l.fabInk, d.fabInk)
}

private sealed interface WidgetItem {
    val id: Long
    data class Header(override val id: Long, val label: String, val muted: Boolean, val overdue: Boolean) : WidgetItem
    data class Item(override val id: Long, val task: Task, val timeOnly: Boolean) : WidgetItem
}

private fun widgetItems(view: ListView, open: List<Task>, today: LocalDate): List<WidgetItem> {
    var headerId = -1L
    return TaskLists.sections(view, open, emptyList(), today, days = 7).flatMap { s ->
        buildList {
            if (s.label.isNotEmpty()) add(WidgetItem.Header(headerId--, s.label, s.muted, s.overdue))
            s.tasks.forEach { add(WidgetItem.Item(it.id, it, s.timeOnly)) }
        }
    }
}

@Composable
private fun WidgetContent(view: ListView, open: List<Task>, settings: Settings, today: LocalDate, now: LocalTime) {
    val context = LocalContext.current
    val c = WidgetColors(settings)
    val rows = widgetItems(view, open, today)

    Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(c.surface)) {
        Row(
            GlanceModifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                GlanceModifier.defaultWeight().clickable(actionRunCallback<CycleViewAction>()),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(view.title, style = TextStyle(color = c.ink, fontSize = 15.sp, fontWeight = FontWeight.Medium))
                Image(
                    ImageProvider(R.drawable.ic_chevron_down), contentDescription = "Ganti tampilan",
                    colorFilter = ColorFilter.tint(c.accent), modifier = GlanceModifier.size(18.dp).padding(start = 2.dp),
                )
            }
            Box(
                GlanceModifier.size(36.dp).cornerRadius(18.dp).background(c.fab).clickable(
                    actionStartActivity(
                        Intent(context, QuickAddActivity::class.java)
                            .putExtra(QuickAddActivity.EXTRA_INBOX, view == ListView.Inbox)
                    )
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_add), "Tambah tugas", colorFilter = ColorFilter.tint(c.fabInk), modifier = GlanceModifier.size(20.dp))
            }
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))

        if (rows.isEmpty()) {
            Box(GlanceModifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                Text(
                    if (view == ListView.Inbox) "Inbox kosong." else "Semua beres.",
                    style = TextStyle(color = c.muted, fontSize = 13.sp),
                )
            }
        } else {
            LazyColumn(GlanceModifier.fillMaxSize()) {
                items(rows, itemId = { it.id }) { row ->
                    when (row) {
                        is WidgetItem.Header -> HeaderRow(row, c)
                        is WidgetItem.Item -> TaskRowW(row, c, today, now)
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
                style = TextStyle(color = if (h.muted) c.muted else c.ink2, fontSize = 12.sp, fontWeight = if (h.muted) FontWeight.Normal else FontWeight.Medium),
            )
            if (h.overdue) Text(
                "Jadwalkan ulang",
                modifier = GlanceModifier.clickable(actionRunCallback<RescheduleOverdueAction>()),
                style = TextStyle(color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.Medium),
            )
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))
    }
}

@Composable
private fun TaskRowW(item: WidgetItem.Item, c: WidgetColors, today: LocalDate, now: LocalTime) {
    val context = LocalContext.current
    val t = item.task
    val label = Format.dateLabel(t.date, t.time, today, item.timeOnly)
    val meta = listOfNotNull(label.ifEmpty { null }, if (t.repeat != null) "↻" else null).joinToString("  ")
    val metaColor = when {
        TaskLists.isOverdue(t, today, now) -> c.over
        t.date == today -> c.accent
        else -> c.muted
    }
    Column(GlanceModifier.fillMaxWidth()) {
        Row(GlanceModifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp), verticalAlignment = Alignment.Top) {
            Box(
                GlanceModifier.size(44.dp).clickable(
                    actionRunCallback<CompleteAction>(actionParametersOf(LekasWidget.TaskIdKey to t.id))
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(ImageProvider(R.drawable.ic_circle), "Selesai", colorFilter = ColorFilter.tint(c.muted), modifier = GlanceModifier.size(21.dp))
            }
            Column(
                GlanceModifier.defaultWeight().padding(top = 11.dp, bottom = 10.dp).clickable(
                    actionStartActivity(
                        Intent(context, MainActivity::class.java).setData(Notifications.taskUri(t.id))
                            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    )
                ),
            ) {
                Text(t.title, style = TextStyle(color = c.ink, fontSize = 14.sp), maxLines = 2)
                if (meta.isNotEmpty()) Text(meta, style = TextStyle(color = metaColor, fontSize = 11.5.sp))
            }
        }
        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))
    }
}

class CompleteAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[LekasWidget.TaskIdKey] ?: return
        (context.applicationContext as LekasApp).repo.complete(id)
    }
}

class CycleViewAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { prefs ->
            val cur = WIDGET_VIEWS.indexOfFirst { it.name == prefs[LekasWidget.ViewKey] }.coerceAtLeast(0)
            prefs[LekasWidget.ViewKey] = WIDGET_VIEWS[(cur + 1) % WIDGET_VIEWS.size].name
        }
        LekasWidget().update(context, glanceId)
    }
}

class RescheduleOverdueAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        (context.applicationContext as LekasApp).repo.rescheduleOverdue(LocalDate.now())
    }
}
