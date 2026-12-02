package app.lekas.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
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
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import app.lekas.LekasApp
import app.lekas.R
import app.lekas.data.Settings
import app.lekas.data.Task
import app.lekas.domain.CalendarCell
import app.lekas.domain.CalendarDot
import app.lekas.domain.CalendarGrid
import app.lekas.domain.Format
import app.lekas.ui.MainActivity
import app.lekas.ui.QuickAddActivity
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class CalendarWidget : GlanceAppWidget() {
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as LekasApp
        val initialOpen = app.repo.openList()
        val initialDone = app.repo.doneList()
        val initialSettings = app.settings.current()
        provideContent {
            val open by app.repo.open.collectAsState(initialOpen)
            val done by app.repo.done.collectAsState(initialDone)
            val settings by app.settings.flow.collectAsState(initialSettings)
            val today = LocalDate.now()
            val now = LocalTime.now()
            val currentMonth = YearMonth.from(today)
            val displayedMonth = currentState(MonthKey)
                ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                ?: currentMonth
            CalendarWidgetContent(displayedMonth, currentMonth, open, done, settings, today, now)
        }
    }

    companion object {
        val MonthKey = stringPreferencesKey("month")
        val DeltaKey = ActionParameters.Key<Int>("delta")

        suspend fun refresh(context: Context) = CalendarWidget().updateAll(context)
    }
}

class CalendarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalendarWidget()
}

@Composable
private fun CalendarWidgetContent(
    month: YearMonth,
    currentMonth: YearMonth,
    open: List<Task>,
    done: List<Task>,
    settings: Settings,
    today: LocalDate,
    now: LocalTime,
) {
    val context = LocalContext.current
    val c = WidgetColors(settings)
    val weeks = CalendarGrid.monthWeeks(month, open, today, now, done = done)
    val isCurrentMonth = month == currentMonth

    Column(GlanceModifier.fillMaxSize().cornerRadius(24.dp).background(c.surface)) {
        // Header: judul bulan + navigasi < > + tombol Quick Add
        Row(
            GlanceModifier.fillMaxWidth().padding(start = 8.dp, end = 10.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val titleAction = if (isCurrentMonth) {
                actionStartActivity(Intent(context, MainActivity::class.java))
            } else {
                actionRunCallback<ResetMonthAction>()
            }
            Box(
                GlanceModifier.defaultWeight().cornerRadius(10.dp).padding(horizontal = 8.dp, vertical = 4.dp)
                    .clickable(titleAction),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    Format.monthYear(month),
                    maxLines = 1,
                    style = TextStyle(
                        color = c.accent,
                        fontSize = (15f * c.k).sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            NavButton(
                icon = R.drawable.ic_chevron_left,
                contentDescription = context.getString(R.string.cd_prev_month),
                delta = -1,
                c = c,
            )
            NavButton(
                icon = R.drawable.ic_chevron_right,
                contentDescription = context.getString(R.string.cd_next_month),
                delta = 1,
                c = c,
            )
            Spacer(GlanceModifier.width(4.dp))
            Box(
                GlanceModifier.size(32.dp).cornerRadius(16.dp).background(c.accent).clickable(
                    actionStartActivity(Intent(context, QuickAddActivity::class.java))
                ),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    ImageProvider(R.drawable.ic_add),
                    context.getString(R.string.cd_add_task),
                    colorFilter = ColorFilter.tint(c.onAccent),
                    modifier = GlanceModifier.size(18.dp),
                )
            }
        }

        Spacer(GlanceModifier.fillMaxWidth().height(1.dp).background(c.line))

        // Baris nama hari (Sen–Min)
        Row(
            GlanceModifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CalendarGrid.WEEKDAYS.forEach { day ->
                Box(GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(
                        Format.shortDayName(day),
                        maxLines = 1,
                        style = TextStyle(
                            color = c.muted,
                            fontSize = (10.5f * c.k).sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center,
                        ),
                    )
                }
            }
        }

        // Grid tanggal (5 atau 6 baris)
        Column(GlanceModifier.fillMaxWidth().defaultWeight().padding(start = 6.dp, end = 6.dp, bottom = 8.dp)) {
            weeks.forEach { week ->
                Row(
                    GlanceModifier.fillMaxWidth().defaultWeight(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    week.forEach { cell ->
                        CalendarDayCell(
                            cell = cell,
                            isToday = cell.date == today,
                            c = c,
                            modifier = GlanceModifier.defaultWeight().fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NavButton(icon: Int, contentDescription: String, delta: Int, c: WidgetColors) {
    Box(
        GlanceModifier.size(32.dp).cornerRadius(16.dp).clickable(
            actionRunCallback<ShiftMonthAction>(actionParametersOf(CalendarWidget.DeltaKey to delta))
        ),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            ImageProvider(icon),
            contentDescription = contentDescription,
            colorFilter = ColorFilter.tint(c.ink2),
            modifier = GlanceModifier.size(18.dp),
        )
    }
}

@Composable
private fun CalendarDayCell(
    cell: CalendarCell,
    isToday: Boolean,
    c: WidgetColors,
    modifier: GlanceModifier,
) {
    val context = LocalContext.current
    val dayIntent = Intent(context, CalendarDayActivity::class.java)
        .setData(Uri.parse("lekas://calendar/day/${cell.date}"))
        .putExtra(CalendarDayActivity.EXTRA_DATE, cell.date.toString())

    Column(
        modifier.cornerRadius(10.dp).clickable(actionStartActivity(dayIntent)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val numberColor = when {
            isToday -> c.onAccent
            cell.inMonth -> c.ink
            else -> c.faint
        }
        val circleModifier = if (isToday) {
            GlanceModifier.size(24.dp).cornerRadius(12.dp).background(c.accent)
        } else {
            GlanceModifier.size(24.dp)
        }
        Box(circleModifier, contentAlignment = Alignment.Center) {
            Text(
                cell.date.dayOfMonth.toString(),
                maxLines = 1,
                style = TextStyle(
                    color = numberColor,
                    fontSize = (12f * c.k).sp,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                ),
            )
        }
        Row(
            GlanceModifier.height(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            cell.dots.forEachIndexed { idx, dot ->
                if (idx > 0) Spacer(GlanceModifier.width(2.dp))
                CalendarDotIcon(dot = dot, c = c)
            }
        }
    }
}

@Composable
private fun CalendarDotIcon(dot: CalendarDot, c: WidgetColors) {
    when (dot) {
        CalendarDot.Overdue -> Image(
            ImageProvider(R.drawable.ic_dot),
            contentDescription = null,
            colorFilter = ColorFilter.tint(c.over),
            modifier = GlanceModifier.size(5.dp),
        )
        CalendarDot.Regular -> Image(
            ImageProvider(R.drawable.ic_dot),
            contentDescription = null,
            colorFilter = ColorFilter.tint(c.accent),
            modifier = GlanceModifier.size(5.dp),
        )
        is CalendarDot.Recurring -> if (dot.isPartial) {
            val sliceRes = when {
                dot.progress < 0.375f -> R.drawable.ic_dot_quarter
                dot.progress < 0.625f -> R.drawable.ic_dot_half
                else -> R.drawable.ic_dot_three_quarters
            }
            Box(GlanceModifier.size(5.dp), contentAlignment = Alignment.Center) {
                Image(
                    ImageProvider(R.drawable.ic_dot),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(c.faint),
                    modifier = GlanceModifier.size(5.dp),
                )
                Image(
                    ImageProvider(sliceRes),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(c.accent),
                    modifier = GlanceModifier.size(5.dp),
                )
            }
        } else {
            Image(
                ImageProvider(R.drawable.ic_dot),
                contentDescription = null,
                colorFilter = ColorFilter.tint(c.muted),
                modifier = GlanceModifier.size(5.dp),
            )
        }
    }
}

class ShiftMonthAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val delta = parameters[CalendarWidget.DeltaKey] ?: return
        val currentMonth = YearMonth.now()
        updateAppWidgetState(context, glanceId) { prefs ->
            val base = prefs[CalendarWidget.MonthKey]
                ?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                ?: currentMonth
            val next = base.plusMonths(delta.toLong())
            if (next == currentMonth) prefs.remove(CalendarWidget.MonthKey)
            else prefs[CalendarWidget.MonthKey] = next.toString()
        }
        CalendarWidget().update(context, glanceId)
    }
}

class ResetMonthAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs.remove(CalendarWidget.MonthKey)
        }
        CalendarWidget().update(context, glanceId)
    }
}
