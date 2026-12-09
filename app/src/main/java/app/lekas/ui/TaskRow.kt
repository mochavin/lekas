package app.lekas.ui

import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.data.Task
import app.lekas.domain.Format
import app.lekas.domain.TaskLists
import app.lekas.ui.theme.Lekas
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

@Composable
fun TaskRow(
    task: Task,
    today: LocalDate,
    now: LocalTime,
    timeOnly: Boolean,
    modifier: Modifier = Modifier,
    background: Color = Lekas.colors.bg,
    onCheck: () -> Unit,
    onClick: () -> Unit,
    onSwipeRight: (() -> Unit)? = null,
    onSwipeLeft: (() -> Unit)? = null,
) {
    val c = Lekas.colors
    var checking by remember(task.id, task.date) { mutableStateOf(false) }
    val check by rememberUpdatedState(onCheck)
    LaunchedEffect(checking) {
        if (checking) { delay(380); check() }
    }
    val done = task.done || checking
    var expanded by remember(task.id, task.done) { mutableStateOf(false) }
    val canExpandDone = task.done && task.description.isNotBlank()
    val haptic = LocalHapticFeedback.current
    val titleColor by animateColorAsState(if (done) c.muted else c.ink, tween(200), label = "title")

    val content: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().background(background)
                .clickable(enabled = !task.done || canExpandDone) {
                    if (task.done) expanded = !expanded else onClick()
                }
                .padding(start = 10.dp, end = 18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            CheckCircle(done, onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                if (task.done) onCheck() else if (!checking) checking = true
            }, modifier = Modifier.padding(top = 2.dp))
            Column(Modifier.weight(1f).padding(top = 11.dp, bottom = 11.dp, start = 2.dp)) {
                Text(
                    task.title, fontSize = 15.sp, lineHeight = 20.sp,
                    color = titleColor,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
                val desc = remember(task.description, task.done, expanded) {
                    if (task.done && expanded) task.description.trim() else Format.descriptionPreview(task.description)
                }
                if (desc.isNotEmpty()) {
                    Text(
                        desc,
                        fontSize = 12.5.sp,
                        lineHeight = 17.sp,
                        color = c.muted,
                        maxLines = if (task.done && expanded) Int.MAX_VALUE else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Meta(task, today, now, timeOnly)
            }
        }
    }

    Column(modifier) {
        if ((onSwipeRight != null || onSwipeLeft != null) && !task.done) {
            val right by rememberUpdatedState(onSwipeRight)
            val left by rememberUpdatedState(onSwipeLeft)
            val state = rememberSwipeToDismissBoxState(positionalThreshold = { it * 0.35f })
            LaunchedEffect(state.targetValue) {
                if (state.targetValue != SwipeToDismissBoxValue.Settled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            LaunchedEffect(state.currentValue) {
                when (state.currentValue) {
                    SwipeToDismissBoxValue.StartToEnd -> { right?.invoke(); state.snapTo(SwipeToDismissBoxValue.Settled) }
                    SwipeToDismissBoxValue.EndToStart -> { left?.invoke(); state.snapTo(SwipeToDismissBoxValue.Settled) }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
            SwipeToDismissBox(
                state = state,
                enableDismissFromStartToEnd = onSwipeRight != null,
                enableDismissFromEndToStart = onSwipeLeft != null,
                backgroundContent = {
                    val toLeft = state.dismissDirection == SwipeToDismissBoxValue.EndToStart
                    Box(
                        Modifier.fillMaxSize().background(if (toLeft) c.over else c.accent).padding(horizontal = 22.dp),
                        contentAlignment = if (toLeft) Alignment.CenterEnd else Alignment.CenterStart,
                    ) {
                        Text(if (toLeft) stringResource(R.string.swipe_delete) else stringResource(R.string.swipe_tomorrow), color = c.bg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                },
            ) { content() }
        } else content()
        HorizontalDivider(color = c.line)
    }
}

@Composable
private fun Meta(task: Task, today: LocalDate, now: LocalTime, timeOnly: Boolean) {
    val c = Lekas.colors
    if (task.done) {
        val at = task.doneAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime() }
        val dlDone = Format.deadlineLabel(task.deadlineDate, task.deadlineTime, today)
        Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (at != null) MetaItem(Icons.Rounded.Check, stringResource(R.string.done_at, Format.hm(at)), c.muted)
            if (task.date != null) MetaItem(Icons.Outlined.CalendarToday, Format.dateLabel(task.date, task.time, today), c.muted)
            if (dlDone.isNotEmpty()) MetaItem(Icons.Outlined.Flag, dlDone, c.muted)
        }
        return
    }
    val label = Format.dateLabel(task.date, task.time, today, timeOnly && task.date == today)
    val dlLabel = Format.deadlineLabel(task.deadlineDate, task.deadlineTime, today)
    val hasRemind = task.time != null && task.remindMinutes != null
    if (label.isEmpty() && dlLabel.isEmpty() && task.repeat == null && !hasRemind) return
    val dateOverdue = task.date != null && (task.date < today || (task.date == today && task.time != null && task.time < now))
    val dateColor = when {
        dateOverdue -> c.over
        task.date == today -> c.accent
        else -> c.muted
    }
    val dlColor = when {
        TaskLists.isDeadlineOverdue(task, today, now) || TaskLists.isDatePastDeadline(task) -> c.over
        TaskLists.isDeadlineDueToday(task, today) -> c.accent
        else -> c.muted
    }
    Row(
        Modifier.padding(top = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (label.isNotEmpty()) MetaItem(Icons.Outlined.CalendarToday, label, dateColor)
        if (dlLabel.isNotEmpty()) MetaItem(Icons.Outlined.Flag, dlLabel, dlColor)
        task.repeat?.let { MetaItem(Icons.Rounded.Repeat, if (timeOnly) "" else Format.repeatLabel(it), c.muted) }
        if (hasRemind) MetaItem(Icons.Outlined.NotificationsNone, Format.remindShort(task.remindMinutes!!), c.muted)
    }
}
