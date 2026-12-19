package cz.radimixx.krizovky.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.krizovky.data.CzechAlphabet
import cz.radimixx.krizovky.ui.theme.LocalGameColors

private val BASE_ROWS = listOf("QWERTZUIOP", "ASDFGHJKL", "YXCVBNM")
private val DIA_ROWS = listOf("ÁČĎÉĚÍŇÓ", "ŘŠŤÚŮÝŽ")

/**
 * Vlastní česká klávesnice:
 *  - tlačítko „ÁČ“ přepne na vrstvu s háčky a čárkami (a zpět „ABC“),
 *  - po napsání písmene s diakritikou se volitelně vrací na základní vrstvu,
 *  - dlouhé podržení základního písmene vloží jeho variantu (C → Č, S → Š…).
 */
@Composable
fun CzechKeyboard(
    onLetter: (Char) -> Unit,
    onDelete: () -> Unit,
    autoReturn: Boolean,
    haptics: Boolean,
    modifier: Modifier = Modifier,
) {
    var diacritics by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val feedback = { if (haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    val c = LocalGameColors.current

    Column(
        modifier
            .fillMaxWidth()
            .background(c.background)
            .padding(horizontal = 3.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (!diacritics) {
            KeyRow { BASE_ROWS[0].forEach { ch -> LetterKey(ch, feedback, onLetter) } }
            KeyRow(sidePadding = 14) { BASE_ROWS[1].forEach { ch -> LetterKey(ch, feedback, onLetter) } }
            KeyRow {
                SpecialKey("ÁČ", weight = 1.5f, highlight = true) { feedback(); diacritics = true }
                BASE_ROWS[2].forEach { ch -> LetterKey(ch, feedback, onLetter) }
                SpecialKey("⌫", weight = 1.5f, onLongPress = onDelete) { feedback(); onDelete() }
            }
        } else {
            KeyRow { DIA_ROWS[0].forEach { ch -> LetterKey(ch, feedback, { onLetter(it); if (autoReturn) diacritics = false }) } }
            KeyRow(sidePadding = 18) { DIA_ROWS[1].forEach { ch -> LetterKey(ch, feedback, { onLetter(it); if (autoReturn) diacritics = false }) } }
            KeyRow {
                SpecialKey("ABC", weight = 2f, highlight = true) { feedback(); diacritics = false }
                Box(Modifier.weight(4f))
                SpecialKey("⌫", weight = 2f, onLongPress = onDelete) { feedback(); onDelete() }
            }
        }
    }
}

@Composable
private fun KeyRow(sidePadding: Int = 0, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(horizontal = sidePadding.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        content = content,
    )
}

@Composable
private fun RowScope.LetterKey(ch: Char, feedback: () -> Unit, onLetter: (Char) -> Unit) {
    val variant = CzechAlphabet.LONG_PRESS[ch]
    KeyBox(
        label = ch.toString(),
        hint = variant?.toString(),
        weight = 1f,
        highlight = false,
        onTap = { feedback(); onLetter(ch) },
        onLongPress = variant?.let { v -> { feedback(); onLetter(v) } },
    )
}

@Composable
private fun RowScope.SpecialKey(
    label: String,
    weight: Float,
    highlight: Boolean = false,
    onLongPress: (() -> Unit)? = null,
    onTap: () -> Unit,
) {
    KeyBox(label, null, weight, highlight, onTap, onLongPress, special = true)
}

@Composable
private fun RowScope.KeyBox(
    label: String,
    hint: String?,
    weight: Float,
    highlight: Boolean,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?,
    special: Boolean = false,
) {
    val c = LocalGameColors.current
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onTap)
    val long by rememberUpdatedState(onLongPress)
    val bg = when {
        pressed -> c.selected
        highlight -> c.accent
        special -> c.keySpecial
        else -> c.key
    }
    Box(
        Modifier
            .weight(weight)
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(bg)
            .border(1.dp, c.gridLine.copy(alpha = 0.18f), RoundedCornerShape(7.dp))
            .pointerInput(label) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { tap() },
                    onLongPress = { long?.invoke() ?: tap() },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = if (highlight && !pressed) c.onAccent else c.keyText,
            fontSize = if (label.length > 1) 15.sp else 20.sp,
            fontWeight = FontWeight.SemiBold,
        )
        if (hint != null) {
            Text(
                hint,
                color = c.muted,
                fontSize = 9.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 3.dp),
            )
        }
    }
}
