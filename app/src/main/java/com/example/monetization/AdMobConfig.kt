package com.example.monetization

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Google AdMob configuration backed by Secrets Gradle Plugin (.env / AI Studio Secrets panel).
 * Uses configured BuildConfig AdMob keys directly when valid, falling back cleanly to official
 * Google Mobile Ads Test IDs whenever any key is blank, invalid, or left at the default test ID.
 */
object AdMobConfig {
    private const val GOOGLE_TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"
    private val APP_ID_REGEX = Regex("^ca-app-pub-\\d{16}~\\d{10}$")
    private val UNIT_ID_REGEX = Regex("^ca-app-pub-\\d{16}/\\d{10}$")

    // Official Google Mobile Ads Test IDs (fallback defaults)
    private const val TEST_APP_ID = "ca-app-pub-3940256099942544~3347511713"
    private const val TEST_BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    private const val TEST_INTERSTITIAL_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    private const val TEST_REWARDED_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"

    fun isValidAppId(value: String): Boolean = APP_ID_REGEX.matches(value.trim())

    fun isValidAdUnitId(value: String): Boolean = UNIT_ID_REGEX.matches(value.trim())

    val appId: String
        get() = BuildConfig.ADMOB_APP_ID.trim().takeIf { isValidAppId(it) } ?: TEST_APP_ID

    val bannerAdUnitId: String
        get() = BuildConfig.ADMOB_BANNER_UNIT_ID.trim().takeIf { isValidAdUnitId(it) } ?: TEST_BANNER_UNIT_ID

    val interstitialAdUnitId: String
        get() = BuildConfig.ADMOB_INTERSTITIAL_UNIT_ID.trim().takeIf { isValidAdUnitId(it) } ?: TEST_INTERSTITIAL_UNIT_ID

    val rewardedAdUnitId: String
        get() = BuildConfig.ADMOB_REWARDED_UNIT_ID.trim().takeIf { isValidAdUnitId(it) } ?: TEST_REWARDED_UNIT_ID

    val hasCustomKeysConfigured: Boolean
        get() = listOf(
            appId,
            bannerAdUnitId,
            interstitialAdUnitId,
            rewardedAdUnitId
        ).any { !it.startsWith(GOOGLE_TEST_PUBLISHER_PREFIX) }

    val isTestMode: Boolean
        get() = !hasCustomKeysConfigured
}

object AdMobManager {
    private const val TAG = "KinoraAdMob"
    private const val INTERSTITIAL_COOLDOWN_MS = 3 * 60 * 1000L // Frequency limit: min 3 mins apart

    private val initialized = AtomicBoolean(false)
    private val isLoadingInterstitial = AtomicBoolean(false)
    private val isLoadingRewarded = AtomicBoolean(false)
    private val isShowingFullScreenAd = AtomicBoolean(false)

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var lastInterstitialShownAt = 0L

    fun initialize(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        try {
            if (BuildConfig.DEBUG) {
                val requestConfig = RequestConfiguration.Builder()
                    .setTestDeviceIds(listOf(AdRequest.DEVICE_ID_EMULATOR))
                    .build()
                MobileAds.setRequestConfiguration(requestConfig)
            }
            MobileAds.initialize(appContext) {
                Log.d(
                    TAG,
                    "MobileAds initialized (customKeys=${AdMobConfig.hasCustomKeysConfigured}, debug=${BuildConfig.DEBUG})"
                )
            }
            preloadInterstitial(appContext)
            preloadRewarded(appContext)
        } catch (e: Exception) {
            initialized.set(false)
            Log.w(TAG, "MobileAds initialization skipped or failed: ${e.message}")
        }
    }

    fun preloadInterstitial(context: Context) {
        if (interstitialAd != null || !isLoadingInterstitial.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        try {
            val request = AdRequest.Builder().build()
            InterstitialAd.load(
                appContext,
                AdMobConfig.interstitialAdUnitId,
                request,
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        isLoadingInterstitial.set(false)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        isLoadingInterstitial.set(false)
                        Log.d(TAG, "Interstitial not loaded: ${error.message}")
                    }
                }
            )
        } catch (e: Exception) {
            isLoadingInterstitial.set(false)
            Log.w(TAG, "Interstitial preload failed: ${e.message}")
        }
    }

    fun showInterstitialIfEligible(activity: Activity?) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) return
        if (isShowingFullScreenAd.get()) return
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAt < INTERSTITIAL_COOLDOWN_MS) return
        val appContext = activity.applicationContext
        val ad = interstitialAd ?: run {
            preloadInterstitial(appContext)
            return
        }
        if (!isShowingFullScreenAd.compareAndSet(false, true)) return
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                interstitialAd = null
                isShowingFullScreenAd.set(false)
                preloadInterstitial(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                interstitialAd = null
                isShowingFullScreenAd.set(false)
                preloadInterstitial(appContext)
            }
        }
        lastInterstitialShownAt = now
        ad.show(activity)
    }

    fun preloadRewarded(context: Context) {
        if (rewardedAd != null || !isLoadingRewarded.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        try {
            val request = AdRequest.Builder().build()
            RewardedAd.load(
                appContext,
                AdMobConfig.rewardedAdUnitId,
                request,
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        isLoadingRewarded.set(false)
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        isLoadingRewarded.set(false)
                        Log.d(TAG, "Rewarded ad not loaded: ${error.message}")
                    }
                }
            )
        } catch (e: Exception) {
            isLoadingRewarded.set(false)
            Log.w(TAG, "Rewarded preload failed: ${e.message}")
        }
    }

    fun isRewardedReady(): Boolean = rewardedAd != null

    fun showRewardedAd(
        activity: Activity?,
        onRewardEarned: () -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        if (activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnavailable("Ad display requires an active screen.")
            return
        }
        if (isShowingFullScreenAd.get()) {
            onUnavailable("Another ad is currently showing.")
            return
        }
        val appContext = activity.applicationContext
        val ad = rewardedAd
        if (ad == null) {
            preloadRewarded(appContext)
            onUnavailable("Rewarded ad is still loading or offline. Try again in a moment.")
            return
        }
        if (!isShowingFullScreenAd.compareAndSet(false, true)) {
            onUnavailable("Another ad is currently showing.")
            return
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                isShowingFullScreenAd.set(false)
                preloadRewarded(appContext)
            }

            override fun onAdFailedToShowFullScreenContent(error: AdError) {
                rewardedAd = null
                isShowingFullScreenAd.set(false)
                preloadRewarded(appContext)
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var adLoaded by remember { mutableStateOf(false) }
    var adFailed by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("admob_banner_container")
    ) {
        val adWidthDp = maxWidth.value.toInt().coerceAtLeast(320)
        val bannerUnitId = AdMobConfig.bannerAdUnitId
        val adView = remember(bannerUnitId, adWidthDp) {
            AdView(context).apply {
                val adaptiveSize = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, adWidthDp)
                setAdSize(adaptiveSize)
                adUnitId = bannerUnitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        adLoaded = true
                        adFailed = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        adLoaded = false
                        adFailed = true
                        Log.d("KinoraAdMob", "Banner failed to load: ${error.message}")
                    }
                }
                try {
                    loadAd(AdRequest.Builder().build())
                } catch (e: Exception) {
                    adFailed = true
                    Log.w("KinoraAdMob", "Banner load failed: ${e.message}")
                }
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

        AnimatedVisibility(visible = !adFailed || adLoaded) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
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
    }
}
