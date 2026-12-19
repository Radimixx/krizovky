package cz.radimixx.krizovky

import cz.radimixx.krizovky.data.CzechAlphabet
import cz.radimixx.krizovky.data.Direction
import cz.radimixx.krizovky.data.Puzzle
import cz.radimixx.krizovky.data.PuzzleParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Ověří, že všechny vestavěné křížovky jsou konzistentní a hratelné. */
class PuzzleDataTest {
    private val dir = File("src/main/assets/puzzles")

    private fun loadAll(): List<Puzzle> {
        val packs = PuzzleParser.parseIndex(File(dir, "index.json").readText())
        return packs.flatMap { p -> p.puzzleIds.map { PuzzleParser.parsePuzzle(File(dir, "$it.json").readText()) } }
    }

    @Test
    fun atLeastTenPuzzlesInAllDifficulties() {
        val all = loadAll()
        assertTrue(all.size >= 10)
        assertEquals(3, all.map { it.difficulty }.toSet().size)
        assertEquals(all.size, all.map { it.id }.toSet().size)
    }

    @Test
    fun cluesMatchGridAndCoverAllRuns() {
        for (p in loadAll()) {
            for (c in p.clues) {
                val letters = c.cellIndices(p.width).map { p.solution[it] }.joinToString("")
                assertEquals("${p.id} ${c.key}", c.answer, letters)
                assertTrue("${p.id} ${c.answer}", c.answer.all { CzechAlphabet.isValid(it) })
                assertTrue(c.text.isNotBlank())
            }
            // každá souvislá řada 2+ písmen musí být slovo se zadáním
            val starts = p.clues.map { Triple(it.row, it.col, it.direction) }.toSet()
            var runs = 0
            for (r in 0 until p.height) {
                var c = 0
                while (c < p.width) {
                    if (p.isBlock(r * p.width + c)) { c++; continue }
                    val s = c
                    while (c < p.width && !p.isBlock(r * p.width + c)) c++
                    if (c - s >= 2) { runs++; assertTrue("${p.id} A $r,$s", Triple(r, s, Direction.ACROSS) in starts) }
                }
            }
            for (c in 0 until p.width) {
                var r = 0
                while (r < p.height) {
                    if (p.isBlock(r * p.width + c)) { r++; continue }
                    val s = r
                    while (r < p.height && !p.isBlock(r * p.width + c)) r++
                    if (r - s >= 2) { runs++; assertTrue("${p.id} D $s,$c", Triple(s, c, Direction.DOWN) in starts) }
                }
            }
            assertEquals(p.id, p.clues.size, runs)
            // každé písmeno patří aspoň do jednoho slova
            for (i in 0 until p.size) if (!p.isBlock(i)) assertTrue("${p.id} $i", p.cluesByCell[i]?.isNotEmpty() == true)
        }
    }

    @Test
    fun secretIsReadableFromMarkedCells() {
        for (p in loadAll()) {
            val read = p.secret.cells.map { p.solution[it] }.joinToString("")
            assertEquals(p.id, p.secret.answer, read)
            assertEquals(p.secret.cells.size, p.secret.cells.toSet().size)
        }
    }
}
