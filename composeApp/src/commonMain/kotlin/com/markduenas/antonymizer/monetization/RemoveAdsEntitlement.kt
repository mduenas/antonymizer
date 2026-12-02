package com.markduenas.antonymizer.monetization

/**
 * Platform-independent representation of a store purchase record for entitlement reconciliation.
 */
data class EntitlementRecord(
    val productIds: List<String>,
    val isPurchased: Boolean,
)

/**
 * Returns true if any active (purchased) record grants [BillingManager.PRODUCT_REMOVE_ADS].
 * Used on Android launch/restore to clear stale local `ads_removed` state after a refund or revocation.
 */
fun hasRemoveAdsEntitlement(records: List<EntitlementRecord>): Boolean =
    records.any { it.isPurchased && BillingManager.PRODUCT_REMOVE_ADS in it.productIds }
