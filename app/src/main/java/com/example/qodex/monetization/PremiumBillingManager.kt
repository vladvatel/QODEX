package com.example.qodex.monetization

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class BillingUiState(
    val isConnected: Boolean = false,
    val isLoadingProducts: Boolean = false,
    val isPurchaseInProgress: Boolean = false,
    val planPrices: Map<String, String> = emptyMap(),
    val availablePlanKeys: Set<String> = emptySet(),
    val activePlanId: String? = null,
    val activeTierId: String? = null,
    val isPremiumActive: Boolean = false,
    val hasProAccess: Boolean = false,
    val hasVerifiedEntitlement: Boolean = false
) {
    val areProductsConfigured: Boolean get() = isConnected && availablePlanKeys.isNotEmpty()
}

sealed interface BillingEvent {
    data class PurchaseSuccess(val planId: String) : BillingEvent
    data object PurchasePending : BillingEvent
    data object PurchaseCancelled : BillingEvent
    data object AlreadyOwned : BillingEvent
    data class RestoreCompleted(val foundActive: Boolean) : BillingEvent
    data class Error(val messageRo: String, val messageEn: String) : BillingEvent
}

/**
 * Resolves the highest-rank active QODEX entitlement from Google Play Billing product IDs.
 * Supports all 4 active plans (Start, Go, Plus, Pro) and legacy compatibility IDs.
 * Exposed for unit testing.
 */
object EntitlementResolver {
    fun resolveBestPlan(purchasedProductIds: Collection<String>): ResolvedPlan? {
        return purchasedProductIds
            .mapNotNull { MonetizationConfig.resolveProduct(it) }
            .maxWithOrNull(compareBy<ResolvedPlan> { it.tier.rank }.thenBy { it.cycle.rank })
    }

    fun resolveActivePlanId(purchasedProductIds: Collection<String>): String? =
        resolveBestPlan(purchasedProductIds)?.planKey

    fun resolveActiveTier(activePlanKey: String?): QodexPlanTier? {
        if (activePlanKey.isNullOrBlank()) return null
        return MonetizationConfig.parsePlanKey(activePlanKey)?.first
    }

    fun isAdFree(activePlanKey: String?): Boolean = resolveActiveTier(activePlanKey) != null

    fun hasProIntelligenceAccess(activePlanKey: String?): Boolean =
        resolveActiveTier(activePlanKey) == QodexPlanTier.PRO

    fun satisfiesRequiredTier(activePlanKey: String?, requiredTierId: String?): Boolean {
        val required = QodexPlanTier.fromId(requiredTierId) ?: return resolveActiveTier(activePlanKey) != null
        val active = resolveActiveTier(activePlanKey) ?: return false
        return active.rank >= required.rank
    }
}

class PremiumBillingManager(
    context: Context
) : PurchasesUpdatedListener {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(BillingUiState())
    val state: StateFlow<BillingUiState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    private val productDetailsMap = mutableMapOf<String, ProductDetails>()
    private val offerTokenMap = mutableMapOf<String, String>() // planKey -> offerToken
    private val isConnecting = AtomicBoolean(false)

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            queryProductDetails()
            queryActivePurchases(notifyRestore = false)
            return
        }
        if (!isConnecting.compareAndSet(false, true)) return

        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) {
                    isConnecting.set(false)
                    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        _state.update { it.copy(isConnected = true) }
                        queryProductDetails()
                        queryActivePurchases(notifyRestore = false)
                    } else {
                        _state.update { it.copy(isConnected = false) }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    isConnecting.set(false)
                    _state.update { it.copy(isConnected = false) }
                }
            })
        }.onFailure {
            isConnecting.set(false)
            _state.update { it.copy(isConnected = false) }
        }
    }

    fun queryProductDetails() {
        if (!billingClient.isReady) return
        _state.update { it.copy(isLoadingProducts = true) }

        val subsProducts = MonetizationConfig.activeSubscriptionProductIds.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
        }
        val inAppProducts = MonetizationConfig.activeInAppProductIds.map { id ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(id)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }

        val pendingQueries = AtomicInteger(2)
        val collectedPrices = mutableMapOf<String, String>()
        val collectedKeys = mutableSetOf<String>()

        fun finishOne() {
            if (pendingQueries.decrementAndGet() == 0) {
                _state.update {
                    it.copy(
                        isLoadingProducts = false,
                        planPrices = it.planPrices + collectedPrices,
                        availablePlanKeys = it.availablePlanKeys + collectedKeys
                    )
                }
            }
        }

        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(subsProducts).build()
        ) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                synchronized(productDetailsMap) {
                    queryResult.productDetailsList.forEach { details ->
                        productDetailsMap[details.productId] = details
                        details.subscriptionOfferDetails.orEmpty().forEach { offer ->
                            val resolved = MonetizationConfig.resolveProduct(
                                productId = details.productId,
                                basePlanId = offer.basePlanId
                            ) ?: return@forEach
                            val key = resolved.planKey
                            val price = offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice
                            // Prefer the base plan offer (without extra offerId) if already stored.
                            if (!offerTokenMap.containsKey(key) || offer.offerId.isNullOrBlank()) {
                                offerTokenMap[key] = offer.offerToken
                                collectedKeys.add(key)
                                if (!price.isNullOrBlank()) {
                                    collectedPrices[key] = price
                                }
                            }
                        }
                    }
                }
            }
            finishOne()
        }

        billingClient.queryProductDetailsAsync(
            QueryProductDetailsParams.newBuilder().setProductList(inAppProducts).build()
        ) { result, queryResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                synchronized(productDetailsMap) {
                    queryResult.productDetailsList.forEach { details ->
                        productDetailsMap[details.productId] = details
                        val resolved = MonetizationConfig.resolveProduct(details.productId) ?: return@forEach
                        val key = resolved.planKey
                        collectedKeys.add(key)
                        val price = details.oneTimePurchaseOfferDetails?.formattedPrice
                        if (!price.isNullOrBlank()) {
                            collectedPrices[key] = price
                        }
                    }
                }
            }
            finishOne()
        }
    }

    fun launchPurchase(activity: Activity, planKey: String) {
        if (!billingClient.isReady) {
            startConnection()
            _events.tryEmit(
                BillingEvent.Error(
                    messageRo = "Achizițiile vor fi activate după configurarea Google Play Billing.",
                    messageEn = "Purchases will be enabled once Google Play Billing is configured."
                )
            )
            return
        }

        val parsed = MonetizationConfig.parsePlanKey(planKey)
        if (parsed == null) {
            _events.tryEmit(
                BillingEvent.Error(
                    messageRo = "Plan invalid selectat.",
                    messageEn = "Invalid plan selected."
                )
            )
            return
        }
        val (tier, cycle) = parsed
        val canonicalKey = MonetizationConfig.planKey(tier, cycle)
        val productId = MonetizationConfig.productIdFor(tier, cycle)
        val details = synchronized(productDetailsMap) { productDetailsMap[productId] }

        if (details == null) {
            queryProductDetails()
            _events.tryEmit(
                BillingEvent.Error(
                    messageRo = "Achizițiile vor fi activate după configurarea Google Play Billing ($productId).",
                    messageEn = "Purchases will be enabled once Google Play Billing is configured ($productId)."
                )
            )
            return
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)

        if (details.productType == BillingClient.ProductType.SUBS) {
            val offerToken = synchronized(productDetailsMap) { offerTokenMap[canonicalKey] }
            if (offerToken.isNullOrBlank()) {
                _events.tryEmit(
                    BillingEvent.Error(
                        messageRo = "Nu există un base plan '${cycle.basePlanId}' activ pentru $productId.",
                        messageEn = "No active '${cycle.basePlanId}' base plan configured for $productId."
                    )
                )
                return
            }
            productParamsBuilder.setOfferToken(offerToken)
        }

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        _state.update { it.copy(isPurchaseInProgress = true) }
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update { it.copy(isPurchaseInProgress = false) }
            if (launchResult.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) {
                _events.tryEmit(BillingEvent.AlreadyOwned)
                queryActivePurchases(notifyRestore = false)
            } else {
                _events.tryEmit(
                    BillingEvent.Error(
                        messageRo = "Nu s-a putut deschide plata Google Play: ${launchResult.debugMessage}",
                        messageEn = "Could not launch Google Play checkout: ${launchResult.debugMessage}"
                    )
                )
            }
        }
    }

    fun restorePurchases() {
        if (!billingClient.isReady) {
            startConnection()
            _events.tryEmit(
                BillingEvent.Error(
                    messageRo = "Google Play nu este disponibil momentan. Verifică conexiunea.",
                    messageEn = "Google Play is currently unavailable. Please check your connection."
                )
            )
            return
        }
        queryActivePurchases(notifyRestore = true)
    }

    private fun queryActivePurchases(notifyRestore: Boolean) {
        if (!billingClient.isReady) return

        val remaining = AtomicInteger(2)
        val activeProductIds = mutableSetOf<String>()
        val anyOk = AtomicBoolean(false)

        fun onTypeFinished(result: BillingResult, purchases: List<Purchase>) {
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                anyOk.set(true)
                purchases.forEach { purchase ->
                    if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                        val matching = purchase.productsList
                            .map { it.productId }
                            .filter { it in MonetizationConfig.allPremiumProductIds }
                        if (matching.isNotEmpty()) {
                            synchronized(activeProductIds) { activeProductIds.addAll(matching) }
                            acknowledgeIfNeeded(purchase)
                        }
                    }
                }
            }
            if (remaining.decrementAndGet() == 0) {
                if (anyOk.get()) {
                    val resolved = synchronized(activeProductIds) {
                        EntitlementResolver.resolveBestPlan(activeProductIds)
                    }
                    _state.update {
                        it.copy(
                            activePlanId = resolved?.planKey,
                            activeTierId = resolved?.tier?.id,
                            isPremiumActive = resolved != null,
                            hasProAccess = resolved?.tier == QodexPlanTier.PRO,
                            hasVerifiedEntitlement = true
                        )
                    }
                    if (notifyRestore) {
                        _events.tryEmit(BillingEvent.RestoreCompleted(foundActive = resolved != null))
                    }
                } else if (notifyRestore) {
                    _events.tryEmit(
                        BillingEvent.Error(
                            messageRo = "Nu am putut verifica achizițiile în Google Play.",
                            messageEn = "Could not verify purchases with Google Play."
                        )
                    )
                }
            }
        }

        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
            ::onTypeFinished
        )
        billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build(),
            ::onTypeFinished
        )
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: List<Purchase>?) {
        _state.update { it.copy(isPurchaseInProgress = false) }
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) return
                var sawPending = false
                purchases.forEach { purchase ->
                    when (purchase.purchaseState) {
                        Purchase.PurchaseState.PURCHASED -> {
                            val matching = purchase.productsList
                                .map { it.productId }
                                .filter { it in MonetizationConfig.allPremiumProductIds }
                            val resolved = EntitlementResolver.resolveBestPlan(matching)
                            if (resolved != null) {
                                acknowledgeIfNeeded(purchase)
                                _state.update {
                                    it.copy(
                                        activePlanId = resolved.planKey,
                                        activeTierId = resolved.tier.id,
                                        isPremiumActive = true,
                                        hasProAccess = resolved.tier == QodexPlanTier.PRO,
                                        hasVerifiedEntitlement = true
                                    )
                                }
                                _events.tryEmit(BillingEvent.PurchaseSuccess(resolved.planKey))
                            }
                        }

                        Purchase.PurchaseState.PENDING -> sawPending = true
                        else -> Unit
                    }
                }
                if (sawPending) {
                    _events.tryEmit(BillingEvent.PurchasePending)
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _events.tryEmit(BillingEvent.PurchaseCancelled)
            }

            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                _events.tryEmit(BillingEvent.AlreadyOwned)
                queryActivePurchases(notifyRestore = false)
            }

            else -> {
                _events.tryEmit(
                    BillingEvent.Error(
                        messageRo = "Plata nu a fost finalizată: ${billingResult.debugMessage.ifBlank { "cod ${billingResult.responseCode}" }}",
                        messageEn = "Purchase failed: ${billingResult.debugMessage.ifBlank { "code ${billingResult.responseCode}" }}"
                    )
                )
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.isAcknowledged) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        billingClient.acknowledgePurchase(params) { /* Re-queried on next launch if transient */ }
    }

    fun endConnection() {
        runCatching { billingClient.endConnection() }
    }
}
