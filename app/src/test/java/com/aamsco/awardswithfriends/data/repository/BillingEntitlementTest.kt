package com.aamsco.awardswithfriends.data.repository

import com.android.billingclient.api.Purchase.PurchaseState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for who gets competitions access after the Billing 8 upgrade (CODE_REVIEW.md H7). */
class BillingEntitlementTest {

    private val product = BillingRepository.COMPETITIONS_PRODUCT_ID

    private fun owned(
        productIds: List<String> = listOf(product),
        state: Int = PurchaseState.PURCHASED,
        acknowledged: Boolean = true,
    ) = OwnedPurchase(productIds, state, acknowledged)

    @Test
    fun `product id matches the Play Console product`() {
        assertEquals("com.awardswithfriends.competitions", product)
    }

    @Test
    fun `completed purchase of the product grants access`() {
        assertTrue(BillingEntitlement.grantsCompetitions(owned()))
    }

    @Test
    fun `unacknowledged completed purchase still grants access`() {
        assertTrue(BillingEntitlement.grantsCompetitions(owned(acknowledged = false)))
    }

    @Test
    fun `pending purchase does not grant access`() {
        assertFalse(BillingEntitlement.grantsCompetitions(owned(state = PurchaseState.PENDING)))
    }

    @Test
    fun `unspecified state does not grant access`() {
        assertFalse(BillingEntitlement.grantsCompetitions(owned(state = PurchaseState.UNSPECIFIED_STATE)))
    }

    @Test
    fun `completed purchase of another product does not grant access`() {
        assertFalse(BillingEntitlement.grantsCompetitions(owned(productIds = listOf("other.product"))))
    }

    @Test
    fun `purchase holding several products grants access when one is ours`() {
        assertTrue(BillingEntitlement.grantsCompetitions(owned(productIds = listOf("other.product", product))))
    }

    @Test
    fun `purchase with no products does not grant access`() {
        assertFalse(BillingEntitlement.grantsCompetitions(owned(productIds = emptyList())))
    }

    @Test
    fun `no purchases means no access`() {
        assertFalse(BillingEntitlement.hasCompetitionsAccess(emptyList()))
    }

    @Test
    fun `only pending purchases means no access`() {
        assertFalse(
            BillingEntitlement.hasCompetitionsAccess(
                listOf(owned(state = PurchaseState.PENDING), owned(state = PurchaseState.PENDING))
            )
        )
    }

    @Test
    fun `one completed purchase among others grants access`() {
        assertTrue(
            BillingEntitlement.hasCompetitionsAccess(
                listOf(
                    owned(state = PurchaseState.PENDING),
                    owned(productIds = listOf("other.product")),
                    owned(),
                )
            )
        )
    }

    @Test
    fun `completed unacknowledged purchase needs acknowledging`() {
        assertTrue(BillingEntitlement.needsAcknowledgement(owned(acknowledged = false)))
    }

    @Test
    fun `acknowledged purchase does not need acknowledging again`() {
        assertFalse(BillingEntitlement.needsAcknowledgement(owned(acknowledged = true)))
    }

    @Test
    fun `pending purchase is not acknowledged before it completes`() {
        assertFalse(
            BillingEntitlement.needsAcknowledgement(owned(state = PurchaseState.PENDING, acknowledged = false))
        )
    }

    @Test
    fun `completed purchase of another product is still acknowledged`() {
        // Matches the code before the upgrade: every completed purchase is acknowledged.
        assertTrue(
            BillingEntitlement.needsAcknowledgement(owned(productIds = listOf("other.product"), acknowledged = false))
        )
    }
}
