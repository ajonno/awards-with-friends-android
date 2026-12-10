package com.aamsco.awardswithfriends.data.repository

import com.android.billingclient.api.Purchase

/** The parts of a Play purchase that decide access, so the rules can be tested without Play. */
internal data class OwnedPurchase(
    val productIds: List<String>,
    val purchaseState: Int,
    val isAcknowledged: Boolean,
)

internal fun Purchase.toOwnedPurchase() = OwnedPurchase(
    productIds = products,
    purchaseState = purchaseState,
    isAcknowledged = isAcknowledged,
)

/** Which purchases unlock competitions and which still need acknowledging. */
internal object BillingEntitlement {

    /** Only a completed purchase of the competitions product unlocks; a pending one does not. */
    fun grantsCompetitions(purchase: OwnedPurchase): Boolean =
        purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
            BillingRepository.COMPETITIONS_PRODUCT_ID in purchase.productIds

    fun hasCompetitionsAccess(purchases: List<OwnedPurchase>): Boolean =
        purchases.any(::grantsCompetitions)

    /** Play refunds a completed purchase that is not acknowledged within three days. */
    fun needsAcknowledgement(purchase: OwnedPurchase): Boolean =
        purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged
}
