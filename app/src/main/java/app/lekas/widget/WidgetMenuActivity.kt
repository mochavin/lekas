package app.lekas.widget

import app.lekas.R
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import android.appwidget.AppWidgetManager
import android.graphics.Rect
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.lekas.LekasApp
import app.lekas.data.Settings
import app.lekas.domain.ListView
import app.lekas.ui.SyncSystemBars
import app.lekas.ui.theme.Lekas
import app.lekas.ui.theme.LekasTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Menu dropdown kecil di atas home screen untuk memilih tampilan widget. */
class WidgetMenuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as LekasApp
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val current = intent.getStringExtra(EXTRA_CURRENT)
        val anchor = intent.sourceBounds
        setContent {
            val settings by app.settings.flow.collectAsStateWithLifecycle(Settings())
            LekasTheme(settings.theme, settings.accent, settings.textScale) {
                SyncSystemBars()
                WidgetMenu(anchor, current, onPick = { pick(widgetId, it) }, onDismiss = { finish() })
            }
        }
    }

    private fun pick(widgetId: Int, view: ListView) {
        lifecycleScope.launch {
            runCatching {
                val gid = GlanceAppWidgetManager(this@WidgetMenuActivity).getGlanceIdBy(widgetId)
                updateAppWidgetState(this@WidgetMenuActivity, gid) { it[LekasWidget.ViewKey] = view.name }
                LekasWidget().update(this@WidgetMenuActivity, gid)
            }
            finish()
        }
    }

    companion object {
        const val EXTRA_CURRENT = "current"
    }
}

@Composable
private fun WidgetMenu(anchor: Rect?, current: String?, onPick: (ListView) -> Unit, onDismiss: () -> Unit) {
    val c = Lekas.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }
    fun close(then: () -> Unit) {
        if (!visible.targetState) return
        visible.targetState = false
        scope.launch { delay(120); then() }
    }
    BackHandler { close(onDismiss) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        AnimatedVisibility(visibleState = visible, enter = fadeIn(tween(140)), exit = fadeOut(tween(110))) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = if (c.isDark) 0.45f else 0.20f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) { close(onDismiss) }
            )
        }
        val menuWidth = 220.dp
        val x = with(density) { (anchor?.left ?: 0).toDp() }.coerceIn(12.dp, (maxWidth - menuWidth - 12.dp).coerceAtLeast(12.dp))
        val y = anchor?.let { with(density) { it.bottom.toDp() } + 4.dp } ?: 120.dp
        AnimatedVisibility(
            visibleState = visible,
            modifier = Modifier.offset(x, y),
            enter = fadeIn(tween(140)) + scaleIn(tween(170), initialScale = 0.9f, transformOrigin = TransformOrigin(0f, 0f)),
            exit = fadeOut(tween(110)) + scaleOut(tween(110), targetScale = 0.95f, transformOrigin = TransformOrigin(0f, 0f)),
        ) {
            Column(
                Modifier.width(menuWidth).shadow(18.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp))
                    .background(c.sheet).border(1.dp, c.sheetBorder, RoundedCornerShape(16.dp)).padding(vertical = 6.dp)
            ) {
                WIDGET_VIEWS.forEach { v ->
                    val selected = v.name == current
                    Row(
                        Modifier.fillMaxWidth().clickable { close { onPick(v) } }.padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            when (v) { ListView.Today -> Icons.Outlined.Today; ListView.Inbox -> Icons.Outlined.Inbox; else -> Icons.Outlined.CalendarMonth },
                            null, tint = if (selected) c.accent else c.ink2, modifier = Modifier.size(19.dp),
                        )
                        Text(
                            stringResource(v.title), modifier = Modifier.weight(1f).padding(start = 12.dp), fontSize = 14.5.sp,
                            color = if (selected) c.accent else c.ink,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        )
                        if (selected) Icon(Icons.Rounded.Check, null, tint = c.accent, modifier = Modifier.size(18.dp))
                        else Spacer(Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
