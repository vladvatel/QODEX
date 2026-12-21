package com.example.qodex.monetization

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/**
 * Slim anchored adaptive AdMob banner placed cleanly below the IDE status bar.
 * Collapses to zero height for Premium users, when consent isn't granted, while the
 * software keyboard is open, or whenever the ad fails to load (no empty boxes).
 */
@Composable
fun AdaptiveBannerAdSlot(
    isPremium: Boolean,
    canRequestAds: Boolean,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val isKeyboardOpen = WindowInsets.ime.getBottom(density) > 0
    if (isPremium || !canRequestAds || isKeyboardOpen) {
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLoaded by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .testTag("admob_banner_slot")
    ) {
        val widthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val adView = remember(context, widthDp) {
            AdView(context).apply {
                adUnitId = MonetizationConfig.bannerAdUnitId
                setAdSize(AdSize.getInlineAdaptiveBannerAdSize(widthDp, 60))
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        isLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoaded = false
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }

        DisposableEffect(lifecycleOwner, adView) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_RESUME -> adView.resume()
                    Lifecycle.Event.ON_PAUSE -> adView.pause()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                adView.destroy()
            }
        }

        AndroidView(
            factory = { adView },
            update = { view ->
                view.visibility = if (isLoaded) android.view.View.VISIBLE else android.view.View.GONE
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
