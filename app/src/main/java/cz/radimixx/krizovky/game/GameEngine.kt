package cz.radimixx.krizovky.game

import cz.radimixx.krizovky.data.Clue
import cz.radimixx.krizovky.data.CzechAlphabet
import cz.radimixx.krizovky.data.Direction
import cz.radimixx.krizovky.data.Puzzle
import org.json.JSONArray
import org.json.JSONObject

/** Neměnný stav rozehrané křížovky. */
data class GameState(
    val puzzle: Puzzle,
    /** Vyplněná písmena; ' ' = prázdné, '#' = černé pole. */
    val entries: String,
    val cursor: Int,
    val direction: Direction,
    val revealed: Set<Int> = emptySet(),
    val wrong: Set<Int> = emptySet(),
    val elapsedSec: Int = 0,
    val mistakes: Int = 0,
    val lettersRevealed: Int = 0,
    val wordsRevealed: Int = 0,
    val checksUsed: Int = 0,
    val smartClues: Set<String> = emptySet(),
    val freeLetters: Int = 0,
    val freeWords: Int = 0,
    val extraTimeSec: Int = 0,
    val extraMistakes: Int = 0,
    val secondChancesUsed: Int = 0,
    val isDaily: Boolean = false,
) {
    val currentClue: Clue?
        get() = puzzle.clueAt(cursor, direction) ?: puzzle.clueAt(cursor, direction.toggle())

    val currentWordCells: Set<Int>
        get() = currentClue?.cellIndices(puzzle.width)?.toSet() ?: emptySet()

    fun entry(i: Int): Char = entries[i]
    fun isEmpty(i: Int): Boolean = entries[i] == ' '
    fun isCorrect(i: Int): Boolean = entries[i] == puzzle.solution[i]

    val isFull: Boolean get() = entries.indices.all { puzzle.isBlock(it) || entries[it] != ' ' }
    val isSolved: Boolean get() = entries == puzzle.solution

    val filledCount: Int get() = entries.count { it != ' ' && it != Puzzle.BLOCK }
    val progress: Float get() = filledCount.toFloat() / puzzle.letterCount

    /** Písmena tajenky, jak je hráč zatím vyplnil (' ' = chybí). */
    val secretProgress: String get() = puzzle.secret.cells.map { entries[it] }.joinToString("")

    val hintsUsedWeight: Int get() = lettersRevealed + wordsRevealed * 2 + checksUsed

    val isPerfect: Boolean get() = lettersRevealed == 0 && wordsRevealed == 0 && checksUsed == 0 && mistakes == 0

    fun isWordComplete(c: Clue): Boolean = c.cellIndices(puzzle.width).all { entries[it] != ' ' }
}

/** Čistá herní logika – bez Androidu, testovatelná v JUnit. */
object GameEngine {

    fun newGame(puzzle: Puzzle, freeLetters: Int, freeWords: Int, isDaily: Boolean = false): GameState {
        val entries = String(CharArray(puzzle.size) { if (puzzle.isBlock(it)) Puzzle.BLOCK else ' ' })
        val first = puzzle.clues.minByOrNull { it.number }!!
        return GameState(
            puzzle = puzzle,
            entries = entries,
            cursor = first.row * puzzle.width + first.col,
            direction = first.direction,
            freeLetters = freeLetters,
            freeWords = freeWords,
            isDaily = isDaily,
        )
    }

    /** Klepnutí na buňku: nová buňka = výběr, stejná buňka = přepnutí směru. */
    fun select(s: GameState, index: Int): GameState {
        if (index !in 0 until s.puzzle.size || s.puzzle.isBlock(index)) return s
        if (index == s.cursor) return toggleDirection(s)
        val dir = if (s.puzzle.clueAt(index, s.direction) != null) s.direction else s.direction.toggle()
        return s.copy(cursor = index, direction = dir)
    }

    fun toggleDirection(s: GameState): GameState {
        val other = s.direction.toggle()
        return if (s.puzzle.clueAt(s.cursor, other) != null) s.copy(direction = other) else s
    }

    fun selectClue(s: GameState, clue: Clue): GameState {
        val cells = clue.cellIndices(s.puzzle.width)
        val target = cells.firstOrNull { s.isEmpty(it) } ?: cells.first()
        return s.copy(cursor = target, direction = clue.direction)
    }

    private fun orderedClues(p: Puzzle): List<Clue> =
        p.clues.sortedWith(compareBy<Clue>({ it.direction.ordinal }, { it.number }))

    fun nextClue(s: GameState, step: Int = 1, onlyIncomplete: Boolean = false): GameState {
        val list = orderedClues(s.puzzle)
        val cur = s.currentClue ?: return s
        val start = list.indexOf(cur)
        for (k in 1..list.size) {
            val c = list[Math.floorMod(start + k * step, list.size)]
            if (!onlyIncomplete || !s.isWordComplete(c)) return selectClue(s, c)
        }
        return s
    }

    data class InputResult(val state: GameState, val wrongLetter: Boolean)

    /** Zápis písmene na pozici kurzoru + automatický posun. */
    fun input(s: GameState, raw: Char, skipFilled: Boolean): InputResult {
        val ch = raw.uppercaseChar()
        if (!CzechAlphabet.isValid(ch)) return InputResult(s, false)
        val i = s.cursor
        var st = s
        var wrongLetter = false
        if (i !in s.revealed) {
            val sb = StringBuilder(s.entries); sb.setCharAt(i, ch)
            wrongLetter = ch != s.puzzle.solution[i]
            st = st.copy(entries = sb.toString(), wrong = st.wrong - i)
        }
        return InputResult(advance(st, skipFilled), wrongLetter)
    }

    private fun advance(s: GameState, skipFilled: Boolean): GameState {
        val clue = s.currentClue ?: return s
        val cells = clue.cellIndices(s.puzzle.width)
        val pos = cells.indexOf(s.cursor)
        val rest = cells.drop(pos + 1)
        val next = if (skipFilled) {
            rest.firstOrNull { s.isEmpty(it) } ?: cells.firstOrNull { s.isEmpty(it) }
        } else {
            rest.firstOrNull()
        }
        if (next != null) return s.copy(cursor = next, direction = clue.direction)
        // konec slova: je-li hotové, skoč na další nedokončené slovo
        return if (s.isWordComplete(clue) && !s.isFull) nextClue(s.copy(direction = clue.direction), 1, onlyIncomplete = true)
        else s.copy(direction = clue.direction)
    }

    fun delete(s: GameState): GameState {
        val i = s.cursor
        if (!s.isEmpty(i) && i !in s.revealed) return clear(s, i)
        val clue = s.currentClue ?: return s
        val cells = clue.cellIndices(s.puzzle.width)
        val pos = cells.indexOf(i)
        if (pos <= 0) return s
        val prev = cells[pos - 1]
        val moved = s.copy(cursor = prev, direction = clue.direction)
        return if (prev in s.revealed) moved else clear(moved, prev)
    }

    private fun clear(s: GameState, i: Int): GameState {
        val sb = StringBuilder(s.entries); sb.setCharAt(i, ' ')
        return s.copy(entries = sb.toString(), wrong = s.wrong - i)
    }

    fun moveCursor(s: GameState, dRow: Int, dCol: Int): GameState {
        var r = s.puzzle.row(s.cursor); var c = s.puzzle.col(s.cursor)
        while (true) {
            r += dRow; c += dCol
            if (r !in 0 until s.puzzle.height || c !in 0 until s.puzzle.width) return s
            val idx = r * s.puzzle.width + c
            if (!s.puzzle.isBlock(idx)) {
                val dir = if (dRow != 0) Direction.DOWN else Direction.ACROSS
                val d = if (s.puzzle.clueAt(idx, dir) != null) dir else s.direction
                return s.copy(cursor = idx, direction = if (s.puzzle.clueAt(idx, d) != null) d else d.toggle())
            }
        }
    }

    /** Odhalí písmeno pod kurzorem (počítadla řeší volající). */
    fun revealLetter(s: GameState, index: Int = s.cursor): GameState {
        if (s.puzzle.isBlock(index) || index in s.revealed) return s
        val sb = StringBuilder(s.entries); sb.setCharAt(index, s.puzzle.solution[index])
        return s.copy(entries = sb.toString(), revealed = s.revealed + index, wrong = s.wrong - index)
    }

    fun revealWord(s: GameState): GameState {
        val clue = s.currentClue ?: return s
        var st = s
        for (i in clue.cellIndices(s.puzzle.width)) if (!st.isCorrect(i)) st = revealLetter(st, i)
        // písmena, která už byla správně, zamkneme také
        return st.copy(revealed = st.revealed + clue.cellIndices(s.puzzle.width))
    }

    /** Vrátí indexy vyplněných, ale chybných buněk. */
    fun findWrong(s: GameState): Set<Int> =
        s.entries.indices.filter { !s.puzzle.isBlock(it) && !s.isEmpty(it) && !s.isCorrect(it) }.toSet()

    fun markWrong(s: GameState): GameState = s.copy(wrong = findWrong(s))

    fun clearWrong(s: GameState): GameState {
        var st = s
        for (i in s.wrong) st = clear(st, i)
        return st.copy(wrong = emptySet())
    }

    fun fixWrong(s: GameState): GameState {
        val sb = StringBuilder(s.entries)
        for (i in s.wrong) sb.setCharAt(i, s.puzzle.solution[i])
        return s.copy(entries = sb.toString(), wrong = emptySet())
    }

    /** Text rozšířené nápovědy pro dané slovo. */
    fun smartClueText(c: Clue): String {
        val len = c.length
        val word = when (len) { 1 -> "písmeno"; in 2..4 -> "písmena"; else -> "písmen" }
        return "$len $word · začíná na „${c.answer.first()}“ · končí na „${c.answer.last()}“"
    }
}

/** Uložení rozehrané hry do JSON (DataStore). */
object ProgressCodec {
    fun encode(s: GameState): String = JSONObject().apply {
        put("id", s.puzzle.id)
        put("entries", s.entries)
        put("cursor", s.cursor)
        put("dir", s.direction.name)
        put("revealed", JSONArray(s.revealed.toList()))
        put("wrong", JSONArray(s.wrong.toList()))
        put("elapsed", s.elapsedSec)
        put("mistakes", s.mistakes)
        put("lettersRevealed", s.lettersRevealed)
        put("wordsRevealed", s.wordsRevealed)
        put("checks", s.checksUsed)
        put("smart", JSONArray(s.smartClues.toList()))
        put("freeLetters", s.freeLetters)
        put("freeWords", s.freeWords)
        put("extraTime", s.extraTimeSec)
        put("extraMistakes", s.extraMistakes)
        put("chances", s.secondChancesUsed)
        put("daily", s.isDaily)
    }.toString()

    fun decode(puzzle: Puzzle, json: String): GameState? = try {
        val o = JSONObject(json)
        val entries = o.getString("entries")
        require(o.getString("id") == puzzle.id && entries.length == puzzle.size)
        fun ints(name: String): Set<Int> {
            val a = o.optJSONArray(name) ?: return emptySet()
            return (0 until a.length()).map { a.getInt(it) }.toSet()
        }
        val smart = o.optJSONArray("smart")
        GameState(
            puzzle = puzzle,
            entries = entries,
            cursor = o.getInt("cursor").coerceIn(0, puzzle.size - 1),
            direction = if (o.optString("dir") == "DOWN") Direction.DOWN else Direction.ACROSS,
            revealed = ints("revealed"),
            wrong = ints("wrong"),
            elapsedSec = o.optInt("elapsed"),
            mistakes = o.optInt("mistakes"),
            lettersRevealed = o.optInt("lettersRevealed"),
            wordsRevealed = o.optInt("wordsRevealed"),
            checksUsed = o.optInt("checks"),
            smartClues = if (smart == null) emptySet() else (0 until smart.length()).map { smart.getString(it) }.toSet(),
            freeLetters = o.optInt("freeLetters"),
            freeWords = o.optInt("freeWords"),
            extraTimeSec = o.optInt("extraTime"),
            extraMistakes = o.optInt("extraMistakes"),
            secondChancesUsed = o.optInt("chances"),
            isDaily = o.optBoolean("daily"),
        )
    } catch (e: Exception) {
        null
    }
}
