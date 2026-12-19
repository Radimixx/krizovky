package cz.radimixx.krizovky.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.radimixx.krizovky.billing.ProductIds
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.game.Skin
import cz.radimixx.krizovky.game.UpgradeType
import cz.radimixx.krizovky.ui.AppViewModel
import cz.radimixx.krizovky.ui.ShopTab
import cz.radimixx.krizovky.ui.components.Card
import cz.radimixx.krizovky.ui.components.ScreenHeader
import cz.radimixx.krizovky.ui.components.SmallButton
import cz.radimixx.krizovky.ui.theme.LocalGameColors
import cz.radimixx.krizovky.ui.theme.colorsFor

@Composable
fun ShopScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenHeader("Obchod", vm.profile.coins, vm.profile.gems) { vm.goBack() }
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShopTab.entries.forEach { t ->
                val sel = t == vm.shopTab
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (sel) c.accent else c.surface)
                        .clickable { vm.shopTab = t }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t.title, color = if (sel) c.onAccent else c.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            when (vm.shopTab) {
                ShopTab.UPGRADES -> UpgradesTab(vm)
                ShopTab.SKINS -> SkinsTab(vm)
                ShopTab.PACKS -> PacksTab(vm)
                ShopTab.STORE -> StoreTab(vm)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    val pending = vm.pendingPurchase
    if (pending != null) {
        val activity = LocalContext.current as? Activity
        AlertDialog(
            onDismissRequest = vm::cancelPurchase,
            title = { Text(pending.title) },
            text = {
                Text(
                    "${pending.description}\nCena: ${pending.priceLabel}" +
                        if (vm.billing.isTestMode) "\n\nTestovací režim – nic se neplatí, nákup se jen připíše." else "",
                )
            },
            confirmButton = { TextButton(onClick = { vm.confirmPurchase(activity) }) { Text("Koupit") } },
            dismissButton = { TextButton(onClick = vm::cancelPurchase) { Text("Zrušit") } },
        )
    }
}

@Composable
private fun UpgradesTab(vm: AppViewModel) {
    val c = LocalGameColors.current
    UpgradeType.entries.forEach { u ->
        val lvl = vm.profile.level(u)
        val cost = u.costFor(lvl)
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(u.title, color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(u.description, color = c.muted, fontSize = 13.sp)
                LevelBar(lvl, u.maxLevel)
                val effect = when (u) {
                    UpgradeType.STARTER_HINTS ->
                        "Teď: ${Economy.freeLetters(lvl)}× písmeno, ${Economy.freeWords(lvl)}× slovo zdarma" +
                            if (cost != null) " → ${Economy.freeLetters(lvl + 1)}× / ${Economy.freeWords(lvl + 1)}×" else ""
                    UpgradeType.ACCURACY ->
                        "Teď: +${25 + 10 * lvl} % za čisté řešení" + if (cost != null) " → +${25 + 10 * (lvl + 1)} %" else ""
                }
                Text(effect, color = c.onSurface, fontSize = 13.sp)
                if (cost != null) {
                    SmallButton("Vylepšit ● $cost", enabled = vm.profile.coins >= cost) { vm.buyUpgrade(u) }
                } else {
                    Text("Maximální úroveň ✓", color = c.secretMark, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun LevelBar(level: Int, max: Int) {
    val c = LocalGameColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(max) { i ->
            Box(
                Modifier
                    .size(width = 28.dp, height = 8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (i < level) c.accent else c.keySpecial),
            )
        }
        Spacer(Modifier.width(6.dp))
        Text("úroveň $level/$max", color = c.muted, fontSize = 12.sp)
    }
}

@Composable
private fun SkinsTab(vm: AppViewModel) {
    val c = LocalGameColors.current
    Skin.entries.forEach { s ->
        val owned = s in vm.profile.ownedSkins
        val active = s == vm.profile.activeSkin
        Card(onClick = { vm.buyOrUseSkin(s) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkinPreview(s)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.title, color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(s.description, color = c.muted, fontSize = 13.sp)
                }
                when {
                    active -> Text("Aktivní", color = c.secretMark, fontWeight = FontWeight.Bold)
                    owned -> SmallButton("Použít", primary = false) { vm.buyOrUseSkin(s) }
                    else -> SmallButton("● ${s.priceCoins}", enabled = vm.profile.coins >= s.priceCoins) { vm.buyOrUseSkin(s) }
                }
            }
        }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Zvýraznění tajenky", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Políčka tajenky se podbarví, takže je hned vidíš.", color = c.muted, fontSize = 13.sp)
            }
            if (vm.profile.secretHighlightOwned) {
                Switch(
                    checked = vm.profile.settings.secretHighlight,
                    onCheckedChange = { on -> vm.updateSettings { it.copy(secretHighlight = on) } },
                )
            } else {
                SmallButton("● ${Economy.SECRET_HIGHLIGHT_PRICE}", enabled = vm.profile.coins >= Economy.SECRET_HIGHLIGHT_PRICE) {
                    vm.buySecretHighlight()
                }
            }
        }
    }
}

@Composable
private fun SkinPreview(s: Skin) {
    val k = colorsFor(s)
    Row(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, k.gridLine, RoundedCornerShape(6.dp)),
    ) {
        listOf(k.cell, k.selected, k.block, k.word).forEach { col ->
            Box(Modifier.size(16.dp, 32.dp).background(col))
        }
    }
}

@Composable
private fun PacksTab(vm: AppViewModel) {
    val c = LocalGameColors.current
    vm.packs.forEach { p ->
        val unlocked = vm.isPackUnlocked(p.id)
        Card {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(p.title, color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text("${p.description} · ${p.puzzleIds.size} křížovek", color = c.muted, fontSize = 13.sp)
                if (unlocked) {
                    Text("Odemčeno ✓", color = c.secretMark, fontWeight = FontWeight.Bold)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton("● ${p.priceCoins}", enabled = vm.profile.coins >= p.priceCoins) { vm.buyPack(p, false) }
                        if (p.priceGems > 0) {
                            SmallButton("◆ ${p.priceGems}", primary = false, enabled = vm.profile.gems >= p.priceGems) { vm.buyPack(p, true) }
                        }
                    }
                }
            }
        }
    }
    Text("Další balíčky přibudou v aktualizacích.", color = c.muted, fontSize = 13.sp)
}

@Composable
private fun StoreTab(vm: AppViewModel) {
    val c = LocalGameColors.current
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Mince za reklamu", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Krátká reklama = +${Economy.REWARDED_AD_COINS} mincí", color = c.muted, fontSize = 13.sp)
            }
            SmallButton("Zhlédnout") { vm.watchAdForCoins() }
        }
    }
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Směnárna", color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("◆ ${Economy.GEMS_EXCHANGE} → ● ${Economy.GEMS_EXCHANGE_COINS}", color = c.muted, fontSize = 13.sp)
            }
            SmallButton("Směnit", enabled = vm.profile.gems >= Economy.GEMS_EXCHANGE) { vm.exchangeGems() }
        }
    }
    Text(
        if (vm.billing.isTestMode) "Nákupy (testovací režim – zdarma)" else "Nákupy",
        color = c.muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
    )
    vm.billing.products.forEach { p ->
        val owned = (p.id == ProductIds.NO_ADS && vm.profile.noAds) || (p.id == ProductIds.STARTER && vm.profile.starterPackBought)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = c.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(p.description, color = c.muted, fontSize = 13.sp)
                }
                if (owned) Text("Zakoupeno ✓", color = c.secretMark, fontWeight = FontWeight.Bold)
                else SmallButton(p.priceLabel) { vm.requestPurchase(p) }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val c = LocalGameColors.current
    val s = vm.profile.settings
    var confirmReset by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenHeader("Nastavení", vm.profile.coins, vm.profile.gems) { vm.goBack() }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SectionTitle("Obtížnost a režimy")
            ToggleRow(
                "Časový režim",
                "Limit: snadná 8 min, střední 14 min, těžká 20 min. +20 % mincí.",
                s.timeMode,
            ) { on -> vm.updateSettings { it.copy(timeMode = on) } }
            ToggleRow(
                "Režim chyb",
                "Max. ${Economy.MISTAKE_LIMIT} chybných písmen, chyba se hned ukáže. +20 % mincí.",
                s.errorMode,
            ) { on -> vm.updateSettings { it.copy(errorMode = on) } }
            SectionTitle("Ovládání")
            ToggleRow(
                "Návrat z diakritiky",
                "Po napsání písmene s háčkem/čárkou se klávesnice vrátí na ABC.",
                s.autoReturnDiacritics,
            ) { on -> vm.updateSettings { it.copy(autoReturnDiacritics = on) } }
            ToggleRow(
                "Přeskakovat vyplněná",
                "Kurzor po napsání skočí na další prázdné políčko slova.",
                s.skipFilled,
            ) { on -> vm.updateSettings { it.copy(skipFilled = on) } }
            ToggleRow("Vibrace klávesnice", "Jemná odezva při stisku klávesy.", s.haptics) { on ->
                vm.updateSettings { it.copy(haptics = on) }
            }
            SectionTitle("Vzhled")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Skin.entries.forEach { sk ->
                    val owned = sk in vm.profile.ownedSkins
                    SmallButton(
                        (if (!owned) "🔒 " else "") + sk.title,
                        primary = sk == vm.profile.activeSkin,
                    ) { vm.buyOrUseSkin(sk) }
                }
            }
            Text("Zamčené vzhledy koupíš v Obchodě → Vzhled.", color = c.muted, fontSize = 12.sp)
            SectionTitle("Postup")
            SmallButton("Vymazat veškerý postup", primary = false) { confirmReset = true }
            Spacer(Modifier.height(8.dp))
            Text(
                "Tip: dlouhým podržením písmene napíšeš jeho variantu s diakritikou (C → Č, S → Š, E → É). " +
                    "Ě a Ů najdeš na vrstvě ÁČ. CH se píše jako dvě písmena C + H.",
                color = c.muted, fontSize = 13.sp,
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Vymazat postup?") },
            text = { Text("Smažou se mince, vylepšení, vyřešené i rozehrané křížovky. Nelze vrátit.") },
            confirmButton = { TextButton(onClick = { confirmReset = false; vm.resetAllProgress() }) { Text("Vymazat") } },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Zrušit") } },
        )
    }
}

@Composable
private fun SectionTitle(t: String) {
    val c = LocalGameColors.current
    Text(t, color = c.accent, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalGameColors.current
    Card(onClick = { onChange(!checked) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = c.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                Text(desc, color = c.muted, fontSize = 12.sp)
            }
            Spacer(Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent),
            )
        }
    }
}
