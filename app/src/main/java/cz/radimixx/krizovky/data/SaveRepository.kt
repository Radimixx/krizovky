package cz.radimixx.krizovky.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.radimixx.krizovky.game.Economy
import cz.radimixx.krizovky.game.Skin
import cz.radimixx.krizovky.game.UpgradeType
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

data class CompletedInfo(val stars: Int, val bestTimeSec: Int)

data class Settings(
    val timeMode: Boolean = false,
    val errorMode: Boolean = false,
    val autoReturnDiacritics: Boolean = true,
    val skipFilled: Boolean = true,
    val haptics: Boolean = true,
    val secretHighlight: Boolean = true,
)

data class PlayerProfile(
    val coins: Int = Economy.START_COINS,
    val gems: Int = Economy.START_GEMS,
    val upgrades: Map<UpgradeType, Int> = emptyMap(),
    val ownedSkins: Set<Skin> = setOf(Skin.PAPER),
    val activeSkin: Skin = Skin.PAPER,
    val secretHighlightOwned: Boolean = false,
    val unlockedPacks: Set<String> = setOf("zakladni"),
    val completed: Map<String, CompletedInfo> = emptyMap(),
    val noAds: Boolean = false,
    val starterPackBought: Boolean = false,
    val perfectStreak: Int = 0,
    val lastDailyClaimDay: Long = -1,
    val dailyStreak: Int = 0,
    val dailyChallengeDoneDay: Long = -1,
    val completedSinceAd: Int = 0,
    val lastPlayedId: String? = null,
    val settings: Settings = Settings(),
) {
    fun level(u: UpgradeType): Int = upgrades[u] ?: 0
    val totalStars: Int get() = completed.values.sumOf { it.stars }
}

object ProfileCodec {
    fun encode(p: PlayerProfile): String = JSONObject().apply {
        put("coins", p.coins)
        put("gems", p.gems)
        put("upgrades", JSONObject().apply { p.upgrades.forEach { (k, v) -> put(k.name, v) } })
        put("skins", JSONArray(p.ownedSkins.map { it.name }))
        put("skin", p.activeSkin.name)
        put("secretHighlightOwned", p.secretHighlightOwned)
        put("packs", JSONArray(p.unlockedPacks.toList()))
        put("completed", JSONObject().apply {
            p.completed.forEach { (k, v) -> put(k, JSONObject().put("stars", v.stars).put("time", v.bestTimeSec)) }
        })
        put("noAds", p.noAds)
        put("starter", p.starterPackBought)
        put("perfectStreak", p.perfectStreak)
        put("lastDaily", p.lastDailyClaimDay)
        put("dailyStreak", p.dailyStreak)
        put("dailyChallenge", p.dailyChallengeDoneDay)
        put("sinceAd", p.completedSinceAd)
        put("lastPlayed", p.lastPlayedId ?: "")
        val s = p.settings
        put("settings", JSONObject().apply {
            put("timeMode", s.timeMode)
            put("errorMode", s.errorMode)
            put("autoReturn", s.autoReturnDiacritics)
            put("skipFilled", s.skipFilled)
            put("haptics", s.haptics)
            put("secretHighlight", s.secretHighlight)
        })
    }.toString()

    fun decode(json: String?): PlayerProfile {
        if (json.isNullOrBlank()) return PlayerProfile()
        return try {
            val o = JSONObject(json)
            val upg = o.optJSONObject("upgrades")
            val upgrades = UpgradeType.entries.mapNotNull { u ->
                val lvl = upg?.optInt(u.name, 0) ?: 0
                if (lvl > 0) u to lvl.coerceAtMost(u.maxLevel) else null
            }.toMap()
            val skinsArr = o.optJSONArray("skins")
            val skins = buildSet<Skin> {
                add(Skin.PAPER)
                if (skinsArr != null) for (i in 0 until skinsArr.length()) {
                    Skin.entries.firstOrNull { it.name == skinsArr.getString(i) }?.let { add(it) }
                }
            }
            val packsArr = o.optJSONArray("packs")
            val packs = buildSet<String> {
                add("zakladni")
                if (packsArr != null) for (i in 0 until packsArr.length()) add(packsArr.getString(i))
            }
            val comp = o.optJSONObject("completed")
            val completed = buildMap<String, CompletedInfo> {
                if (comp != null) for (k in comp.keys()) {
                    val c = comp.getJSONObject(k)
                    put(k, CompletedInfo(c.optInt("stars", 1), c.optInt("time", 0)))
                }
            }
            val so = o.optJSONObject("settings") ?: JSONObject()
            val active = Skin.entries.firstOrNull { it.name == o.optString("skin") } ?: Skin.PAPER
            PlayerProfile(
                coins = o.optInt("coins", Economy.START_COINS),
                gems = o.optInt("gems", Economy.START_GEMS),
                upgrades = upgrades,
                ownedSkins = skins,
                activeSkin = if (active in skins) active else Skin.PAPER,
                secretHighlightOwned = o.optBoolean("secretHighlightOwned"),
                unlockedPacks = packs,
                completed = completed,
                noAds = o.optBoolean("noAds"),
                starterPackBought = o.optBoolean("starter"),
                perfectStreak = o.optInt("perfectStreak"),
                lastDailyClaimDay = o.optLong("lastDaily", -1),
                dailyStreak = o.optInt("dailyStreak"),
                dailyChallengeDoneDay = o.optLong("dailyChallenge", -1),
                completedSinceAd = o.optInt("sinceAd"),
                lastPlayedId = o.optString("lastPlayed").ifBlank { null },
                settings = Settings(
                    timeMode = so.optBoolean("timeMode", false),
                    errorMode = so.optBoolean("errorMode", false),
                    autoReturnDiacritics = so.optBoolean("autoReturn", true),
                    skipFilled = so.optBoolean("skipFilled", true),
                    haptics = so.optBoolean("haptics", true),
                    secretHighlight = so.optBoolean("secretHighlight", true),
                ),
            )
        } catch (e: Exception) {
            PlayerProfile()
        }
    }
}

private val Context.dataStore by preferencesDataStore(name = "krizovky_save")

/** Trvalé ukládání profilu a rozehraných křížovek (Jetpack DataStore). */
class SaveRepository(context: Context) {
    private val store = context.applicationContext.dataStore
    private val profileKey = stringPreferencesKey("profile")
    private fun progressKey(id: String): Preferences.Key<String> = stringPreferencesKey("progress_$id")

    suspend fun loadProfile(): PlayerProfile = ProfileCodec.decode(store.data.first()[profileKey])

    suspend fun saveProfile(p: PlayerProfile) {
        store.edit { it[profileKey] = ProfileCodec.encode(p) }
    }

    suspend fun loadProgress(id: String): String? = store.data.first()[progressKey(id)]

    suspend fun saveProgress(id: String, json: String) {
        store.edit { it[progressKey(id)] = json }
    }

    suspend fun clearProgress(id: String) {
        store.edit { it.remove(progressKey(id)) }
    }

    suspend fun inProgressIds(): Set<String> =
        store.data.first().asMap().keys.map { it.name }.filter { it.startsWith("progress_") }
            .map { it.removePrefix("progress_") }.toSet()

    suspend fun resetAll() {
        store.edit { it.clear() }
    }
}
