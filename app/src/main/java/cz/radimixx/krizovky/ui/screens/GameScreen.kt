package cz.radimixx.krizovky.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.krizovky.data.Difficulty
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.game.GameEngine
import cz.radimixx.krizovky.game.GameState
import cz.radimixx.krizovky.ui.AppViewModel
import cz.radimixx.krizovky.ui.ChanceReason
import cz.radimixx.krizovky.ui.GameDialog
import cz.radimixx.krizovky.ui.components.Coins
import cz.radimixx.krizovky.ui.components.CrosswordGrid
import cz.radimixx.krizovky.ui.components.CzechKeyboard
import cz.radimixx.krizovky.ui.components.formatTime
import cz.radimixx.krizovky.ui.theme.LocalGameColors

@Composable
fun GameScreen(vm: AppViewModel) {
    val g = vm.game ?: return
    val c = LocalGameColors.current
    val settings = vm.profile.settings
    val highlightSecret = vm.profile.secretHighlightOwned && settings.secretHighlight

    Column(Modifier.fillMaxSize().background(c.background)) {
        GameTopBar(vm, g)
        SecretStrip(g, highlightSecret)
        CrosswordGrid(
            state = g,
            highlightSecret = highlightSecret,
            shakeTick = vm.shakeTick,
            onCellTap = vm::onCellTap,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
        )
        RescueBar(vm, g)
        CluePanel(vm, g)
        CzechKeyboard(
            onLetter = vm::onLetter,
            onDelete = vm::onDelete,
            autoReturn = settings.autoReturnDiacritics,
            haptics = settings.haptics,
        )
    }
    GameDialogs(vm, g)
}

@Composable
private fun GameTopBar(vm: AppViewModel, g: GameState) {
    val c = LocalGameColors.current
    val s = vm.profile.settings
    Row(
        Modifier.fillMaxWidth().height(50.dp).padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { vm.goBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zpět", tint = c.onSurface)
        }
        Column(Modifier.weight(1f)) {
            Text(
                (if (g.isDaily) "Denní · " else "") + g.puzzle.title,
                color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            val extra = buildString {
                append(g.puzzle.difficulty.label)
                if (s.errorMode) append(" · chyby ${g.mistakes}/${Economy.MISTAKE_LIMIT + g.extraMistakes}")
            }
            Text(extra, color = c.muted, fontSize = 12.sp, maxLines = 1)
        }
        val timeText = if (s.timeMode) "⏳ " + formatTime(vm.timeLimit(g) - g.elapsedSec) else "⏱ " + formatTime(g.elapsedSec)
        val urgent = s.timeMode && vm.timeLimit(g) - g.elapsedSec <= 60
        Text(timeText, color = if (urgent) c.wrong else c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Spacer(Modifier.width(8.dp))
        Coins(vm.profile.coins)
        IconButton(onClick = { vm.askRestart() }) {
            Icon(Icons.Filled.Refresh, contentDescription = "Začít znovu", tint = c.muted)
        }
    }
}

@Composable
private fun SecretStrip(g: GameState, highlight: Boolean) {
    val c = LocalGameColors.current
    val progress = g.secretProgress
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 2.dp)
            .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Tajenka: ", color = c.muted, fontSize = 12.sp)
        progress.forEach { ch ->
            Box(
                Modifier
                    .padding(end = 3.dp)
                    .size(24.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (highlight) c.secret else c.cell)
                    .border(1.5.dp, c.secretMark, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (ch == ' ') "" else ch.toString(), color = c.letter, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(g.puzzle.secret.clue, color = c.muted, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun RescueBar(vm: AppViewModel, g: GameState) {
    val easy = g.puzzle.difficulty == Difficulty.EASY
    val smartShown = g.currentClue?.let { it.key in g.smartClues } == true
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        RescueButton(
            "Písmeno",
            if (g.freeLetters > 0) "zdarma ×${g.freeLetters}" else "● ${Economy.COST_LETTER}",
            g.freeLetters > 0,
        ) { vm.revealLetter() }
        RescueButton(
            "Slovo",
            if (g.freeWords > 0) "zdarma ×${g.freeWords}" else "● ${Economy.COST_WORD}",
            g.freeWords > 0,
        ) { vm.revealWord() }
        RescueButton("Kontrola", if (easy) "zdarma" else "● ${Economy.COST_CHECK}", easy) { vm.checkBoard() }
        RescueButton("Nápověda", if (smartShown) "zobrazena" else if (easy) "zdarma" else "● ${Economy.COST_SMART}", easy) { vm.smartClue() }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.RescueButton(title: String, sub: String, free: Boolean, onClick: () -> Unit) {
    val c = LocalGameColors.current
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surface)
            .border(1.dp, if (free) c.secretMark else c.gridLine.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
        Text(sub, color = if (free) c.secretMark else c.muted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun CluePanel(vm: AppViewModel, g: GameState) {
    val c = LocalGameColors.current
    val clue = g.currentClue
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(c.word)
            .heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { vm.onNextClue(-1) }) {
            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Předchozí", tint = c.onSurface)
        }
        Column(
            Modifier
                .weight(1f)
                .clickable { vm.onToggleDirection() }
                .padding(vertical = 4.dp),
        ) {
            if (clue != null) {
                Text(
                    "${clue.number} ${clue.direction.arrow}  ${clue.text}  (${clue.length})",
                    color = c.letter, fontSize = 15.sp, fontWeight = FontWeight.Medium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (clue.key in g.smartClues) {
                    Text("💡 " + GameEngine.smartClueText(clue), color = c.secretMark, fontSize = 12.sp, maxLines = 1)
                }
            }
        }
        IconButton(onClick = { vm.onNextClue(1) }) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Další", tint = c.onSurface)
        }
    }
}

@Composable
private fun GameDialogs(vm: AppViewModel, g: GameState) {
    when (val d = vm.dialog) {
        is GameDialog.CheckResult -> {
            if (d.wrongCount == 0) {
                AlertDialog(
                    onDismissRequest = vm::dismissDialog,
                    title = { Text("Kontrola křížovky") },
                    text = { Text("Všechna vyplněná písmena jsou správně. Jen tak dál!") },
                    confirmButton = { TextButton(onClick = vm::dismissDialog) { Text("Super") } },
                )
            } else {
                val fixCost = d.wrongCount * Economy.COST_FIX_PER_LETTER
                AlertDialog(
                    onDismissRequest = vm::dismissDialog,
                    title = { Text("Nalezené chyby: ${d.wrongCount}") },
                    text = { Text("Chybná písmena jsou označená červeně. Chceš je smazat, nebo rovnou opravit?") },
                    confirmButton = {
                        TextButton(onClick = vm::fixWrongLetters) { Text("Opravit (● $fixCost)") }
                    },
                    dismissButton = {
                        Row {
                            TextButton(onClick = vm::dismissDialog) { Text("Nechat") }
                            TextButton(onClick = vm::clearWrongLetters) { Text("Smazat") }
                        }
                    },
                )
            }
        }
        is GameDialog.NotEnoughCoins -> AlertDialog(
            onDismissRequest = vm::dismissDialog,
            title = { Text("Nedostatek mincí") },
            text = { Text("Potřebuješ ${d.needed} mincí, máš ${vm.profile.coins}. Zhlédni krátkou reklamu za +${Economy.REWARDED_AD_COINS} mincí, nebo navštiv obchod.") },
            confirmButton = { TextButton(onClick = vm::watchAdForCoins) { Text("Reklama +${Economy.REWARDED_AD_COINS}") } },
            dismissButton = { TextButton(onClick = vm::dismissDialog) { Text("Zavřít") } },
        )
        is GameDialog.SecondChance -> {
            val cost = vm.secondChanceCost()
            val (title, body) = when (d.reason) {
                ChanceReason.TIME -> "Čas vypršel!" to "Získej druhou šanci: +${Economy.SECOND_CHANCE_EXTRA_SEC / 60} minuty navíc."
                ChanceReason.MISTAKES -> "Příliš mnoho chyb!" to "Získej druhou šanci: +${Economy.SECOND_CHANCE_EXTRA_MISTAKES} chyby navíc."
            }
            AlertDialog(
                onDismissRequest = {},
                title = { Text(title) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(body)
                        Text("Vyplněno ${(g.progress * 100).toInt()} % křížovky.", color = LocalGameColors.current.muted)
                    }
                },
                confirmButton = {
                    Column(horizontalAlignment = Alignment.End) {
                        TextButton(onClick = vm::secondChanceWithCoins, enabled = vm.profile.coins >= cost) {
                            Text("Pokračovat za ● $cost")
                        }
                        TextButton(onClick = vm::secondChanceWithAd) { Text("Zhlédnout reklamu (zdarma)") }
                        TextButton(onClick = vm::giveUp) { Text("Vzdát se") }
                    }
                },
            )
        }
        GameDialog.ConfirmRestart -> AlertDialog(
            onDismissRequest = vm::dismissDialog,
            title = { Text("Začít znovu?") },
            text = { Text("Vymaže se vše, co máš v této křížovce vyplněné.", textAlign = TextAlign.Start) },
            confirmButton = { TextButton(onClick = vm::restartPuzzle) { Text("Začít znovu") } },
            dismissButton = { TextButton(onClick = vm::dismissDialog) { Text("Zrušit") } },
        )
        null -> Unit
    }
}
