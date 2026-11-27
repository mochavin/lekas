package app.lekas.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lekas.ui.theme.Lekas

@Composable
fun CheckCircle(checked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Lekas.colors
    val fill by animateColorAsState(if (checked) c.accent else Color.Transparent, tween(160), label = "fill")
    val ring by animateColorAsState(if (checked) c.accent else c.muted, tween(160), label = "ring")
    val pop = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (checked) {
            pop.animateTo(1.18f, tween(90))
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
        }
    }
    Box(
        modifier.size(40.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(20.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .clip(CircleShape).background(fill).border(1.5.dp, ring, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedVisibility(checked, enter = scaleIn(tween(160)) + fadeIn(tween(120)), exit = fadeOut(tween(100))) {
                Icon(Icons.Rounded.Check, null, tint = c.bg, modifier = Modifier.size(13.dp))
            }
        }
    }
}

@Composable
fun SectionHeader(
    label: String,
    muted: Boolean = false,
    action: String? = null,
    modifier: Modifier = Modifier,
    onAction: () -> Unit = {},
) {
    val c = Lekas.colors
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label, modifier = Modifier.weight(1f), fontSize = 12.sp,
                fontWeight = if (muted) FontWeight.Normal else FontWeight.SemiBold,
                color = if (muted) c.muted else c.ink2,
            )
            if (action != null) Text(
                action, color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(6.dp),
            )
        }
        HorizontalDivider(color = c.line)
    }
}

@Composable
fun MetaItem(icon: ImageVector, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(icon, null, tint = color, modifier = Modifier.size(12.dp))
        if (text.isNotEmpty()) Text(text, fontSize = 11.5.sp, color = color)
    }
}

@Composable
fun Chip(icon: ImageVector?, text: String, color: Color, background: Color, onClick: (() -> Unit)? = null) {
    val c = Lekas.colors
    Row(
        Modifier.clip(RoundedCornerShape(50))
            .background(background)
            .then(if (background == Color.Transparent) Modifier.border(1.dp, c.line, RoundedCornerShape(50)) else Modifier)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
        Text(text, fontSize = 12.sp, color = color)
    }
}

/** Baris pengaturan/isian: ikon, label, nilai di kanan. */
@Composable
fun FieldRow(icon: ImageVector?, label: String, value: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lekas.colors
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (icon != null) Icon(icon, null, tint = c.ink2, modifier = Modifier.size(18.dp))
            Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp, color = if (enabled) c.ink else c.muted)
            Text(value, fontSize = 13.5.sp, color = if (enabled) c.ink2 else c.muted)
        }
        HorizontalDivider(color = c.line)
    }
}

/** [FieldRow] yang membuka menu pilihan. */
@Composable
fun <T> ChoiceRow(
    icon: ImageVector?,
    label: String,
    value: T,
    options: List<T>,
    labelOf: (T) -> String,
    enabled: Boolean = true,
    onPick: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FieldRow(icon, label, labelOf(value), enabled) { open = true }
        DropdownMenu(open, onDismissRequest = { open = false }, modifier = Modifier.background(Lekas.colors.sheet)) {
            options.forEach { o ->
                DropdownMenuItem(
                    text = { Text(labelOf(o), color = if (o == value) Lekas.colors.accent else Lekas.colors.ink) },
                    onClick = { open = false; onPick(o) },
                )
            }
        }
    }
}

@Composable
fun PrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    val c = Lekas.colors
    Box(
        Modifier.clip(RoundedCornerShape(12.dp))
            .background(if (enabled) c.fab else c.fab.copy(alpha = 0.3f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
    ) { Text(text, color = c.fabInk, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold) }
}
