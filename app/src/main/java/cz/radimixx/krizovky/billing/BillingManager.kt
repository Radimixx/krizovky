package cz.radimixx.krizovky.billing

import android.app.Activity

data class Product(
    val id: String,
    val title: String,
    val description: String,
    val priceLabel: String,
    val oneTime: Boolean = false,
)

sealed interface PurchaseResult {
    data class Success(val productId: String) : PurchaseResult
    data object Cancelled : PurchaseResult
    data class Error(val message: String) : PurchaseResult
}

/**
 * Rozhraní pro nákupy v aplikaci. Pro ostrou verzi stačí napsat
 * PlayBillingManager (Google Play Billing 7+/8) se stejným rozhraním
 * a vyměnit ho v AppViewModelu – zbytek hry se nemění.
 */
interface BillingManager {
    val isTestMode: Boolean
    val products: List<Product>
    fun purchase(activity: Activity?, productId: String, onResult: (PurchaseResult) -> Unit)
    /** Obnovení jednorázových nákupů (No Ads, Startovní balíček). */
    fun restorePurchases(onRestored: (List<String>) -> Unit)
}

object ProductIds {
    const val NO_ADS = "no_ads"
    const val COINS_SMALL = "coins_500"
    const val COINS_LARGE = "coins_2000"
    const val GEMS_20 = "gems_20"
    const val STARTER = "starter_pack"
}

/** Testovací režim: nákupy proběhnou lokálně bez platby. */
class FakeBillingManager : BillingManager {
    private val owned = mutableSetOf<String>()

    override val isTestMode: Boolean = true

    override val products: List<Product> = listOf(
        Product(ProductIds.STARTER, "Startovní balíček", "1000 mincí + 10 💎 + hra bez reklam", "99 Kč", oneTime = true),
        Product(ProductIds.NO_ADS, "Bez reklam", "Navždy vypne reklamy mezi křížovkami", "79 Kč", oneTime = true),
        Product(ProductIds.COINS_SMALL, "Hrst mincí", "500 mincí", "29 Kč"),
        Product(ProductIds.COINS_LARGE, "Truhla mincí", "2000 mincí", "89 Kč"),
        Product(ProductIds.GEMS_20, "Váček drahokamů", "20 💎", "49 Kč"),
    )

    override fun purchase(activity: Activity?, productId: String, onResult: (PurchaseResult) -> Unit) {
        val p = products.firstOrNull { it.id == productId }
        when {
            p == null -> onResult(PurchaseResult.Error("Neznámý produkt"))
            p.oneTime && productId in owned -> onResult(PurchaseResult.Error("Už zakoupeno"))
            else -> {
                if (p.oneTime) owned += productId
                onResult(PurchaseResult.Success(productId))
            }
        }
    }

    override fun restorePurchases(onRestored: (List<String>) -> Unit) = onRestored(owned.toList())
}
