package com.markduenas.antonymizer.monetization

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RemoveAdsEntitlementTest {

    @Test
    fun emptyPurchasesClearsEntitlement() {
        assertFalse(hasRemoveAdsEntitlement(emptyList()))
    }

    @Test
    fun purchasedRemoveAdsGrantsEntitlement() {
        val records = listOf(
            EntitlementRecord(
                productIds = listOf(BillingManager.PRODUCT_REMOVE_ADS),
                isPurchased = true,
            )
        )
        assertTrue(hasRemoveAdsEntitlement(records))
    }

    @Test
    fun pendingOrNonPurchasedRemoveAdsDoesNotGrantEntitlement() {
        val records = listOf(
            EntitlementRecord(
                productIds = listOf(BillingManager.PRODUCT_REMOVE_ADS),
                isPurchased = false,
            )
        )
        assertFalse(hasRemoveAdsEntitlement(records))
    }

    @Test
    fun unrelatedProductDoesNotGrantEntitlement() {
        val records = listOf(
            EntitlementRecord(
                productIds = listOf("other_product"),
                isPurchased = true,
            )
        )
        assertFalse(hasRemoveAdsEntitlement(records))
    }

    @Test
    fun mixedRecordsWithPurchasedRemoveAdsGrantsEntitlement() {
        val records = listOf(
            EntitlementRecord(productIds = listOf("other_product"), isPurchased = true),
            EntitlementRecord(productIds = listOf(BillingManager.PRODUCT_REMOVE_ADS), isPurchased = false),
            EntitlementRecord(productIds = listOf(BillingManager.PRODUCT_REMOVE_ADS), isPurchased = true),
        )
        assertTrue(hasRemoveAdsEntitlement(records))
    }
}
