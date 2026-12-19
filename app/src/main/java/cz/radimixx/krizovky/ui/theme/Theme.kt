package cz.radimixx.krizovky.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import cz.radimixx.krizovky.game.Skin

@Immutable
data class GameColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val gridLine: Color,
    val cell: Color,
    val block: Color,
    val letter: Color,
    val revealedLetter: Color,
    val number: Color,
    val selected: Color,
    val word: Color,
    val wrong: Color,
    val wrongBg: Color,
    val secret: Color,
    val secretMark: Color,
    val key: Color,
    val keyText: Color,
    val keySpecial: Color,
    val coin: Color,
    val gem: Color,
)

val PaperColors = GameColors(
    isDark = false,
    background = Color(0xFFF4EBDD),
    surface = Color(0xFFFFF9F0),
    onSurface = Color(0xFF2E261E),
    muted = Color(0xFF7D6E5D),
    accent = Color(0xFFB0412E),
    onAccent = Color.White,
    gridLine = Color(0xFF4A3F33),
    cell = Color(0xFFFFFCF5),
    block = Color(0xFF3A3129),
    letter = Color(0xFF1F1A15),
    revealedLetter = Color(0xFF2F6DB5),
    number = Color(0xFF6B5D4E),
    selected = Color(0xFFF2C14E),
    word = Color(0xFFF8E3A8),
    wrong = Color(0xFFD32F2F),
    wrongBg = Color(0xFFFAD4D0),
    secret = Color(0xFFCDE7C9),
    secretMark = Color(0xFF3C8D40),
    key = Color(0xFFFFFCF5),
    keyText = Color(0xFF2E261E),
    keySpecial = Color(0xFFE6D8C3),
    coin = Color(0xFFE0A100),
    gem = Color(0xFF7E57C2),
)

val DarkColors = GameColors(
    isDark = true,
    background = Color(0xFF121418),
    surface = Color(0xFF1C2026),
    onSurface = Color(0xFFE8EAED),
    muted = Color(0xFF9AA0A6),
    accent = Color(0xFF64B5F6),
    onAccent = Color(0xFF0B1A2A),
    gridLine = Color(0xFF5F6670),
    cell = Color(0xFF252A31),
    block = Color(0xFF0A0B0D),
    letter = Color(0xFFF1F3F4),
    revealedLetter = Color(0xFF81C995),
    number = Color(0xFF9AA0A6),
    selected = Color(0xFF3D6FA8),
    word = Color(0xFF2C3E55),
    wrong = Color(0xFFFF6B6B),
    wrongBg = Color(0xFF5A2328),
    secret = Color(0xFF2E4A33),
    secretMark = Color(0xFF81C995),
    key = Color(0xFF2B3038),
    keyText = Color(0xFFE8EAED),
    keySpecial = Color(0xFF3A414B),
    coin = Color(0xFFFFC94D),
    gem = Color(0xFFB39DDB),
)

val BwColors = GameColors(
    isDark = false,
    background = Color.White,
    surface = Color.White,
    onSurface = Color.Black,
    muted = Color(0xFF333333),
    accent = Color.Black,
    onAccent = Color.White,
    gridLine = Color.Black,
    cell = Color.White,
    block = Color.Black,
    letter = Color.Black,
    revealedLetter = Color(0xFF0033CC),
    number = Color.Black,
    selected = Color(0xFFFFE500),
    word = Color(0xFFDDDDDD),
    wrong = Color(0xFFCC0000),
    wrongBg = Color(0xFFFFC2C2),
    secret = Color(0xFFBFEFBF),
    secretMark = Color.Black,
    key = Color.White,
    keyText = Color.Black,
    keySpecial = Color(0xFFDDDDDD),
    coin = Color(0xFF8A6D00),
    gem = Color(0xFF4A148C),
)

fun colorsFor(skin: Skin): GameColors = when (skin) {
    Skin.PAPER -> PaperColors
    Skin.DARK -> DarkColors
    Skin.BW -> BwColors
}

val LocalGameColors = staticCompositionLocalOf { PaperColors }

@Composable
fun KrizovkyTheme(skin: Skin, content: @Composable () -> Unit) {
    val c = colorsFor(skin)
    val scheme = if (c.isDark) {
        darkColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.background, onBackground = c.onSurface,
            surface = c.surface, onSurface = c.onSurface, surfaceVariant = c.keySpecial, onSurfaceVariant = c.muted,
            secondary = c.accent, error = c.wrong,
        )
    } else {
        lightColorScheme(
            primary = c.accent, onPrimary = c.onAccent, background = c.background, onBackground = c.onSurface,
            surface = c.surface, onSurface = c.onSurface, surfaceVariant = c.keySpecial, onSurfaceVariant = c.muted,
            secondary = c.accent, error = c.wrong,
        )
    }
    CompositionLocalProvider(LocalGameColors provides c) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
