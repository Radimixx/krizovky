package cz.radimixx.krizovky.data

/** Obtížnost křížovky: základní odměna a časový limit pro časový režim. */
enum class Difficulty(val label: String, val baseReward: Int, val timeLimitSec: Int, val stars: Int) {
    EASY("Snadná", 50, 8 * 60, 1),
    MEDIUM("Střední", 80, 14 * 60, 2),
    HARD("Těžká", 120, 20 * 60, 3);

    companion object {
        fun from(s: String): Difficulty = entries.firstOrNull { it.name == s } ?: MEDIUM
    }
}

enum class Direction(val arrow: String, val label: String) {
    ACROSS("→", "vodorovně"),
    DOWN("↓", "svisle");

    fun toggle(): Direction = if (this == ACROSS) DOWN else ACROSS
}

data class Clue(
    val number: Int,
    val direction: Direction,
    val row: Int,
    val col: Int,
    val answer: String,
    val text: String,
) {
    val length: Int get() = answer.length
    val key: String get() = "$number${direction.name.first()}"

    /** Indexy buněk (row * width + col), které slovo zabírá. */
    fun cellIndices(width: Int): List<Int> = List(length) { i ->
        if (direction == Direction.ACROSS) row * width + col + i else (row + i) * width + col
    }
}

data class Secret(val answer: String, val clue: String, val cells: List<Int>)

data class Puzzle(
    val id: String,
    val pack: String,
    val title: String,
    val difficulty: Difficulty,
    val width: Int,
    val height: Int,
    /** Řešení řádek po řádku, '#' = černé pole. */
    val rows: List<String>,
    val clues: List<Clue>,
    val secret: Secret,
) {
    val size: Int get() = width * height
    val solution: String = rows.joinToString("")

    fun isBlock(index: Int): Boolean = solution[index] == BLOCK
    fun row(index: Int): Int = index / width
    fun col(index: Int): Int = index % width

    /** Čísla v rozích buněk, kde začíná nějaké slovo. */
    val numbers: Map<Int, Int> by lazy {
        clues.associate { (it.row * width + it.col) to it.number }
    }

    /** Pro každou buňku seznam slov, kterými prochází. */
    val cluesByCell: Map<Int, List<Clue>> by lazy {
        val m = HashMap<Int, MutableList<Clue>>()
        for (c in clues) for (i in c.cellIndices(width)) m.getOrPut(i) { mutableListOf() }.add(c)
        m
    }

    val secretSet: Set<Int> by lazy { secret.cells.toSet() }

    fun clueAt(index: Int, dir: Direction): Clue? = cluesByCell[index]?.firstOrNull { it.direction == dir }

    val letterCount: Int get() = solution.count { it != BLOCK }

    companion object {
        const val BLOCK = '#'
    }
}

data class PuzzlePack(
    val id: String,
    val title: String,
    val description: String,
    val priceCoins: Int,
    val priceGems: Int,
    val puzzleIds: List<String>,
) {
    val isFree: Boolean get() = priceCoins == 0 && priceGems == 0
}

/** Česká abeceda použitelná v křížovkách. */
object CzechAlphabet {
    const val BASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    const val DIACRITICS = "ÁČĎÉĚÍŇÓŘŠŤÚŮÝŽ"
    const val ALL = BASE + DIACRITICS

    /** Varianta s háčkem/čárkou pro dlouhé podržení klávesy. */
    val LONG_PRESS: Map<Char, Char> = mapOf(
        'A' to 'Á', 'C' to 'Č', 'D' to 'Ď', 'E' to 'É', 'I' to 'Í', 'N' to 'Ň',
        'O' to 'Ó', 'R' to 'Ř', 'S' to 'Š', 'T' to 'Ť', 'U' to 'Ú', 'Y' to 'Ý', 'Z' to 'Ž',
    )

    fun isValid(ch: Char): Boolean = ch.uppercaseChar() in ALL
}
