package cz.radimixx.krizovky.ui

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import cz.radimixx.krizovky.ads.FakeAdManager
import cz.radimixx.krizovky.billing.FakeBillingManager
import cz.radimixx.krizovky.billing.Product
import cz.radimixx.krizovky.billing.ProductIds
import cz.radimixx.krizovky.billing.PurchaseResult
import cz.radimixx.krizovky.data.AssetPuzzleRepository
import cz.radimixx.krizovky.data.CompletedInfo
import cz.radimixx.krizovky.data.Difficulty
import cz.radimixx.krizovky.data.PlayerProfile
import cz.radimixx.krizovky.data.Puzzle
import cz.radimixx.krizovky.data.PuzzlePack
import cz.radimixx.krizovky.data.PuzzleRepository
import cz.radimixx.krizovky.data.SaveRepository
import cz.radimixx.krizovky.data.Settings
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.game.GameEngine
import cz.radimixx.krizovky.game.GameState
import cz.radimixx.krizovky.game.ProgressCodec
import cz.radimixx.krizovky.game.Skin
import cz.radimixx.krizovky.game.UpgradeType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class Screen { LOADING, MENU, PUZZLES, GAME, SUMMARY, SHOP, DAILY, SETTINGS }

enum class ShopTab(val title: String) { UPGRADES("Vylepšení"), SKINS("Vzhled"), PACKS("Balíčky"), STORE("Mince a 💎") }

enum class ChanceReason { TIME, MISTAKES }

sealed interface GameDialog {
    data class CheckResult(val wrongCount: Int) : GameDialog
    data class NotEnoughCoins(val needed: Int) : GameDialog
    data class SecondChance(val reason: ChanceReason) : GameDialog
    data object ConfirmRestart : GameDialog
}

data class SummaryData(
    val puzzle: Puzzle,
    val reward: Economy.Reward,
    val timeSec: Int,
    val isDaily: Boolean,
    val mistakes: Int,
    val hintsUsed: Int,
    val nextId: String?,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val repo: PuzzleRepository = AssetPuzzleRepository(app.assets)
    private val save = SaveRepository(app)
    val billing = FakeBillingManager()
    val ads = FakeAdManager()

    var screen by mutableStateOf(Screen.LOADING)
        private set
    var profile by mutableStateOf(PlayerProfile())
        private set
    var packs by mutableStateOf<List<PuzzlePack>>(emptyList())
        private set
    var puzzles by mutableStateOf<Map<String, Puzzle>>(emptyMap())
        private set
    var inProgress by mutableStateOf<Set<String>>(emptySet())
        private set
    var game by mutableStateOf<GameState?>(null)
        private set
    var dialog by mutableStateOf<GameDialog?>(null)
        private set
    var summary by mutableStateOf<SummaryData?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var pendingPurchase by mutableStateOf<Product?>(null)
        private set
    var shopTab by mutableStateOf(ShopTab.UPGRADES)
    var selectedPack by mutableStateOf("zakladni")
    var shakeTick by mutableIntStateOf(0)
        private set

    private var returnTo = Screen.MENU
    private var paused = false
    private var saveJob: Job? = null
    private var fullWarned = false

    val today: Long get() = LocalDate.now().toEpochDay()

    init {
        viewModelScope.launch {
            profile = save.loadProfile()
            packs = repo.packs()
            puzzles = repo.allPuzzles().associateBy { it.id }
            inProgress = save.inProgressIds()
            screen = Screen.MENU
        }
        viewModelScope.launch {
            while (true) {
                delay(1000)
                tick()
            }
        }
    }

    // ---------------------------------------------------------------- navigace

    fun navigate(to: Screen) {
        if (screen == Screen.GAME && to != Screen.GAME) saveGameNow()
        message = null
        screen = to
    }

    /** @return false = systém má zavřít aplikaci */
    fun back(): Boolean {
        when (screen) {
            Screen.MENU, Screen.LOADING -> return false
            Screen.GAME -> {
                if (dialog is GameDialog.SecondChance) return true
                dialog = null
                saveGameNow()
                screen = returnTo
            }
            Screen.SUMMARY -> screen = Screen.PUZZLES
            else -> screen = Screen.MENU
        }
        return true
    }

    fun goBack() {
        back()
    }

    fun onAppPaused() {
        paused = true
        saveGameNow()
    }

    fun onAppResumed() {
        paused = false
    }

    fun showMessage(text: String) {
        message = text
    }

    fun clearMessage() {
        message = null
    }

    // ---------------------------------------------------------------- profil

    private fun updateProfile(f: (PlayerProfile) -> PlayerProfile) {
        profile = f(profile)
        val snapshot = profile
        viewModelScope.launch { save.saveProfile(snapshot) }
    }

    fun updateSettings(f: (Settings) -> Settings) = updateProfile { it.copy(settings = f(it.settings)) }

    fun resetAllProgress() {
        viewModelScope.launch {
            save.resetAll()
            profile = PlayerProfile()
            inProgress = emptySet()
            game = null
            message = "Postup byl vymazán"
        }
    }

    // ---------------------------------------------------------------- výběr křížovek

    fun isPackUnlocked(id: String) = id in profile.unlockedPacks

    val dailyPuzzleId: String?
        get() {
            val ids = packs.filter { isPackUnlocked(it.id) }.flatMap { it.puzzleIds }
            if (ids.isEmpty()) return null
            return ids[Math.floorMod(today, ids.size.toLong()).toInt()]
        }

    val dailyChallengeDone: Boolean get() = profile.dailyChallengeDoneDay == today

    /** Co spustí tlačítko Pokračovat: rozehraná, jinak první nevyřešená. */
    val continueId: String?
        get() {
            profile.lastPlayedId?.let { if (it in inProgress && puzzles.containsKey(it)) return it }
            inProgress.firstOrNull { puzzles.containsKey(it) }?.let { return it }
            return packs.filter { isPackUnlocked(it.id) }.flatMap { it.puzzleIds }
                .firstOrNull { it !in profile.completed }
        }

    fun openPuzzle(id: String, daily: Boolean = false) {
        viewModelScope.launch {
            val p = repo.puzzle(id)
            val saved = save.loadProgress(id)?.let { ProgressCodec.decode(p, it) }
            val lvl = profile.level(UpgradeType.STARTER_HINTS)
            val g = saved ?: GameEngine.newGame(p, Economy.freeLetters(lvl), Economy.freeWords(lvl), daily)
            game = if (daily && !g.isDaily) g.copy(isDaily = true) else g
            if (screen != Screen.GAME) returnTo = if (screen == Screen.SUMMARY) Screen.PUZZLES else screen
            dialog = null
            fullWarned = game?.isFull == true
            summary = null
            updateProfile { it.copy(lastPlayedId = id) }
            screen = Screen.GAME
        }
    }

    fun restartPuzzle() {
        val g = game ?: return
        val lvl = profile.level(UpgradeType.STARTER_HINTS)
        game = GameEngine.newGame(g.puzzle, Economy.freeLetters(lvl), Economy.freeWords(lvl), g.isDaily)
        dialog = null
        fullWarned = false
        saveGameNow()
    }

    fun askRestart() {
        dialog = GameDialog.ConfirmRestart
    }

    // ---------------------------------------------------------------- hra: vstup

    private fun canPlay(): Boolean = game != null && dialog == null && ads.current == null

    fun onCellTap(index: Int) {
        val g = game ?: return
        if (!canPlay()) return
        game = GameEngine.select(g, index)
    }

    fun onToggleDirection() {
        game = game?.let { GameEngine.toggleDirection(it) }
    }

    fun onNextClue(step: Int) {
        game = game?.let { GameEngine.nextClue(it, step) }
    }

    fun onLetter(ch: Char) {
        val g = game ?: return
        if (!canPlay()) return
        val cursor = g.cursor
        val r = GameEngine.input(g, ch, profile.settings.skipFilled)
        var st = r.state
        if (r.wrongLetter && profile.settings.errorMode) {
            st = st.copy(mistakes = st.mistakes + 1, wrong = st.wrong + cursor)
            shakeTick++
            if (st.mistakes >= Economy.MISTAKE_LIMIT + st.extraMistakes) {
                game = st
                dialog = GameDialog.SecondChance(ChanceReason.MISTAKES)
                saveGameSoon()
                return
            }
        }
        game = st
        afterChange()
    }

    fun onDelete() {
        val g = game ?: return
        if (!canPlay()) return
        game = GameEngine.delete(g)
        afterChange()
    }

    private fun afterChange() {
        val g = game ?: return
        saveGameSoon()
        if (g.isSolved) {
            finishPuzzle()
        } else if (g.isFull) {
            if (!fullWarned) {
                fullWarned = true
                message = "Mřížka je plná, ale něco nesedí. Zkus Kontrolu."
            }
        } else {
            fullWarned = false
        }
    }

    // ---------------------------------------------------------------- záchrana a nápovědy

    private fun pay(useFree: Boolean, cost: Int, action: (usedFree: Boolean) -> Unit) {
        when {
            useFree -> action(true)
            cost == 0 -> action(false)
            profile.coins >= cost -> {
                updateProfile { it.copy(coins = it.coins - cost) }
                action(false)
            }
            else -> dialog = GameDialog.NotEnoughCoins(cost)
        }
    }

    fun revealLetter() {
        val g = game ?: return
        if (!canPlay()) return
        if (g.cursor in g.revealed) {
            message = "Toto písmeno už je odhalené"; return
        }
        pay(g.freeLetters > 0, Economy.COST_LETTER) { free ->
            val cur = game ?: return@pay
            var st = GameEngine.revealLetter(cur)
            st = st.copy(lettersRevealed = st.lettersRevealed + 1, freeLetters = if (free) st.freeLetters - 1 else st.freeLetters)
            game = st
            afterChange()
        }
    }

    fun revealWord() {
        val g = game ?: return
        if (!canPlay()) return
        val clue = g.currentClue ?: return
        if (clue.cellIndices(g.puzzle.width).all { it in g.revealed }) {
            message = "Toto slovo už je odhalené"; return
        }
        pay(g.freeWords > 0, Economy.COST_WORD) { free ->
            val cur = game ?: return@pay
            var st = GameEngine.revealWord(cur)
            st = st.copy(wordsRevealed = st.wordsRevealed + 1, freeWords = if (free) st.freeWords - 1 else st.freeWords)
            game = st
            afterChange()
        }
    }

    fun checkBoard() {
        val g = game ?: return
        if (!canPlay()) return
        if (g.filledCount == 0) {
            message = "Nejdřív něco vyplň"; return
        }
        val cost = if (g.puzzle.difficulty == Difficulty.EASY) 0 else Economy.COST_CHECK
        pay(false, cost) {
            val cur = game ?: return@pay
            val st = GameEngine.markWrong(cur).copy(checksUsed = cur.checksUsed + 1)
            game = st
            if (st.wrong.isNotEmpty()) shakeTick++
            dialog = GameDialog.CheckResult(st.wrong.size)
            saveGameSoon()
        }
    }

    fun clearWrongLetters() {
        game = game?.let { GameEngine.clearWrong(it) }
        dialog = null
        afterChange()
    }

    fun fixWrongLetters() {
        val g = game ?: return
        val cost = g.wrong.size * Economy.COST_FIX_PER_LETTER
        dialog = null
        pay(false, cost) {
            val cur = game ?: return@pay
            game = GameEngine.fixWrong(cur).copy(lettersRevealed = cur.lettersRevealed + cur.wrong.size)
            afterChange()
        }
    }

    fun smartClue() {
        val g = game ?: return
        if (!canPlay()) return
        val clue = g.currentClue ?: return
        if (clue.key in g.smartClues) {
            message = "Rozšířená nápověda je už zobrazená"; return
        }
        val cost = if (g.puzzle.difficulty == Difficulty.EASY) 0 else Economy.COST_SMART
        pay(false, cost) {
            val cur = game ?: return@pay
            game = cur.copy(smartClues = cur.smartClues + clue.key)
            saveGameSoon()
        }
    }

    fun dismissDialog() {
        if (dialog is GameDialog.SecondChance) return
        dialog = null
    }

    fun secondChanceCost(): Int = Economy.secondChanceCost(game?.secondChancesUsed ?: 0)

    private fun applySecondChance(reason: ChanceReason) {
        val g = game ?: return
        game = when (reason) {
            ChanceReason.TIME -> g.copy(extraTimeSec = g.extraTimeSec + Economy.SECOND_CHANCE_EXTRA_SEC)
            ChanceReason.MISTAKES -> g.copy(extraMistakes = g.extraMistakes + Economy.SECOND_CHANCE_EXTRA_MISTAKES)
        }.let { it.copy(secondChancesUsed = it.secondChancesUsed + 1) }
        dialog = null
        saveGameSoon()
    }

    fun secondChanceWithCoins() {
        val d = dialog as? GameDialog.SecondChance ?: return
        val cost = secondChanceCost()
        if (profile.coins < cost) {
            message = "Nemáš dost mincí"; return
        }
        updateProfile { it.copy(coins = it.coins - cost) }
        applySecondChance(d.reason)
    }

    fun secondChanceWithAd() {
        val d = dialog as? GameDialog.SecondChance ?: return
        ads.showRewarded(onReward = { applySecondChance(d.reason) })
    }

    fun giveUp() {
        val g = game ?: return
        dialog = null
        game = null
        inProgress = inProgress - g.puzzle.id
        viewModelScope.launch { save.clearProgress(g.puzzle.id) }
        message = "Křížovka byla vzdána. Příště to vyjde!"
        screen = returnTo
    }

    fun watchAdForCoins() {
        ads.showRewarded(onReward = {
            updateProfile { it.copy(coins = it.coins + Economy.REWARDED_AD_COINS) }
            message = "+${Economy.REWARDED_AD_COINS} mincí"
            if (dialog is GameDialog.NotEnoughCoins) dialog = null
        })
    }

    fun timeLimit(g: GameState): Int = g.puzzle.difficulty.timeLimitSec + g.extraTimeSec

    // ---------------------------------------------------------------- čas a ukládání

    private fun tick() {
        val g = game ?: return
        if (screen != Screen.GAME || paused || dialog != null || ads.current != null) return
        val st = g.copy(elapsedSec = g.elapsedSec + 1)
        game = st
        if (profile.settings.timeMode && st.elapsedSec >= timeLimit(st)) {
            dialog = GameDialog.SecondChance(ChanceReason.TIME)
            saveGameNow()
        } else if (st.elapsedSec % 5 == 0) {
            saveGameNow()
        }
    }

    private fun saveGameSoon() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(400)
            persistGame()
        }
    }

    private fun saveGameNow() {
        saveJob?.cancel()
        viewModelScope.launch { persistGame() }
    }

    private suspend fun persistGame() {
        val g = game ?: return
        if (g.isSolved) return
        save.saveProgress(g.puzzle.id, ProgressCodec.encode(g))
        if (g.puzzle.id !in inProgress) inProgress = inProgress + g.puzzle.id
    }

    // ---------------------------------------------------------------- dokončení

    private fun finishPuzzle() {
        val g = game ?: return
        val id = g.puzzle.id
        saveJob?.cancel()
        val daily = g.isDaily && profile.dailyChallengeDoneDay != today
        val already = profile.completed.containsKey(id)
        val newStreak = if (g.isPerfect) profile.perfectStreak + 1 else 0
        val s = profile.settings
        val reward = Economy.reward(
            g, profile.level(UpgradeType.ACCURACY), newStreak, s.timeMode, s.errorMode, daily, already,
        )
        val prev = profile.completed[id]
        val info = CompletedInfo(
            stars = maxOf(prev?.stars ?: 0, reward.stars),
            bestTimeSec = if (prev == null || prev.bestTimeSec == 0) g.elapsedSec else minOf(prev.bestTimeSec, g.elapsedSec),
        )
        val td = today
        updateProfile {
            it.copy(
                coins = it.coins + reward.total,
                gems = it.gems + reward.gems,
                completed = it.completed + (id to info),
                perfectStreak = newStreak,
                dailyChallengeDoneDay = if (daily) td else it.dailyChallengeDoneDay,
                completedSinceAd = it.completedSinceAd + 1,
            )
        }
        inProgress = inProgress - id
        viewModelScope.launch { save.clearProgress(id) }
        summary = SummaryData(
            puzzle = g.puzzle,
            reward = reward,
            timeSec = g.elapsedSec,
            isDaily = daily,
            mistakes = g.mistakes,
            hintsUsed = g.lettersRevealed + g.wordsRevealed + g.checksUsed,
            nextId = nextPuzzleAfter(id),
        )
        game = null
        dialog = null
        screen = Screen.SUMMARY
        if (!profile.noAds && profile.completedSinceAd >= 2) {
            updateProfile { it.copy(completedSinceAd = 0) }
            ads.showInterstitial()
        }
    }

    private fun nextPuzzleAfter(id: String): String? {
        val all = packs.filter { isPackUnlocked(it.id) }.flatMap { it.puzzleIds }
        val start = all.indexOf(id)
        for (k in 1..all.size) {
            val cand = all[(start + k).mod(all.size)]
            if (cand !in profile.completed) return cand
        }
        return null
    }

    // ---------------------------------------------------------------- denní odměna

    val canClaimDaily: Boolean get() = profile.lastDailyClaimDay != today

    /** Index dne v sedmidenní sérii, který by se teď vybral (0..6). */
    val dailyIndex: Int
        get() = if (profile.lastDailyClaimDay == today - 1) profile.dailyStreak % 7
        else if (profile.lastDailyClaimDay == today) (profile.dailyStreak - 1).coerceAtLeast(0) % 7
        else 0

    fun claimDaily() {
        if (!canClaimDaily) return
        val idx = dailyIndex
        val gift = Economy.DAILY_GIFTS[idx]
        val td = today
        updateProfile {
            it.copy(
                coins = it.coins + gift.coins,
                gems = it.gems + gift.gems,
                lastDailyClaimDay = td,
                dailyStreak = idx + 1,
            )
        }
        message = "Získáno: ${gift.coins} mincí" + if (gift.gems > 0) " a ${gift.gems} 💎" else ""
    }

    // ---------------------------------------------------------------- obchod

    fun buyUpgrade(u: UpgradeType) {
        val lvl = profile.level(u)
        val cost = u.costFor(lvl) ?: return
        if (profile.coins < cost) {
            message = "Nemáš dost mincí"; return
        }
        updateProfile { it.copy(coins = it.coins - cost, upgrades = it.upgrades + (u to lvl + 1)) }
        message = "${u.title}: úroveň ${lvl + 1}"
    }

    fun buyOrUseSkin(s: Skin) {
        if (s in profile.ownedSkins) {
            updateProfile { it.copy(activeSkin = s) }
            return
        }
        if (profile.coins < s.priceCoins) {
            message = "Nemáš dost mincí"; return
        }
        updateProfile { it.copy(coins = it.coins - s.priceCoins, ownedSkins = it.ownedSkins + s, activeSkin = s) }
        message = "Vzhled „${s.title}“ zakoupen"
    }

    fun buySecretHighlight() {
        if (profile.secretHighlightOwned) return
        if (profile.coins < Economy.SECRET_HIGHLIGHT_PRICE) {
            message = "Nemáš dost mincí"; return
        }
        updateProfile {
            it.copy(
                coins = it.coins - Economy.SECRET_HIGHLIGHT_PRICE,
                secretHighlightOwned = true,
                settings = it.settings.copy(secretHighlight = true),
            )
        }
        message = "Zvýraznění tajenky zakoupeno"
    }

    fun buyPack(pack: PuzzlePack, withGems: Boolean) {
        if (isPackUnlocked(pack.id)) return
        if (withGems) {
            if (pack.priceGems <= 0 || profile.gems < pack.priceGems) {
                message = "Nemáš dost drahokamů"; return
            }
            updateProfile { it.copy(gems = it.gems - pack.priceGems, unlockedPacks = it.unlockedPacks + pack.id) }
        } else {
            if (profile.coins < pack.priceCoins) {
                message = "Nemáš dost mincí"; return
            }
            updateProfile { it.copy(coins = it.coins - pack.priceCoins, unlockedPacks = it.unlockedPacks + pack.id) }
        }
        message = "Balíček „${pack.title}“ odemčen!"
    }

    fun exchangeGems() {
        if (profile.gems < Economy.GEMS_EXCHANGE) {
            message = "Nemáš dost drahokamů"; return
        }
        updateProfile { it.copy(gems = it.gems - Economy.GEMS_EXCHANGE, coins = it.coins + Economy.GEMS_EXCHANGE_COINS) }
        message = "+${Economy.GEMS_EXCHANGE_COINS} mincí"
    }

    fun requestPurchase(p: Product) {
        if (p.id == ProductIds.NO_ADS && profile.noAds) {
            message = "Reklamy už máš vypnuté"; return
        }
        if (p.id == ProductIds.STARTER && profile.starterPackBought) {
            message = "Startovní balíček už máš"; return
        }
        pendingPurchase = p
    }

    fun cancelPurchase() {
        pendingPurchase = null
    }

    fun confirmPurchase(activity: Activity?) {
        val p = pendingPurchase ?: return
        pendingPurchase = null
        billing.purchase(activity, p.id) { result ->
            when (result) {
                is PurchaseResult.Success -> grant(result.productId)
                is PurchaseResult.Cancelled -> message = "Nákup zrušen"
                is PurchaseResult.Error -> message = result.message
            }
        }
    }

    private fun grant(productId: String) {
        updateProfile {
            when (productId) {
                ProductIds.NO_ADS -> it.copy(noAds = true)
                ProductIds.COINS_SMALL -> it.copy(coins = it.coins + 500)
                ProductIds.COINS_LARGE -> it.copy(coins = it.coins + 2000)
                ProductIds.GEMS_20 -> it.copy(gems = it.gems + 20)
                ProductIds.STARTER -> it.copy(coins = it.coins + 1000, gems = it.gems + 10, noAds = true, starterPackBought = true)
                else -> it
            }
        }
        message = "Děkujeme! Nákup byl připsán (testovací režim)."
    }
}
