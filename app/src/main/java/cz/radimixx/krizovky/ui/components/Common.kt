package cz.radimixx.krizovky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.krizovky.ui.theme.LocalGameColors

@Composable
fun Coins(amount: Int, modifier: Modifier = Modifier) {
    val c = LocalGameColors.current
    Pill(modifier) {
        Text("●", color = c.coin, fontSize = 14.sp)
        Spacer(Modifier.width(4.dp))
        Text("$amount", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun Gems(amount: Int, modifier: Modifier = Modifier) {
    val c = LocalGameColors.current
    Pill(modifier) {
        Text("◆", color = c.gem, fontSize = 14.sp)
        Spacer(Modifier.width(4.dp))
        Text("$amount", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun Pill(modifier: Modifier, content: @Composable () -> Unit) {
    val c = LocalGameColors.current
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(c.surface)
            .border(1.dp, c.gridLine.copy(alpha = 0.2f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
fun ScreenHeader(title: String, coins: Int, gems: Int, onBack: (() -> Unit)?) {
    val c = LocalGameColors.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět", tint = c.onSurface)
            }
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            color = c.onSurface,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Coins(coins)
        Spacer(Modifier.width(6.dp))
        Gems(gems)
        Spacer(Modifier.width(8.dp))
    }
}

/** Karta s obsahem – základní stavební prvek menu a obchodu. */
@Composable
fun Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val c = LocalGameColors.current
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surface)
            .border(1.dp, c.gridLine.copy(alpha = 0.15f), RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(14.dp),
    ) { content() }
}

@Composable
fun BigButton(
    text: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val c = LocalGameColors.current
    val bg = if (primary) c.accent else c.surface
    val fg = if (primary) c.onAccent else c.onSurface
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.4f))
            .border(1.dp, c.gridLine.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = fg, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (subtitle != null) Text(subtitle, color = fg.copy(alpha = 0.75f), fontSize = 13.sp)
    }
}

@Composable
fun SmallButton(text: String, modifier: Modifier = Modifier, primary: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val c = LocalGameColors.current
    val bg = if (primary) c.accent else c.keySpecial
    val fg = if (primary) c.onAccent else c.onSurface
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.35f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
    }
}

@Composable
fun StarsRow(stars: Int, max: Int = 3, size: Int = 18) {
    val c = LocalGameColors.current
    Row {
        repeat(max) { i ->
            Text(if (i < stars) "★" else "☆", color = if (i < stars) c.coin else c.muted, fontSize = size.sp)
        }
    }
}

@Composable
fun Dot(modifier: Modifier = Modifier) {
    val c = LocalGameColors.current
    Box(modifier.size(8.dp).clip(RoundedCornerShape(50)).background(c.accent))
}

fun formatTime(sec: Int): String {
    val s = sec.coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
