package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

/**
 * Clean separation of Google AdMob Development (Google Test IDs) vs Production placeholders.
 * Never claims production monetisation is live until production IDs are supplied.
 */
object AdMobConfig {
    val isTestMode: Boolean = BuildConfig.DEBUG

    // Official Google Mobile Ads Test Ad Unit IDs
    private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    // Replace with live production AdMob Unit IDs before Google Play release
    private const val PROD_BANNER_UNIT_ID = TEST_BANNER_UNIT_ID
    private const val PROD_INTERSTITIAL_UNIT_ID = TEST_INTERSTITIAL_UNIT_ID
    private const val PROD_REWARDED_UNIT_ID = TEST_REWARDED_UNIT_ID

    val bannerAdUnitId: String
        get() = if (isTestMode) TEST_BANNER_UNIT_ID else PROD_BANNER_UNIT_ID

    val interstitialAdUnitId: String
        get() = if (isTestMode) TEST_INTERSTITIAL_UNIT_ID else PROD_INTERSTITIAL_UNIT_ID

    val rewardedAdUnitId: String
        get() = if (isTestMode) TEST_REWARDED_UNIT_ID else PROD_REWARDED_UNIT_ID
}

object AdMobManager {
    private const val TAG = "KinoraAdMob"
    private const val INTERSTITIAL_COOLDOWN_MS = 3 * 60 * 1000L // Frequency limit: min 3 mins apart

    private var initialized = false
    private var interstitialAd: InterstitialAd? = null
    private var rewardedAd: RewardedAd? = null
    private var lastInterstitialShownAt = 0L

    fun initialize(context: Context) {
        if (initialized) return
        initialized = true
        try {
            MobileAds.initialize(context.applicationContext) {
                Log.d(TAG, "MobileAds initialized (testMode=${AdMobConfig.isTestMode})")
            }
            preloadInterstitial(context.applicationContext)
            preloadRewarded(context.applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "MobileAds initialization skipped or failed: ${e.message}")
        }
    }

    fun preloadInterstitial(context: Context) {
        val request = AdRequest.Builder().build()
        InterstitialAd.load(
            context.applicationContext,
            AdMobConfig.interstitialAdUnitId,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    Log.d(TAG, "Interstitial not loaded: ${error.message}")
                }
            }
        )
    }

    fun showInterstitialIfEligible(activity: Activity?) {
        if (activity == null) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAt < INTERSTITIAL_COOLDOWN_MS) return
        val ad = interstitialAd ?: run {
            preloadInterstitial(activity)
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                preloadInterstitial(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
            }
        }
        lastInterstitialShownAt = now
        ad.show(activity)
    }

    fun preloadRewarded(context: Context) {
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            context.applicationContext,
            AdMobConfig.rewardedAdUnitId,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    rewardedAd = null
                    Log.d(TAG, "Rewarded ad not loaded: ${error.message}")
                }
            }
        )
    }

    fun isRewardedReady(): Boolean = rewardedAd != null

    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (activity == null) {
            onUnavailable("Ad display requires an active screen.")
            return
        }
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded(activity)
            onUnavailable("Rewarded ad is still loading or offline. Try again in a moment.")
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                preloadRewarded(activity)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                onUnavailable("Unable to display rewarded ad right now.")
            }
        }
        ad.show(activity) {
            onRewardEarned()
        }
    }
}

@Composable
fun AdMobBannerCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val adView = remember {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = AdMobConfig.bannerAdUnitId
            adListener = object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d("KinoraAdMob", "Banner failed to load: ${error.message}")
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (AdMobConfig.isTestMode) "Sponsored (AdMob Test Mode)" else "Sponsored",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            AndroidView(
                factory = { adView },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
