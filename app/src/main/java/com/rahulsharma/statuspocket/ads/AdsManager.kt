package com.rahulsharma.statuspocket.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.edit
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import com.rahulsharma.statuspocket.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Consent (UMP), SDK start-up and the interstitial shown after saves.
 *
 * Rules (Balanced plan):
 * - No ad request before the consent flow says ads may be requested.
 * - Interstitial after every 3rd save from the grid, at most once every 2 minutes,
 *   never during the very first app launch, never in the full-screen viewer.
 */
object AdsManager {
    private const val TAG = "AdsManager"
    private const val PREFS = "ads"
    private const val KEY_LAUNCHES = "launch_count"
    private const val SAVES_PER_INTERSTITIAL = 3
    private const val MIN_INTERSTITIAL_GAP_MS = 2 * 60 * 1000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val initStarted = AtomicBoolean(false)

    private val _canRequestAds = MutableStateFlow(false)
    /** True once consent allows ads and the SDK has started. Ad composables wait for this. */
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    /** True when the user must be able to change consent (EEA, UK, ...). Shown in Settings. */
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    private var launchCount = 0
    private var savesSinceAd = 0
    private var lastInterstitialAt = 0L
    private var interstitial: InterstitialAd? = null
    private var interstitialLoading = false

    /** Call from MainActivity.onCreate. Shows the consent form if needed, then starts the SDK. */
    fun start(activity: Activity, isNewLaunch: Boolean) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (isNewLaunch) prefs.edit { putInt(KEY_LAUNCHES, prefs.getInt(KEY_LAUNCHES, 0) + 1) }
        launchCount = prefs.getInt(KEY_LAUNCHES, 1)

        val consent = UserMessagingPlatform.getConsentInformation(activity)
        val params = ConsentRequestParameters.Builder().build()
        consent.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                    if (error != null) Log.w(TAG, "Consent form: ${error.message}")
                    onConsentKnown(activity, consent)
                }
            },
            { error ->
                Log.w(TAG, "Consent info update failed: ${error.message}")
                onConsentKnown(activity, consent)
            }
        )
        // Consent from an earlier session lets ads start without waiting for the update.
        if (consent.canRequestAds()) initializeSdk(activity.applicationContext)
    }

    private fun onConsentKnown(activity: Activity, consent: ConsentInformation) {
        _privacyOptionsRequired.value = consent.privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
        if (consent.canRequestAds()) initializeSdk(activity.applicationContext)
    }

    private fun initializeSdk(context: Context) {
        if (!initStarted.compareAndSet(false, true)) return
        scope.launch {
            // Google recommends starting the SDK off the main thread.
            withContext(Dispatchers.IO) { MobileAds.initialize(context) {} }
            _canRequestAds.value = true
            preloadInterstitial(context)
        }
    }

    /** "Privacy choices" in Settings: lets the user change their consent. */
    fun showPrivacyOptions(activity: Activity, onDone: () -> Unit = {}) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w(TAG, "Privacy options: ${error.message}")
            onDone()
        }
    }

    private fun preloadInterstitial(context: Context) {
        if (!_canRequestAds.value || launchCount <= 1) return
        if (interstitial != null || interstitialLoading) return
        interstitialLoading = true
        InterstitialAd.load(
            context.applicationContext,
            BuildConfig.AD_UNIT_INTERSTITIAL,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitial = ad
                    interstitialLoading = false
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialLoading = false
                    Log.d(TAG, "Interstitial failed to load: ${error.message}")
                }
            }
        )
    }

    /** Call after a status is saved from the grid. Sometimes shows an interstitial. */
    fun onStatusSaved(activity: Activity) {
        if (!_canRequestAds.value || launchCount <= 1) return
        savesSinceAd++
        if (savesSinceAd < SAVES_PER_INTERSTITIAL) return
        val now = SystemClock.elapsedRealtime()
        if (lastInterstitialAt != 0L && now - lastInterstitialAt < MIN_INTERSTITIAL_GAP_MS) return
        if (activity.isFinishing || activity.isDestroyed) return
        val ad = interstitial
        if (ad == null) {
            preloadInterstitial(activity)
            return
        }
        interstitial = null
        savesSinceAd = 0
        lastInterstitialAt = now
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = preloadInterstitial(activity.applicationContext)
            override fun onAdFailedToShowFullScreenContent(error: AdError) =
                preloadInterstitial(activity.applicationContext)
        }
        ad.show(activity)
    }
}

/** The Activity behind a Compose LocalContext, if any. */
fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}
