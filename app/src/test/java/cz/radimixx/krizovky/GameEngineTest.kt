package cz.radimixx.krizovky

import cz.radimixx.krizovky.data.Direction
import cz.radimixx.krizovky.data.Puzzle
import cz.radimixx.krizovky.data.PuzzleParser
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.game.GameEngine
import cz.radimixx.krizovky.game.ProgressCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameEngineTest {
    private fun puzzle(id: String = "zakladni_01"): Puzzle =
        PuzzleParser.parsePuzzle(File("src/main/assets/puzzles/$id.json").readText())

    @Test
    fun typingAllWordsSolvesPuzzle() {
        val p = puzzle()
        var s = GameEngine.newGame(p, 1, 0)
        for (c in p.clues) {
            s = GameEngine.selectClue(s, c)
            // zápis malými písmeny s diakritikou – musí se převést na velká
            for ((k, i) in c.cellIndices(p.width).withIndex()) {
                s = s.copy(cursor = i, direction = c.direction)
                s = GameEngine.input(s, c.answer[k].lowercaseChar(), skipFilled = false).state
            }
        }
        assertTrue(s.isFull)
        assertTrue(s.isSolved)
        assertEquals(p.secret.answer, s.secretProgress)
    }

    @Test
    fun cursorAdvancesWithinWordAndDeleteGoesBack() {
        val p = puzzle()
        val clue = p.clues.first { it.length >= 3 }
        var s = GameEngine.selectClue(GameEngine.newGame(p, 0, 0), clue)
        val cells = clue.cellIndices(p.width)
        assertEquals(cells[0], s.cursor)
        s = GameEngine.input(s, 'Ř', skipFilled = true).state
        assertEquals('Ř', s.entry(cells[0]))
        assertEquals(cells[1], s.cursor)
        s = GameEngine.delete(s) // prázdné -> zpět a smazat
        assertEquals(cells[0], s.cursor)
        assertTrue(s.isEmpty(cells[0]))
    }

    @Test
    fun revealCheckAndFix() {
        val p = puzzle("zakladni_04")
        var s = GameEngine.newGame(p, 0, 0)
        val clue = s.currentClue!!
        s = GameEngine.revealWord(s)
        assertTrue(s.isWordComplete(clue))
        assertTrue(clue.cellIndices(p.width).all { it in s.revealed && s.isCorrect(it) })

        // chybné písmeno jinde
        val other = p.clues.first { c -> c.cellIndices(p.width).any { it !in s.revealed } }
        val idx = other.cellIndices(p.width).first { it !in s.revealed }
        val wrongChar = if (p.solution[idx] == 'Ž') 'A' else 'Ž'
        s = GameEngine.input(s.copy(cursor = idx, direction = other.direction), wrongChar, false).state
        s = GameEngine.markWrong(s)
        assertEquals(setOf(idx), s.wrong)
        s = GameEngine.fixWrong(s)
        assertTrue(s.isCorrect(idx))
        assertTrue(s.wrong.isEmpty())
    }

    @Test
    fun selectTogglesDirectionOnCrossing() {
        val p = puzzle()
        val crossing = (0 until p.size).first { (p.cluesByCell[it]?.size ?: 0) == 2 }
        var s = GameEngine.newGame(p, 0, 0)
        s = GameEngine.select(s, crossing)
        val d1 = s.direction
        s = GameEngine.select(s, crossing)
        assertEquals(d1.toggle(), s.direction)
        assertTrue(s.direction == Direction.ACROSS || s.direction == Direction.DOWN)
    }

    @Test
    fun progressRoundTrip() {
        val p = puzzle("zakladni_08")
        var s = GameEngine.newGame(p, 3, 1, isDaily = true)
        s = GameEngine.input(s, 'Č', true).state
        s = GameEngine.revealLetter(s).copy(elapsedSec = 77, lettersRevealed = 1, smartClues = setOf("1A"))
        val back = ProgressCodec.decode(p, ProgressCodec.encode(s))
        assertNotNull(back)
        assertEquals(s, back)
    }

    @Test
    fun rewardsAndStars() {
        val p = puzzle("zakladni_08")
        val perfect = GameEngine.newGame(p, 0, 0)
        val r = Economy.reward(perfect, accuracyLevel = 2, perfectStreak = 3, timeMode = false, errorMode = false, dailyBonus = false, alreadyCompleted = false)
        assertEquals(3, r.stars)
        assertEquals(120 + 120 * 45 / 100 + 30, r.total)
        assertEquals(1, r.gems) // první dořešení těžké
        val hinted = perfect.copy(wordsRevealed = 2)
        assertEquals(1, Economy.stars(hinted))
        val replay = Economy.reward(hinted, 0, 0, false, false, false, alreadyCompleted = true)
        assertFalse(replay.total > 60)
    }
}
