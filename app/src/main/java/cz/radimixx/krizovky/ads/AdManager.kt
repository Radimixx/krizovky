package cz.radimixx.krizovky.ads

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class AdKind { REWARDED, INTERSTITIAL }

data class AdRequest(val kind: AdKind, val onReward: () -> Unit, val onClosed: () -> Unit)

/**
 * Rozhraní reklam. Ostrá verze = AdMob (RewardedAd / InterstitialAd)
 * se stejnými metodami; FakeAdManager jen zobrazí testovací překryv.
 */
interface AdManager {
    val isTestMode: Boolean
    fun showRewarded(onReward: () -> Unit, onClosed: () -> Unit = {})
    fun showInterstitial(onClosed: () -> Unit = {})
}

class FakeAdManager : AdManager {
    override val isTestMode: Boolean = true

    /** Aktuálně „přehrávaná“ testovací reklama – UI ji vykreslí jako překryv. */
    var current by mutableStateOf<AdRequest?>(null)
        private set

    override fun showRewarded(onReward: () -> Unit, onClosed: () -> Unit) {
        current = AdRequest(AdKind.REWARDED, onReward, onClosed)
    }

    override fun showInterstitial(onClosed: () -> Unit) {
        current = AdRequest(AdKind.INTERSTITIAL, {}, onClosed)
    }

    /** Zavolá UI po dokoukání (completed = true) nebo zavření (false). */
    fun finish(completed: Boolean) {
        val req = current ?: return
        current = null
        if (completed) req.onReward()
        req.onClosed()
    }
}
