package cz.radimixx.krizovky.data

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Zdroj křížovek. Dnes čte z assets (offline), později lze přidat
 * např. stahování dalších balíčků – UI pracuje jen s tímto rozhraním.
 */
interface PuzzleRepository {
    suspend fun packs(): List<PuzzlePack>
    suspend fun puzzle(id: String): Puzzle
    suspend fun allPuzzles(): List<Puzzle>
}

class AssetPuzzleRepository(
    private val assets: AssetManager,
    private val folder: String = "puzzles",
) : PuzzleRepository {

    private var packsCache: List<PuzzlePack>? = null
    private val puzzleCache = HashMap<String, Puzzle>()

    override suspend fun packs(): List<PuzzlePack> = withContext(Dispatchers.IO) {
        packsCache ?: PuzzleParser.parseIndex(read("$folder/index.json")).also { packsCache = it }
    }

    override suspend fun puzzle(id: String): Puzzle = withContext(Dispatchers.IO) {
        synchronized(puzzleCache) { puzzleCache[id] } ?: PuzzleParser.parsePuzzle(read("$folder/$id.json")).also {
            synchronized(puzzleCache) { puzzleCache[id] = it }
        }
    }

    override suspend fun allPuzzles(): List<Puzzle> = packs().flatMap { p -> p.puzzleIds.map { puzzle(it) } }

    private fun read(path: String): String = assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
}

object PuzzleParser {
    fun parseIndex(json: String): List<PuzzlePack> {
        val root = JSONObject(json)
        val arr = root.getJSONArray("packs")
        return List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            val files = o.getJSONArray("puzzles")
            PuzzlePack(
                id = o.getString("id"),
                title = o.getString("title"),
                description = o.optString("description"),
                priceCoins = o.optInt("priceCoins", 0),
                priceGems = o.optInt("priceGems", 0),
                puzzleIds = List(files.length()) { j -> files.getString(j).removeSuffix(".json") },
            )
        }
    }

    fun parsePuzzle(json: String): Puzzle {
        val o = JSONObject(json)
        val width = o.getInt("width")
        val height = o.getInt("height")
        val rowsArr = o.getJSONArray("rows")
        val rows = List(rowsArr.length()) { rowsArr.getString(it) }
        require(rows.size == height && rows.all { it.length == width }) { "Neplatná mřížka ${o.getString("id")}" }
        val cl = o.getJSONArray("clues")
        val clues = List(cl.length()) { i ->
            val c = cl.getJSONObject(i)
            Clue(
                number = c.getInt("number"),
                direction = if (c.getString("dir") == "DOWN") Direction.DOWN else Direction.ACROSS,
                row = c.getInt("row"),
                col = c.getInt("col"),
                answer = c.getString("answer"),
                text = c.getString("clue"),
            )
        }
        val s = o.getJSONObject("secret")
        val sc = s.getJSONArray("cells")
        val cells = List(sc.length()) { i ->
            val p = sc.getJSONArray(i)
            p.getInt(0) * width + p.getInt(1)
        }
        return Puzzle(
            id = o.getString("id"),
            pack = o.getString("pack"),
            title = o.getString("title"),
            difficulty = Difficulty.from(o.getString("difficulty")),
            width = width,
            height = height,
            rows = rows,
            clues = clues,
            secret = Secret(s.getString("answer"), s.getString("clue"), cells),
        )
    }
}
