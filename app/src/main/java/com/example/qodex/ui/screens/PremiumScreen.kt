package com.example.qodex.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.qodex.model.AppLanguage
import com.example.qodex.model.LocalQodexStrings
import com.example.qodex.model.PremiumPricingCatalog
import com.example.qodex.model.QodexTierCatalogSpec
import com.example.qodex.monetization.EntitlementResolver
import com.example.ui.theme.LocalEditorPalette
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PremiumGoldSurface

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PremiumScreen(
    appLanguage: AppLanguage,
    isPremium: Boolean = false,
    activePlanId: String? = null,
    planPrices: Map<String, String> = emptyMap(),
    availablePlanKeys: Set<String> = emptySet(),
    isBillingConfigured: Boolean = false,
    isPurchaseInProgress: Boolean = false,
    requiredPlanId: String? = null,
    onSelectPlan: (String) -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    onManageSubscriptions: () -> Unit = {},
    onBack: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current
    val isRo = appLanguage == AppLanguage.RO

    val normalizedRequired = requiredPlanId?.lowercase()?.takeIf { PremiumPricingCatalog.tierById(it) != null }
    val defaultHeroTier = PremiumPricingCatalog.tierById(normalizedRequired) ?: PremiumPricingCatalog.defaultTier()
    val activeTierId = EntitlementResolver.resolveActiveTier(activePlanId)?.id

    var showAllPlansComparator by remember(normalizedRequired) { mutableStateOf(false) }
    var expandedTierId by remember(normalizedRequired) { mutableStateOf(defaultHeroTier.tierId) }
    var selectedTierId by remember(normalizedRequired) { mutableStateOf(defaultHeroTier.tierId) }
    var selectedCycle by remember { mutableStateOf("monthly") }

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.premiumTitle, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("premium_back_button")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = palette.editorText
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.panelBackground)
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, PremiumGold.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_premium_banner_1797450219739),
                            contentDescription = strings.premiumTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x66070B14), Color(0xE6070B14))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = PremiumGold,
                                    modifier = Modifier.size(26.dp)
                                )
                                Text(
                                    text = if (normalizedRequired != null) {
                                        "QODEX ${defaultHeroTier.name}"
                                    } else {
                                        "QODEX ${PremiumPricingCatalog.defaultTier().name}"
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (isRo) defaultHeroTier.taglineRo else defaultHeroTier.taglineEn,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                }

                // Contextual gating reason banner when opened from a gated feature (e.g. QODEX Intelligence Pro)
                if (normalizedRequired != null) {
                    item {
                        Surface(
                            color = PremiumGoldSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, PremiumGold, RoundedCornerShape(12.dp))
                                .testTag("premium_required_reason_banner")
                        ) {
                            Text(
                                text = if (normalizedRequired == "pro") {
                                    if (isRo)
                                        "Ecranul conversațional QODEX Intelligence necesită planul QODEX Pro confirmat prin Google Play Billing."
                                    else
                                        "The QODEX Intelligence conversational screen requires QODEX Pro confirmed via Google Play Billing."
                                } else {
                                    if (isRo)
                                        "Această funcție necesită planul QODEX ${defaultHeroTier.name}."
                                    else
                                        "This feature requires the QODEX ${defaultHeroTier.name} plan."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.editorText,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Billing availability notice
                if (!isBillingConfigured) {
                    item {
                        Surface(
                            color = palette.panelSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, palette.warningColor, RoundedCornerShape(12.dp))
                                .testTag("billing_unconfigured_notice")
                        ) {
                            Text(
                                text = if (isRo)
                                    "Achizițiile vor fi activate după configurarea Google Play Billing."
                                else
                                    "Purchases will be enabled once Google Play Billing is configured.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.warningColor,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                // Active plan badge
                if (isPremium && activeTierId != null) {
                    item {
                        val activeTier = PremiumPricingCatalog.tierById(activeTierId)
                        Surface(
                            color = PremiumGoldSurface,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, PremiumGold, RoundedCornerShape(12.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = PremiumGold)
                                Text(
                                    text = if (isRo)
                                        "Plan curent activ: QODEX ${activeTier?.name ?: activeTierId} ($activePlanId)"
                                    else
                                        "Active plan: QODEX ${activeTier?.name ?: activeTierId} ($activePlanId)",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.editorText
                                )
                            }
                        }
                    }
                }

                if (!showAllPlansComparator) {
                    // Default Hero Card (Plus on general entry, or requiredPlanId on contextual entry)
                    item {
                        val tier = defaultHeroTier
                        HeroTierCard(
                            tier = tier,
                            appLanguage = appLanguage,
                            selectedCycle = selectedCycle,
                            onSelectCycle = { selectedCycle = it },
                            planPrices = planPrices,
                            availablePlanKeys = availablePlanKeys,
                            isCurrentTier = activeTierId == tier.tierId,
                            isBillingConfigured = isBillingConfigured,
                            isPurchaseInProgress = isPurchaseInProgress,
                            onPurchase = { planKey -> onSelectPlan(planKey) }
                        )
                    }

                    // Subtle secondary button to expand comparator
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            TextButton(
                                onClick = {
                                    showAllPlansComparator = true
                                    expandedTierId = defaultHeroTier.tierId
                                    selectedTierId = defaultHeroTier.tierId
                                },
                                modifier = Modifier.testTag("view_all_plans_button")
                            ) {
                                Text(
                                    text = if (isRo) "Vezi toate planurile" else "View all plans",
                                    color = palette.accent
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Vertical expandable accordion comparator: Start -> Go -> Plus (RECOMANDAT) -> Pro
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isRo) "Compară planurile" else "Compare plans",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.editorText
                            )
                            TextButton(
                                onClick = { showAllPlansComparator = false },
                                modifier = Modifier.testTag("collapse_all_plans_button")
                            ) {
                                Text(if (isRo) "Restrânge" else "Collapse", color = palette.accent)
                                Icon(Icons.Default.ExpandLess, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    items(PremiumPricingCatalog.tiers, key = { it.tierId }) { tier ->
                        val isExpanded = expandedTierId == tier.tierId
                        val isCurrent = activeTierId == tier.tierId
                        val isSelected = selectedTierId == tier.tierId
                        val tierCycleKey = "${tier.tierId}_$selectedCycle"
                        val isAvailable = isBillingConfigured && tierCycleKey in availablePlanKeys

                        AccordionTierCard(
                            tier = tier,
                            appLanguage = appLanguage,
                            isExpanded = isExpanded,
                            isCurrent = isCurrent,
                            isSelected = isSelected,
                            isAvailable = isAvailable,
                            selectedCycle = selectedCycle,
                            onSelectCycle = { selectedCycle = it },
                            planPrices = planPrices,
                            isBillingConfigured = isBillingConfigured,
                            isPurchaseInProgress = isPurchaseInProgress,
                            onToggleExpand = {
                                selectedTierId = tier.tierId
                                expandedTierId = if (isExpanded) "" else tier.tierId
                            },
                            onPurchase = { planKey -> onSelectPlan(planKey) }
                        )
                    }
                }

                // Restore & Manage Subscriptions
                item {
                    HorizontalDivider(color = palette.panelBorder)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRestorePurchases,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("premium_restore_button")
                        ) {
                            Text(if (isRo) "Restaurează achizițiile" else "Restore purchases", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onManageSubscriptions,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("premium_manage_subs_button")
                        ) {
                            Text(if (isRo) "Abonamente Play" else "Play subscriptions", maxLines = 1)
                        }
                    }
                }

                item {
                    Text(
                        text = if (isRo)
                            "Abonamentele se reînnoiesc automat prin Google Play și pot fi anulate oricând din secțiunea Abonamente. Niciun beneficiu fictiv sau cotă AI inventată nu este inclusă în această ofertă."
                        else
                            "Subscriptions renew automatically via Google Play and can be cancelled anytime in Play Subscriptions. No fictional features or invented AI quotas are claimed.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.lineNumberText
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroTierCard(
    tier: QodexTierCatalogSpec,
    appLanguage: AppLanguage,
    selectedCycle: String,
    onSelectCycle: (String) -> Unit,
    planPrices: Map<String, String>,
    availablePlanKeys: Set<String>,
    isCurrentTier: Boolean,
    isBillingConfigured: Boolean,
    isPurchaseInProgress: Boolean,
    onPurchase: (String) -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val planKey = "${tier.tierId}_$selectedCycle"
    val isAvailable = isBillingConfigured && planKey in availablePlanKeys
    val displayPrice = when (selectedCycle) {
        "annual" -> "${planPrices[planKey] ?: tier.annualPrice}${if (isRo) "/an" else "/year"} (${tier.annualDiscountLabel})"
        "lifetime" -> planPrices[planKey] ?: tier.lifetimePrice
        else -> "${planPrices[planKey] ?: tier.monthlyPrice}${if (isRo) "/lună" else "/month"}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.panelBackground, RoundedCornerShape(16.dp))
            .border(1.5.dp, if (tier.isRecommended) PremiumGold else palette.accent, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("hero_tier_card_${tier.tierId}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "QODEX ${tier.name}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.editorText
            )
            if (isCurrentTier) {
                BadgeChip(text = if (isRo) "CURENT" else "CURRENT", bg = palette.accent, fg = Color.White)
            } else if (tier.isRecommended) {
                BadgeChip(text = if (isRo) "RECOMANDAT" else "RECOMMENDED", bg = PremiumGold, fg = Color.Black)
            }
        }

        // Cycle chips showing all 3 exact prices
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            CycleOptionRow(
                label = if (isRo) "Lunar" else "Monthly",
                price = planPrices["${tier.tierId}_monthly"] ?: tier.monthlyPrice,
                suffix = if (isRo) "/lună" else "/month",
                badge = null,
                selected = selectedCycle == "monthly",
                onClick = { onSelectCycle("monthly") },
                testTag = "hero_cycle_monthly"
            )
            CycleOptionRow(
                label = if (isRo) "Anual" else "Annual",
                price = planPrices["${tier.tierId}_annual"] ?: tier.annualPrice,
                suffix = if (isRo) "/an" else "/year",
                badge = tier.annualDiscountLabel,
                selected = selectedCycle == "annual",
                onClick = { onSelectCycle("annual") },
                testTag = "hero_cycle_annual"
            )
            CycleOptionRow(
                label = "Lifetime",
                price = planPrices["${tier.tierId}_lifetime"] ?: tier.lifetimePrice,
                suffix = "",
                badge = if (isRo) "Plată unică" else "One-time",
                selected = selectedCycle == "lifetime",
                onClick = { onSelectCycle("lifetime") },
                testTag = "hero_cycle_lifetime"
            )
        }

        HorizontalDivider(color = palette.panelBorder)

        val benefits = if (isRo) tier.benefitsRo else tier.benefitsEn
        benefits.forEach { benefit ->
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                Text(benefit, style = MaterialTheme.typography.bodySmall, color = palette.editorText)
            }
        }

        Button(
            onClick = { onPurchase(planKey) },
            enabled = isAvailable && !isPurchaseInProgress && !isCurrentTier,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (tier.isRecommended) PremiumGold else palette.accent,
                contentColor = if (tier.isRecommended) Color.Black else Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("hero_purchase_button")
        ) {
            Text(
                when {
                    isCurrentTier -> if (isRo) "Plan curent activ" else "Active plan"
                    !isAvailable -> if (isRo) "Indisponibil (Billing neconfigurat)" else "Unavailable (Billing unconfigured)"
                    else -> if (isRo) "Continuă • $displayPrice" else "Continue • $displayPrice"
                }
            )
        }
    }
}

@Composable
private fun AccordionTierCard(
    tier: QodexTierCatalogSpec,
    appLanguage: AppLanguage,
    isExpanded: Boolean,
    isCurrent: Boolean,
    isSelected: Boolean,
    isAvailable: Boolean,
    selectedCycle: String,
    onSelectCycle: (String) -> Unit,
    planPrices: Map<String, String>,
    isBillingConfigured: Boolean,
    isPurchaseInProgress: Boolean,
    onToggleExpand: () -> Unit,
    onPurchase: (String) -> Unit
) {
    val palette = LocalEditorPalette.current
    val isRo = appLanguage == AppLanguage.RO
    val borderColor = when {
        isCurrent -> palette.accent
        tier.isRecommended -> PremiumGold
        isSelected -> palette.accent.copy(alpha = 0.7f)
        else -> palette.panelBorder
    }
    val planKey = "${tier.tierId}_$selectedCycle"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (tier.isRecommended) PremiumGoldSurface.copy(alpha = 0.4f) else palette.panelBackground,
                RoundedCornerShape(14.dp)
            )
            .border(if (isSelected || tier.isRecommended) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .testTag("comparator_tier_${tier.tierId}")
    ) {
        // Collapsed / Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "QODEX ${tier.name}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.editorText
                    )
                    if (tier.isRecommended) {
                        BadgeChip(text = if (isRo) "RECOMANDAT" else "RECOMMENDED", bg = PremiumGold, fg = Color.Black)
                    }
                    if (isCurrent) {
                        BadgeChip(text = if (isRo) "CURENT" else "CURRENT", bg = palette.accent, fg = Color.White)
                    }
                    if (!isBillingConfigured && !isCurrent) {
                        BadgeChip(text = if (isRo) "INDISPONIBIL" else "UNAVAILABLE", bg = palette.panelSurface, fg = palette.lineNumberText)
                    }
                }
                Text(
                    text = "${tier.monthlyPrice}${if (isRo) "/lună" else "/month"} • ${tier.annualPrice}${if (isRo) "/an" else "/year"} (${tier.annualDiscountLabel}) • ${tier.lifetimePrice}",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.lineNumberText
                )
            }
            Icon(
                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                tint = palette.accent
            )
        }

        AnimatedVisibility(
            visible = isExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = palette.panelBorder)
                Text(
                    text = if (isRo) tier.taglineRo else tier.taglineEn,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.lineNumberText
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "monthly" to (if (isRo) "Lunar" else "Monthly"),
                        "annual" to (if (isRo) "Anual ${tier.annualDiscountLabel}" else "Annual ${tier.annualDiscountLabel}"),
                        "lifetime" to "Lifetime"
                    ).forEach { (cycleId, label) ->
                        FilterChip(
                            selected = selectedCycle == cycleId,
                            onClick = { onSelectCycle(cycleId) },
                            label = { Text(label, maxLines = 1) }
                        )
                    }
                }
                val benefits = if (isRo) tier.benefitsRo else tier.benefitsEn
                benefits.forEach { benefit ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                        Text(benefit, style = MaterialTheme.typography.bodySmall, color = palette.editorText)
                    }
                }
                Button(
                    onClick = { onPurchase(planKey) },
                    enabled = isAvailable && !isPurchaseInProgress && !isCurrent,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (tier.isRecommended) PremiumGold else palette.accent,
                        contentColor = if (tier.isRecommended) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("comparator_purchase_${tier.tierId}")
                ) {
                    val priceText = planPrices[planKey] ?: when (selectedCycle) {
                        "annual" -> tier.annualPrice
                        "lifetime" -> tier.lifetimePrice
                        else -> tier.monthlyPrice
                    }
                    Text(
                        when {
                            isCurrent -> if (isRo) "Plan curent" else "Current plan"
                            !isAvailable -> if (isRo) "Achiziție indisponibilă (Play neconfigurat)" else "Unavailable (Play not configured)"
                            else -> if (isRo) "Alege ${tier.name} • $priceText" else "Choose ${tier.name} • $priceText"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CycleOptionRow(
    label: String,
    price: String,
    suffix: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val palette = LocalEditorPalette.current
    Surface(
        onClick = onClick,
        color = if (selected) palette.accent.copy(alpha = 0.14f) else palette.panelSurface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (selected) palette.accent else palette.panelBorder, RoundedCornerShape(10.dp))
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = palette.editorText)
                if (!badge.isNullOrBlank()) {
                    BadgeChip(text = badge, bg = PremiumGold.copy(alpha = 0.22f), fg = PremiumGold)
                }
            }
            Text(
                text = "$price$suffix",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.editorText
            )
        }
    }
}

@Composable
private fun BadgeChip(text: String, bg: Color, fg: Color) {
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
