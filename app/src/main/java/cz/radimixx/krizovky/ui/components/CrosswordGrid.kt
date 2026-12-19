package cz.radimixx.krizovky.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.min
import cz.radimixx.krizovky.game.GameState
import cz.radimixx.krizovky.ui.theme.LocalGameColors

/**
 * Mřížka křížovky kreslená na Canvas – velikost buňky se přizpůsobí
 * dostupnému místu (portrait, jednoruční ovládání).
 */
@Composable
fun CrosswordGrid(
    state: GameState,
    highlightSecret: Boolean,
    shakeTick: Int,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = LocalGameColors.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeTick) {
        if (shakeTick > 0) {
            for (x in listOf(10f, -10f, 7f, -7f, 4f, -2f, 0f)) shake.animateTo(x, tween(40))
        }
    }
    val p = state.puzzle
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val cell = min(maxWidth / p.width, maxHeight / p.height)
        Box(
            Modifier
                .size(cell * p.width, cell * p.height)
                .pointerInput(p.id) {
                    detectTapGestures { off ->
                        val cs = size.width.toFloat() / p.width
                        val col = (off.x / cs).toInt()
                        val row = (off.y / cs).toInt()
                        if (col in 0 until p.width && row in 0 until p.height) onCellTap(row * p.width + col)
                    }
                },
        ) {
            Canvas(Modifier.size(cell * p.width, cell * p.height)) {
                val cs = size.width / p.width
                val line = (cs * 0.035f).coerceAtLeast(1f)
                val word = state.currentWordCells
                val numberStyle = TextStyle(color = c.number, fontSize = (cs * 0.27f).toSp(), fontWeight = FontWeight.Medium)
                val letterSize = (cs * 0.56f).toSp()
                drawRect(c.gridLine)
                for (i in 0 until p.size) {
                    val x = (i % p.width) * cs
                    val y = (i / p.width) * cs
                    if (p.isBlock(i)) {
                        drawRect(c.block, Offset(x, y), Size(cs, cs))
                        continue
                    }
                    val isSecret = i in p.secretSet
                    val bg = when {
                        i == state.cursor -> c.selected
                        i in state.wrong -> c.wrongBg
                        i in word -> c.word
                        highlightSecret && isSecret -> c.secret
                        else -> c.cell
                    }
                    drawRect(bg, Offset(x + line / 2, y + line / 2), Size(cs - line, cs - line))
                    if (isSecret) {
                        drawCircle(
                            color = c.secretMark,
                            radius = cs * 0.12f,
                            center = Offset(x + cs * 0.82f, y + cs * 0.82f),
                            style = Stroke(width = cs * 0.045f),
                        )
                    }
                    p.numbers[i]?.let { n ->
                        drawText(measurer, n.toString(), Offset(x + cs * 0.07f, y + cs * 0.01f), numberStyle)
                    }
                    val ch = state.entries[i]
                    if (ch != ' ') {
                        val color = when {
                            i in state.wrong -> c.wrong
                            i in state.revealed -> c.revealedLetter
                            else -> c.letter
                        }
                        val layout = measurer.measure(
                            ch.toString(),
                            TextStyle(color = color, fontSize = letterSize, fontWeight = FontWeight.Bold),
                        )
                        val dx = if (i in state.wrong) shake.value else 0f
                        drawText(
                            layout,
                            topLeft = Offset(
                                x + (cs - layout.size.width) / 2f + dx,
                                y + (cs - layout.size.height) / 2f + cs * 0.06f,
                            ),
                        )
                    }
                }
                // rámeček aktivní buňky
                val cx = (state.cursor % p.width) * cs
                val cy = (state.cursor / p.width) * cs
                drawRect(c.accent, Offset(cx + line, cy + line), Size(cs - 2 * line, cs - 2 * line), style = Stroke(width = cs * 0.07f))
            }
        }
    }
}
