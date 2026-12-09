package app.lekas.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.lekas.data.Settings
import app.lekas.data.Task
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Menjadwalkan alarm untuk pengingat tugas, tenggat, dan ringkasan pagi. */
object ReminderScheduler {
    const val ACTION_REMIND = "app.lekas.REMIND"
    const val ACTION_DEADLINE_REMIND = "app.lekas.DEADLINE_REMIND"
    const val ACTION_SNOOZE_FIRE = "app.lekas.SNOOZE_FIRE"
    const val ACTION_DONE = "app.lekas.DONE"
    const val ACTION_SNOOZE = "app.lekas.SNOOZE"
    const val ACTION_MORNING = "app.lekas.MORNING"

    private fun am(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun pending(context: Context, action: String, id: Long?): PendingIntent =
        PendingIntent.getBroadcast(
            context, 0,
            Intent(context, ReminderReceiver::class.java).setAction(action)
                .apply { if (id != null) data = Notifications.taskUri(id) },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    fun triggerAt(task: Task): Long? {
        if (task.done) return null
        val date = task.date ?: return null
        val time = task.time ?: return null
        val minutes = task.remindMinutes ?: return null
        return LocalDateTime.of(date, time).minusMinutes(minutes.toLong())
            .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun deadlineTriggerAt(
        task: Task,
        defaultRemindMinutes: Int? = null,
        morningTime: LocalTime = LocalTime.of(8, 0),
    ): Long? {
        if (task.done || task.repeat != null) return null
        val dlDate = task.deadlineDate ?: return null
        val dt = if (task.deadlineTime != null) {
            val minutes = (task.remindMinutes ?: defaultRemindMinutes ?: 0).toLong()
            LocalDateTime.of(dlDate, task.deadlineTime).minusMinutes(minutes)
        } else {
            LocalDateTime.of(dlDate.minusDays(1), morningTime)
        }
        return dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    fun schedule(
        context: Context,
        task: Task,
        defaultRemindMinutes: Int? = null,
        morningTime: LocalTime = LocalTime.of(8, 0),
    ) {
        val p = pending(context, ACTION_REMIND, task.id)
        val pDl = pending(context, ACTION_DEADLINE_REMIND, task.id)
        am(context).cancel(p)
        am(context).cancel(pDl)
        if (task.done) Notifications.cancel(context, task.id)
        val now = System.currentTimeMillis()
        val at = triggerAt(task)
        if (at != null && at > now) setExact(context, at, p)
        val dlAt = deadlineTriggerAt(task, defaultRemindMinutes, morningTime)
        if (dlAt != null && dlAt > now && dlAt != at) setExact(context, dlAt, pDl)
    }

    fun cancel(context: Context, id: Long) {
        am(context).cancel(pending(context, ACTION_REMIND, id))
        am(context).cancel(pending(context, ACTION_DEADLINE_REMIND, id))
        am(context).cancel(pending(context, ACTION_SNOOZE_FIRE, id))
        Notifications.cancel(context, id)
    }

    fun snooze(context: Context, id: Long, minutes: Long = 10) {
        Notifications.cancel(context, id)
        setExact(context, System.currentTimeMillis() + minutes * 60_000, pending(context, ACTION_SNOOZE_FIRE, id))
    }

    fun scheduleMorning(context: Context, settings: Settings) {
        val p = pending(context, ACTION_MORNING, null)
        am(context).cancel(p)
        if (!settings.morningSummary) return
        var at = LocalDate.now().atTime(settings.morningTime)
        if (!at.isAfter(LocalDateTime.now())) at = at.plusDays(1)
        setExact(context, at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), p)
    }

    fun rescheduleAll(context: Context, open: List<Task>, settings: Settings = Settings()) =
        open.forEach { schedule(context, it, settings.defaultRemind, settings.morningTime) }

    private fun setExact(context: Context, at: Long, p: PendingIntent) {
        val am = am(context)
        try {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, p)
        }
    }
}
