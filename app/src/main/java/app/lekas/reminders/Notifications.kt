package app.lekas.reminders

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.lekas.R
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.TaskGroup
import app.lekas.domain.TaskLists
import app.lekas.ui.MainActivity
import java.time.LocalDate

object Notifications {
    const val CHANNEL_REMINDERS = "reminders"
    const val CHANNEL_SUMMARY = "summary"
    private const val SUMMARY_ID = -1

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, context.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_HIGH)
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SUMMARY, context.getString(R.string.channel_summary), NotificationManager.IMPORTANCE_DEFAULT)
        )
    }

    private fun allowed(context: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun taskUri(id: Long): Uri = Uri.parse("lekas://task/$id")

    private fun openApp(context: Context, data: Uri?, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context, requestCode,
            Intent(context, MainActivity::class.java).setData(data)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun action(context: Context, action: String, id: Long): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action).setData(taskUri(id)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    @SuppressLint("MissingPermission")
    fun showReminder(context: Context, task: Task, isDeadline: Boolean = false) {
        if (!allowed(context)) return
        val today = LocalDate.now()
        val meta = if (isDeadline && task.deadlineDate != null) {
            listOfNotNull(
                context.getString(R.string.notif_deadline_prefix, Format.deadlineLabel(task.deadlineDate, task.deadlineTime, today)),
            ).joinToString(" · ")
        } else {
            listOfNotNull(
                Format.dateLabel(task.date, task.time, today).ifEmpty { null },
                task.deadlineDate?.let { context.getString(R.string.notif_deadline_prefix, Format.deadlineLabel(it, task.deadlineTime, today)) },
                task.repeat?.let(Format::repeatLabel),
            ).joinToString(" · ")
        }
        val desc = task.description.trim()
        val collapsed = listOfNotNull(meta.ifEmpty { null }, Format.descriptionPreview(desc).ifEmpty { null }).joinToString(" · ")
        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(task.title)
            .setContentText(collapsed)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, taskUri(task.id), task.id.toInt()))
            .addAction(0, context.getString(R.string.notif_done), action(context, ReminderScheduler.ACTION_DONE, task.id))
            .addAction(0, context.getString(R.string.notif_snooze), action(context, ReminderScheduler.ACTION_SNOOZE, task.id))
        if (desc.isNotEmpty()) {
            builder.setStyle(
                NotificationCompat.BigTextStyle().bigText(listOfNotNull(meta.ifEmpty { null }, desc).joinToString("\n"))
            )
        }
        runCatching { NotificationManagerCompat.from(context).notify(task.id.toInt(), builder.build()) }
    }

    @SuppressLint("MissingPermission")
    fun showSummary(context: Context, open: List<Task>, taskOrder: List<TaskGroup> = TaskGroup.DEFAULT) {
        if (!allowed(context)) return
        val today = LocalDate.now()
        val overdue = open.count { TaskLists.isOverdueDay(it, today) }
        val todays = open.filter { !TaskLists.isOverdueDay(it, today) && (it.date == today || TaskLists.isDeadlineDueToday(it, today)) }
            .sortedWith(TaskLists.comparator(taskOrder))
        val dueCount = todays.count { TaskLists.isDeadlineDueToday(it, today) }
        if (todays.isEmpty() && overdue == 0) return
        val title = buildString {
            append(
                if (todays.isEmpty()) context.getString(R.string.summary_none)
                else context.resources.getQuantityString(R.plurals.summary_tasks, todays.size, todays.size)
            )
            if (dueCount > 0) append(context.getString(R.string.summary_deadlines, dueCount))
            if (overdue > 0) append(context.getString(R.string.summary_overdue, overdue))
        }
        val style = NotificationCompat.InboxStyle()
        todays.take(6).forEach { t ->
            val timePart = t.time?.let(Format::hm)
            val dlPart = if (TaskLists.isDeadlineDueToday(t, today)) "⚑ ${Format.deadlineLabel(t.deadlineDate, t.deadlineTime, today)}" else null
            style.addLine(listOfNotNull(timePart, t.title, dlPart).joinToString("  "))
        }
        val n = NotificationCompat.Builder(context, CHANNEL_SUMMARY)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(title)
            .setContentText(todays.joinToString(", ") { it.title })
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openApp(context, null, SUMMARY_ID))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(SUMMARY_ID, n) }
    }

    fun cancel(context: Context, id: Long) = NotificationManagerCompat.from(context).cancel(id.toInt())
}
