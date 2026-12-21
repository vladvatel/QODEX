package com.example.qodex.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
    isPurchaseInProgress: Boolean = false,
    onSelectPlan: (String) -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    onManageSubscriptions: () -> Unit = {},
    onBack: () -> Unit
) {
    val palette = LocalEditorPalette.current
    val strings = LocalQodexStrings.current

    val benefits = if (appLanguage == AppLanguage.RO) {
        listOf(
            "Toate temele Premium: Blue, Red, Yellow și Neon",
            "Teme personalizate salvate",
            "Eliminarea reclamelor",
            "Debugger avansat, acolo unde runtime-ul permite",
            "Analiză avansată a codului",
            "Management avansat al proiectelor",
            "Personalizare avansată a terminalului și editorului",
            "Instrumente suplimentare pentru dezvoltare"
        )
    } else {
        listOf(
            "All Premium themes: Blue, Red, Yellow, and Neon",
            "Saved custom themes",
            "Ad-free experience",
            "Advanced debugger where runtime supports it",
            "Advanced code analysis",
            "Advanced project management",
            "Advanced terminal and editor customization",
            "Additional developer tools"
        )
    }

    Scaffold(
        containerColor = palette.editorBackground,
        topBar = {
            TopAppBar(
                title = { Text(strings.premiumTitle, color = palette.editorText) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("premium_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = palette.editorText)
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Visual Hero Banner
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.dp, PremiumGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_premium_banner_1797450219739),
                            contentDescription = "QODEX Premium banner",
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
                                .padding(18.dp),
                            contentAlignment = Alignment.BottomStart
                        ) {
                            Column {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = PremiumGold)
                                    Text(
                                        text = strings.premiumTitle,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = strings.premiumSubtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFFCBD5E1)
                                )
                            }
                        }
                    }
                }

                if (isPremium) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PremiumGoldSurface.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .border(1.5.dp, PremiumGold, RoundedCornerShape(16.dp))
                                .padding(16.dp)
                                .testTag("premium_active_card"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = PremiumGold)
                                Text(
                                    text = strings.premiumActiveBadge,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = PremiumGold
                                )
                            }
                            Text(
                                text = strings.premiumActiveDescription,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.editorText
                            )
                            if (activePlanId != "lifetime") {
                                OutlinedButton(
                                    onClick = onManageSubscriptions,
                                    modifier = Modifier.testTag("manage_subscription_button")
                                ) {
                                    Text(strings.premiumManageSubscription)
                                }
                            }
                        }
                    }
                }

                // 3 Plans: Monthly (highlighted), Annual (Economisești ~35% badge), Lifetime
                item {
                    val isCurrent = activePlanId == "monthly"
                    PremiumPlanCard(
                        title = strings.planMonthlyTitle,
                        price = planPrices["monthly"] ?: PremiumPricingCatalog.MONTHLY_PRICE,
                        cycle = if (appLanguage == AppLanguage.RO) "/ lună" else "/ month",
                        description = if (appLanguage == AppLanguage.RO)
                            "Acces complet la funcțiile Premium pe durata abonamentului lunar."
                        else
                            "Access to Premium features during your monthly subscription.",
                        badgeText = if (isCurrent) strings.premiumActiveBadge else null,
                        buttonText = strings.chooseMonthly,
                        isHighlighted = true,
                        buttonEnabled = !isPurchaseInProgress && !isCurrent && activePlanId != "lifetime",
                        onClick = { onSelectPlan("monthly") },
                        buttonTestTag = "plan_monthly_button"
                    )
                }

                item {
                    val isCurrent = activePlanId == "annual"
                    PremiumPlanCard(
                        title = strings.planAnnualTitle,
                        price = planPrices["annual"] ?: PremiumPricingCatalog.ANNUAL_PRICE,
                        cycle = if (appLanguage == AppLanguage.RO) "/ an" else "/ year",
                        description = if (appLanguage == AppLanguage.RO)
                            "Acces la funcțiile Premium pe durata abonamentului anual, cu economie față de plata lunară."
                        else
                            "Full Premium access for one year with savings compared to monthly billing.",
                        badgeText = if (isCurrent) strings.premiumActiveBadge else strings.annualSavingsBadge,
                        buttonText = strings.chooseAnnual,
                        isHighlighted = false,
                        buttonEnabled = !isPurchaseInProgress && !isCurrent && activePlanId != "lifetime",
                        onClick = { onSelectPlan("annual") },
                        buttonTestTag = "plan_annual_button"
                    )
                }

                item {
                    val isCurrent = activePlanId == "lifetime"
                    PremiumPlanCard(
                        title = strings.planLifetimeTitle,
                        price = planPrices["lifetime"] ?: PremiumPricingCatalog.LIFETIME_PRICE,
                        cycle = "",
                        description = if (appLanguage == AppLanguage.RO)
                            "Acces permanent la beneficiile Premium ale versiunii QODEX cumpărate și la actualizările aferente produsului, conform condițiilor de utilizare."
                        else
                            "Permanent access to Premium benefits of the purchased QODEX version and applicable updates per terms.",
                        badgeText = if (isCurrent) strings.premiumActiveBadge else null,
                        buttonText = strings.buyLifetime,
                        isHighlighted = false,
                        buttonEnabled = !isPurchaseInProgress && !isCurrent,
                        onClick = { onSelectPlan("lifetime") },
                        buttonTestTag = "plan_lifetime_button"
                    )
                }

                item {
                    OutlinedButton(
                        onClick = onRestorePurchases,
                        enabled = !isPurchaseInProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_purchases_button")
                    ) {
                        Text(strings.premiumRestorePurchases)
                    }
                }

                // Benefits comparison card
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.panelBackground, RoundedCornerShape(16.dp))
                            .border(1.dp, palette.panelBorder, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.premiumBenefitsTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.editorText
                        )
                        HorizontalDivider(color = palette.panelBorder)
                        benefits.forEach { benefit ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, tint = PremiumGold, modifier = Modifier.size(18.dp))
                                Text(benefit, style = MaterialTheme.typography.bodyMedium, color = palette.editorText)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumPlanCard(
    title: String,
    price: String,
    cycle: String,
    description: String,
    badgeText: String?,
    buttonText: String,
    isHighlighted: Boolean,
    buttonEnabled: Boolean,
    onClick: () -> Unit,
    buttonTestTag: String
) {
    val palette = LocalEditorPalette.current
    val borderColor = if (isHighlighted) PremiumGold else palette.panelBorder
    val containerColor = if (isHighlighted) PremiumGoldSurface.copy(alpha = 0.35f) else palette.panelBackground

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor, RoundedCornerShape(16.dp))
            .border(if (isHighlighted) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (badgeText != null) {
            Surface(
                color = PremiumGold,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.border(1.dp, Color(0xFFEAB308), RoundedCornerShape(999.dp))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.editorText
            )
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = price,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (isHighlighted) PremiumGold else palette.accent
                )
                if (cycle.isNotEmpty()) {
                    Text(
                        text = cycle,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.lineNumberText
                    )
                }
            }
        }

        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.lineNumberText
        )

        Button(
            onClick = onClick,
            enabled = buttonEnabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = PremiumGold,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, Color(0xFFEAB308), RoundedCornerShape(12.dp))
                .testTag(buttonTestTag)
        ) {
            Text(
                text = buttonText,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
        }
    }
}
