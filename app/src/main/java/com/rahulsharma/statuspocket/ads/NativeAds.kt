package com.rahulsharma.statuspocket.ads

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import com.rahulsharma.statuspocket.BuildConfig
import com.rahulsharma.statuspocket.R

/**
 * Keeps one native ad per grid slot so scrolling back up doesn't request a new ad each time.
 * Call [clear] when the activity finishes.
 */
object NativeAdPool {
    /** Grid slots that can hold an ad (one slot every 12 statuses). */
    const val MAX_SLOTS = 6

    private val ads = mutableMapOf<Int, NativeAd>()
    private val loading = mutableSetOf<Int>()
    private val waiting = mutableMapOf<Int, MutableList<(NativeAd) -> Unit>>()

    fun get(slot: Int): NativeAd? = ads[slot]

    fun load(context: Context, slot: Int, onLoaded: (NativeAd) -> Unit) {
        ads[slot]?.let { onLoaded(it); return }
        waiting.getOrPut(slot) { mutableListOf() }.add(onLoaded)
        if (!loading.add(slot)) return
        AdLoader.Builder(context.applicationContext, BuildConfig.AD_UNIT_NATIVE)
            .forNativeAd { ad ->
                loading.remove(slot)
                ads.put(slot, ad)?.destroy()
                waiting.remove(slot)?.forEach { it(ad) }
            }
            .withAdListener(object : AdListener() {
                override fun onAdFailedToLoad(error: LoadAdError) {
                    loading.remove(slot)
                    waiting.remove(slot)
                }
            })
            .withNativeAdOptions(
                NativeAdOptions.Builder()
                    .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                    .build()
            )
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    fun clear() {
        ads.values.forEach { it.destroy() }
        ads.clear()
        loading.clear()
        waiting.clear()
    }
}

/** A full-width native ad row for the status grid. Shows nothing until an ad has loaded. */
@Composable
fun NativeAdRow(slot: Int, modifier: Modifier = Modifier) {
    val canRequestAds by AdsManager.canRequestAds.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var ad by remember(slot) { mutableStateOf(NativeAdPool.get(slot)) }

    LaunchedEffect(slot, canRequestAds) {
        if (canRequestAds && ad == null && slot < NativeAdPool.MAX_SLOTS) {
            NativeAdPool.load(context, slot) { ad = it }
        }
    }

    val loaded = ad ?: return
    val colors = NativeAdColors(
        container = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb(),
        title = MaterialTheme.colorScheme.onSurface.toArgb(),
        body = MaterialTheme.colorScheme.onSurfaceVariant.toArgb(),
        badge = MaterialTheme.colorScheme.tertiary.toArgb(),
        onBadge = MaterialTheme.colorScheme.onTertiary.toArgb(),
        button = MaterialTheme.colorScheme.primary.toArgb(),
        onButton = MaterialTheme.colorScheme.onPrimary.toArgb()
    )
    val badgeText = stringResource(R.string.ad_badge)

    AndroidView(
        factory = { ctx -> NativeAdRowView(ctx).adView },
        update = { view -> (view.tag as NativeAdRowView).bind(loaded, colors, badgeText) },
        modifier = modifier.fillMaxWidth()
    )
}

private data class NativeAdColors(
    val container: Int,
    val title: Int,
    val body: Int,
    val badge: Int,
    val onBadge: Int,
    val button: Int,
    val onButton: Int
)

/**
 * Builds a NativeAdView in code: icon, "Ad" badge, headline, body and a call-to-action button.
 * NativeAdView is final, so this holder owns one and stores itself in [NativeAdView.getTag].
 */
private class NativeAdRowView(private val context: Context) {
    val adView = NativeAdView(context)

    private fun dp(value: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics
    ).toInt()

    private val rowBackground = GradientDrawable().apply { cornerRadius = dp(16).toFloat() }
    private val icon = ImageView(context).apply {
        layoutParams = LinearLayout.LayoutParams(dp(48), dp(48))
        scaleType = ImageView.ScaleType.CENTER_CROP
        clipToOutline = true
        outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        setBackground(GradientDrawable().apply { cornerRadius = dp(12).toFloat() })
    }
    private val badge = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(6), dp(1), dp(6), dp(1))
    }
    private val headline = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginStart = dp(6)
        }
    }
    private val body = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }
    private val cta = Button(context).apply {
        isAllCaps = false
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        minHeight = dp(40)
        minimumHeight = dp(40)
        stateListAnimator = null
    }

    init {
        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(badge)
            addView(headline)
        }
        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
                marginEnd = dp(12)
            }
            addView(titleRow)
            addView(body)
        }
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(28), dp(12)) // extra end room for the AdChoices icon
            background = rowBackground
            addView(icon)
            addView(texts)
            addView(cta)
        }
        adView.addView(
            row,
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT)
        )
        adView.headlineView = headline
        adView.bodyView = body
        adView.iconView = icon
        adView.callToActionView = cta
        adView.tag = this
    }

    fun bind(ad: NativeAd, colors: NativeAdColors, badgeText: String) {
        rowBackground.setColor(colors.container)
        badge.text = badgeText
        badge.setTextColor(colors.onBadge)
        badge.background = GradientDrawable().apply {
            cornerRadius = dp(4).toFloat()
            setColor(colors.badge)
        }
        headline.setTextColor(colors.title)
        body.setTextColor(colors.body)
        cta.setTextColor(colors.onButton)
        cta.backgroundTintList = ColorStateList.valueOf(colors.button)

        headline.text = ad.headline
        body.text = ad.body
        body.visibility = if (ad.body.isNullOrBlank()) View.GONE else View.VISIBLE
        val drawable = ad.icon?.drawable
        icon.setImageDrawable(drawable)
        icon.visibility = if (drawable == null) View.GONE else View.VISIBLE
        cta.text = ad.callToAction
        cta.visibility = if (ad.callToAction.isNullOrBlank()) View.GONE else View.VISIBLE
        adView.setNativeAd(ad)
    }
}
