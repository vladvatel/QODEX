package com.example.qodex.monetization

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.LocalEditorPalette
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/**
 * Policy-compliant Native Advanced AdMob card rendered inside a real NativeAdView.
 * Styled to match the active QODEX theme palette and collapses completely when the
 * user is Premium, lacks consent, or the ad fails to load.
 */
@Composable
fun NativeAdvancedAdCard(
    isPremium: Boolean,
    canRequestAds: Boolean,
    modifier: Modifier = Modifier
) {
    if (isPremium || !canRequestAds || MonetizationConfig.nativeAdUnitId.isBlank()) {
        return
    }

    val context = LocalContext.current
    val palette = LocalEditorPalette.current
    var loadedAd by remember { mutableStateOf<NativeAd?>(null) }

    DisposableEffect(context, canRequestAds, isPremium) {
        var disposed = false
        var activeAd: NativeAd? = null

        runCatching {
            val loader = AdLoader.Builder(context, MonetizationConfig.nativeAdUnitId)
                .forNativeAd { ad ->
                    if (disposed) {
                        ad.destroy()
                    } else {
                        activeAd?.destroy()
                        activeAd = ad
                        loadedAd = ad
                    }
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        if (!disposed) {
                            loadedAd = null
                        }
                    }
                })
                .build()
            loader.loadAd(AdRequest.Builder().build())
        }

        onDispose {
            disposed = true
            activeAd?.destroy()
            loadedAd = null
        }
    }

    val nativeAd = loadedAd ?: return
    val density = context.resources.displayMetrics.density

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_advanced_ad_card"),
        factory = { ctx ->
            LayoutInflater.from(ctx).inflate(R.layout.ad_native_card, null, false) as NativeAdView
        },
        update = { adView ->
            val container = adView.findViewById<LinearLayout>(R.id.native_ad_container)
            val iconView = adView.findViewById<ImageView>(R.id.native_ad_icon)
            val badgeView = adView.findViewById<TextView>(R.id.native_ad_badge)
            val advertiserView = adView.findViewById<TextView>(R.id.native_ad_advertiser)
            val headlineView = adView.findViewById<TextView>(R.id.native_ad_headline)
            val bodyView = adView.findViewById<TextView>(R.id.native_ad_body)
            val ctaView = adView.findViewById<Button>(R.id.native_ad_cta)

            container.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 16f * density
                setColor(palette.panelBackground.toArgb())
                setStroke((1f * density).toInt().coerceAtLeast(1), palette.panelBorder.toArgb())
            }

            badgeView.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = 4f * density
                setColor(palette.accent.copy(alpha = 0.2f).toArgb())
                setStroke((0.8f * density).toInt().coerceAtLeast(1), palette.accent.toArgb())
            }
            badgeView.setTextColor(palette.accent.toArgb())

            headlineView.text = nativeAd.headline
            headlineView.setTextColor(palette.editorText.toArgb())
            adView.headlineView = headlineView

            if (nativeAd.body.isNullOrBlank()) {
                bodyView.visibility = View.GONE
            } else {
                bodyView.visibility = View.VISIBLE
                bodyView.text = nativeAd.body
                bodyView.setTextColor(palette.lineNumberText.toArgb())
            }
            adView.bodyView = bodyView

            if (nativeAd.advertiser.isNullOrBlank()) {
                advertiserView.visibility = View.GONE
            } else {
                advertiserView.visibility = View.VISIBLE
                advertiserView.text = nativeAd.advertiser
                advertiserView.setTextColor(palette.lineNumberText.toArgb())
            }
            adView.advertiserView = advertiserView

            if (nativeAd.icon?.drawable == null) {
                iconView.visibility = View.GONE
            } else {
                iconView.visibility = View.VISIBLE
                iconView.setImageDrawable(nativeAd.icon?.drawable)
            }
            adView.iconView = iconView

            if (nativeAd.callToAction.isNullOrBlank()) {
                ctaView.visibility = View.GONE
            } else {
                ctaView.visibility = View.VISIBLE
                ctaView.text = nativeAd.callToAction
                ctaView.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 10f * density
                    setColor(palette.accent.toArgb())
                }
                ctaView.setTextColor(Color.White.toArgb())
            }
            adView.callToActionView = ctaView

            adView.setNativeAd(nativeAd)
        }
    )
}
