package cz.radimixx.krizovky.game

import cz.radimixx.krizovky.data.Difficulty

enum class UpgradeType(val title: String, val description: String, val costs: List<Int>) {
    STARTER_HINTS(
        "Startovní nápovědy",
        "Více odhalení písmen a slov zdarma na začátku každé křížovky.",
        listOf(100, 200, 350, 550, 800),
    ),
    ACCURACY(
        "Bonus za přesnost",
        "Vyšší odměna za křížovku vyřešenou bez nápověd, kontroly a chyb.",
        listOf(150, 300, 500, 750, 1000),
    );

    val maxLevel: Int get() = costs.size
    fun costFor(currentLevel: Int): Int? = costs.getOrNull(currentLevel)
}

enum class Skin(val title: String, val description: String, val priceCoins: Int) {
    PAPER("Klasický papír", "Teplé barvy jako v novinové křížovce", 0),
    DARK("Tmavý režim", "Šetrný k očím večer", 200),
    BW("Vysoký kontrast", "Černobílý režim pro maximální čitelnost", 150),
}

object Economy {
    const val START_COINS = 150
    const val START_GEMS = 5

    const val COST_LETTER = 15
    const val COST_WORD = 40
    const val COST_CHECK = 10
    const val COST_SMART = 5
    const val COST_FIX_PER_LETTER = 5
    const val SECRET_HIGHLIGHT_PRICE = 100

    const val MISTAKE_LIMIT = 5
    const val SECOND_CHANCE_EXTRA_SEC = 3 * 60
    const val SECOND_CHANCE_EXTRA_MISTAKES = 3
    fun secondChanceCost(used: Int): Int = 50 * (used + 1)

    const val REWARDED_AD_COINS = 25
    const val GEMS_EXCHANGE = 5
    const val GEMS_EXCHANGE_COINS = 300

    fun freeLetters(starterLevel: Int): Int = 1 + starterLevel
    fun freeWords(starterLevel: Int): Int = starterLevel / 2

    data class Reward(
        val base: Int,
        val accuracyBonus: Int,
        val streakBonus: Int,
        val modeBonus: Int,
        val dailyMultiplier: Int,
        val replayPenalty: Boolean,
        val gems: Int,
        val stars: Int,
    ) {
        val total: Int
            get() {
                val sum = (base + accuracyBonus + streakBonus + modeBonus) * dailyMultiplier
                return if (replayPenalty) maxOf(5, sum / 4) else sum
            }
    }

    fun stars(s: GameState): Int = when {
        s.isPerfect -> 3
        s.hintsUsedWeight <= 2 -> 2
        else -> 1
    }

    fun reward(
        s: GameState,
        accuracyLevel: Int,
        perfectStreak: Int,
        timeMode: Boolean,
        errorMode: Boolean,
        dailyBonus: Boolean,
        alreadyCompleted: Boolean,
    ): Reward {
        val d: Difficulty = s.puzzle.difficulty
        val base = d.baseReward
        val perfect = s.isPerfect
        val acc = if (perfect) base * (25 + 10 * accuracyLevel) / 100 else 0
        val streak = if (perfect) minOf(perfectStreak, 5) * 10 else 0
        var mode = 0
        if (timeMode) mode += base / 5
        if (errorMode) mode += base / 5
        val gems = (if (dailyBonus) 1 else 0) + (if (!alreadyCompleted && d == Difficulty.HARD) 1 else 0)
        return Reward(
            base = base,
            accuracyBonus = acc,
            streakBonus = streak,
            modeBonus = mode,
            dailyMultiplier = if (dailyBonus) 2 else 1,
            replayPenalty = alreadyCompleted && !dailyBonus,
            gems = gems,
            stars = stars(s),
        )
    }

    /** Odměny za denní přihlášení: den 1–7 série. */
    data class DailyGift(val coins: Int, val gems: Int)

    val DAILY_GIFTS = listOf(
        DailyGift(30, 0), DailyGift(40, 0), DailyGift(50, 0), DailyGift(60, 1),
        DailyGift(80, 0), DailyGift(100, 0), DailyGift(150, 2),
    )
}
