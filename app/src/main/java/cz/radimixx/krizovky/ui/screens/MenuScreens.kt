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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.krizovky.data.Difficulty
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.ui.AppViewModel
import cz.radimixx.krizovky.ui.Screen
import cz.radimixx.krizovky.ui.ShopTab
import cz.radimixx.krizovky.ui.components.BigButton
import cz.radimixx.krizovky.ui.components.Card
import cz.radimixx.krizovky.ui.components.Coins
import cz.radimixx.krizovky.ui.components.Dot
import cz.radimixx.krizovky.ui.components.Gems
import cz.radimixx.krizovky.ui.components.ScreenHeader
import cz.radimixx.krizovky.ui.components.SmallButton
import cz.radimixx.krizovky.ui.components.StarsRow
import cz.radimixx.krizovky.ui.components.formatTime
import cz.radimixx.krizovky.ui.theme.LocalGameColors

@Composable
fun MenuScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    val p = vm.profile
    val continueId = vm.continueId
    val continuePuzzle = continueId?.let { vm.puzzles[it] }
    val total = vm.puzzles.size
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Coins(p.coins)
            Spacer(Modifier.width(6.dp))
            Gems(p.gems)
        }
        LogoGrid()
        Text(
            "České křížovky",
            color = c.onSurface, fontSize = 32.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Text(
            "Vyřešeno ${p.completed.size} z $total · ★ ${p.totalStars}",
            color = c.muted, fontSize = 14.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        if (continueId != null && continuePuzzle != null) {
            val started = continueId in vm.inProgress
            BigButton(
                if (started) "Pokračovat" else "Hrát",
                subtitle = "${continuePuzzle.title} · ${continuePuzzle.difficulty.label}",
                primary = true,
            ) { vm.openPuzzle(continueId) }
        }
        val dailyId = vm.dailyPuzzleId
        val dailyPuzzle = dailyId?.let { vm.puzzles[it] }
        if (dailyId != null && dailyPuzzle != null) {
            BigButton(
                "Denní výzva",
                subtitle = if (vm.dailyChallengeDone) "Dnes splněno ✓ · zítra nová" else "${dailyPuzzle.title} · dvojnásobné mince + 1 ◆",
                enabled = !vm.dailyChallengeDone,
            ) { vm.openPuzzle(dailyId, daily = true) }
        }
        BigButton("Výběr křížovek", subtitle = "${vm.packs.size} balíčky · ${total} křížovek") { vm.navigate(Screen.PUZZLES) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            BigButton("Obchod", Modifier.weight(1f), subtitle = "Vylepšení") {
                vm.shopTab = ShopTab.UPGRADES; vm.navigate(Screen.SHOP)
            }
            Box(Modifier.weight(1f)) {
                BigButton("Odměna", subtitle = if (vm.canClaimDaily) "Vyzvedni si!" else "Zítra další") { vm.navigate(Screen.DAILY) }
                if (vm.canClaimDaily) Dot(Modifier.align(Alignment.TopEnd).padding(8.dp))
            }
        }
        BigButton("Nastavení", subtitle = "Režimy, klávesnice, vzhled") { vm.navigate(Screen.SETTINGS) }
        if (vm.billing.isTestMode) {
            Text(
                "Testovací verze · nákupy a reklamy jsou simulované",
                color = c.muted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun LogoGrid() {
    val c = LocalGameColors.current
    val word = listOf("K", "Ř", "Í", "Ž")
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.Center) {
        word.forEachIndexed { i, ch ->
            Box(
                Modifier
                    .padding(2.dp)
                    .size(46.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (i == 1) c.selected else c.cell)
                    .border(2.dp, c.gridLine, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(ch, color = c.letter, fontSize = 26.sp, fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
fun PuzzleListScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    val pack = vm.packs.firstOrNull { it.id == vm.selectedPack } ?: vm.packs.firstOrNull() ?: return
    val unlocked = vm.isPackUnlocked(pack.id)
    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenHeader("Výběr křížovek", vm.profile.coins, vm.profile.gems) { vm.goBack() }
        LazyRow(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.packs, key = { it.id }) { pk ->
                val sel = pk.id == pack.id
                val lock = !vm.isPackUnlocked(pk.id)
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) c.accent else c.surface)
                        .border(1.dp, c.gridLine.copy(alpha = 0.2f), RoundedCornerShape(50))
                        .clickable { vm.selectedPack = pk.id }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                ) {
                    Text(
                        (if (lock) "🔒 " else "") + pk.title,
                        color = if (sel) c.onAccent else c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (!unlocked) {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Card {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(pack.title, color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("${pack.description} · ${pack.puzzleIds.size} křížovky", color = c.muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallButton("Odemknout ● ${pack.priceCoins}", enabled = vm.profile.coins >= pack.priceCoins) {
                                vm.buyPack(pack, withGems = false)
                            }
                            if (pack.priceGems > 0) {
                                SmallButton("◆ ${pack.priceGems}", primary = false, enabled = vm.profile.gems >= pack.priceGems) {
                                    vm.buyPack(pack, withGems = true)
                                }
                            }
                        }
                    }
                }
            }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(pack.puzzleIds, key = { it }) { id ->
                val pz = vm.puzzles[id] ?: return@items
                val done = vm.profile.completed[id]
                val started = id in vm.inProgress
                Card(onClick = if (unlocked) ({ vm.openPuzzle(id) }) else null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                (if (!unlocked) "🔒 " else "") + pz.title,
                                color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                            )
                            Text(
                                "${pz.difficulty.label} · ${pz.width}×${pz.height} · ${pz.clues.size} slov",
                                color = c.muted, fontSize = 13.sp,
                            )
                            if (done != null && done.bestTimeSec > 0) {
                                Text("Nejlepší čas ${formatTime(done.bestTimeSec)}", color = c.muted, fontSize = 12.sp)
                            }
                        }
                        when {
                            done != null -> StarsRow(done.stars)
                            started -> Text("rozehráno", color = c.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            else -> DifficultyBadge(pz.difficulty)
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun DifficultyBadge(d: Difficulty) {
    val c = LocalGameColors.current
    Text("●".repeat(d.stars) + "○".repeat(3 - d.stars), color = c.accent, fontSize = 14.sp)
}

@Composable
fun SummaryScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    val s = vm.summary ?: return
    val r = s.reward
    Column(
        Modifier
            .fillMaxSize()
            .background(c.background)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(10.dp))
        Text("Vyřešeno!", color = c.onSurface, fontSize = 34.sp, fontWeight = FontWeight.Black)
        Text(s.puzzle.title + (if (s.isDaily) " · denní výzva" else ""), color = c.muted, fontSize = 15.sp)
        StarsRow(r.stars, size = 40)
        Text("Tajenka", color = c.muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth()) {
            s.puzzle.secret.answer.forEach { ch ->
                Box(
                    Modifier
                        .padding(2.dp)
                        .size(34.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.secret)
                        .border(2.dp, c.secretMark, RoundedCornerShape(5.dp)),
                    contentAlignment = Alignment.Center,
                ) { Text(ch.toString(), color = c.letter, fontWeight = FontWeight.Black, fontSize = 20.sp) }
            }
        }
        Text("„${s.puzzle.secret.clue}“", color = c.muted, fontSize = 13.sp, textAlign = TextAlign.Center)
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SummaryLine("Čas", formatTime(s.timeSec))
                SummaryLine("Nápovědy a kontroly", "${s.hintsUsed}")
                if (s.mistakes > 0) SummaryLine("Chyby", "${s.mistakes}")
                SummaryLine("Základní odměna", "● ${r.base}")
                if (r.accuracyBonus > 0) SummaryLine("Bonus za přesnost", "● ${r.accuracyBonus}")
                if (r.streakBonus > 0) SummaryLine("Série bez chyb", "● ${r.streakBonus}")
                if (r.modeBonus > 0) SummaryLine("Bonus za režim", "● ${r.modeBonus}")
                if (r.dailyMultiplier > 1) SummaryLine("Denní výzva", "×${r.dailyMultiplier}")
                if (r.replayPenalty) SummaryLine("Opakované řešení", "¼ odměny")
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.gridLine.copy(alpha = 0.2f)))
                SummaryLine("Celkem", "● ${r.total}" + if (r.gems > 0) "  ◆ ${r.gems}" else "", bold = true)
            }
        }
        if (s.nextId != null) {
            BigButton("Další křížovka", primary = true, subtitle = vm.puzzles[s.nextId]?.title) { vm.openPuzzle(s.nextId) }
        }
        BigButton("Výběr křížovek") { vm.navigate(Screen.PUZZLES) }
        BigButton("Hlavní menu") { vm.navigate(Screen.MENU) }
    }
}

@Composable
private fun SummaryLine(label: String, value: String, bold: Boolean = false) {
    val c = LocalGameColors.current
    Row(Modifier.fillMaxWidth()) {
        Text(label, color = c.muted, modifier = Modifier.weight(1f), fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
        Text(value, color = c.onSurface, fontWeight = if (bold) FontWeight.Black else FontWeight.SemiBold)
    }
}

@Composable
fun DailyScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    val idx = vm.dailyIndex
    val canClaim = vm.canClaimDaily
    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenHeader("Denní odměna", vm.profile.coins, vm.profile.gems) { vm.goBack() }
        Column(
            Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Vracej se každý den – sedmý den série čeká velká odměna. Když den vynecháš, série začne znovu.",
                color = c.muted, fontSize = 14.sp,
            )
            Economy.DAILY_GIFTS.chunked(4).forEachIndexed { rowIdx, chunk ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    chunk.forEachIndexed { j, gift ->
                        val day = rowIdx * 4 + j
                        val claimed = day < idx || (!canClaim && day == idx)
                        val current = day == idx && canClaim
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (current) c.selected else if (claimed) c.secret else c.surface)
                                .border(if (current) 2.dp else 1.dp, if (current) c.accent else c.gridLine.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("Den ${day + 1}", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("● ${gift.coins}", color = c.onSurface, fontSize = 14.sp)
                            if (gift.gems > 0) Text("◆ ${gift.gems}", color = c.gem, fontSize = 13.sp)
                            if (claimed) Text("✓", color = c.secretMark, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (chunk.size < 4) repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            BigButton(
                if (canClaim) "Vyzvednout odměnu" else "Dnes už vyzvednuto",
                primary = true, enabled = canClaim,
                subtitle = if (canClaim) "Den ${idx + 1} ze 7" else "Další odměna zítra",
            ) { vm.claimDaily() }
            Card {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Denní výzva", color = c.onSurface, fontWeight = FontWeight.Bold)
                    Text(
                        if (vm.dailyChallengeDone) "Dnešní výzva je splněná. Zítra čeká nová křížovka."
                        else "Vyřeš dnešní křížovku a získej dvojnásobek mincí a 1 drahokam.",
                        color = c.muted, fontSize = 14.sp,
                    )
                    val id = vm.dailyPuzzleId
                    if (!vm.dailyChallengeDone && id != null) {
                        SmallButton("Hrát denní výzvu") { vm.openPuzzle(id, daily = true) }
                    }
                }
            }
            val progress = (vm.profile.completed.size.toFloat() / vm.puzzles.size.coerceAtLeast(1))
            Text("Celkový postup", color = c.muted, fontSize = 13.sp)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
        }
    }
}
