package com.rahulsharma.statuspocket.update

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.edit
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import com.rahulsharma.statuspocket.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-app updates through Google Play, plus a force update controlled from Firebase Remote Config.
 *
 * Remote Config key `min_supported_version_code`: installs with a lower versionCode must update.
 * - Forced: Play's full-screen (immediate) update. If that is cancelled or not possible, a dialog
 *   that cannot be dismissed stays on screen with a button to the Play Store.
 * - Otherwise: a newer version on Play downloads in the background (flexible update), at most one
 *   prompt every few days, and [updateDownloaded] asks the UI to offer a restart.
 *
 * Updates only work for installs from Google Play (test with Play Console internal app sharing).
 */
class AppUpdater(
    private val activity: Activity,
    private val launcher: ActivityResultLauncher<IntentSenderRequest>
) {
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(activity)
    private val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _forceUpdate = MutableStateFlow(false)
    /** True when this version is no longer supported. The UI shows a blocking dialog. */
    val forceUpdate: StateFlow<Boolean> = _forceUpdate.asStateFlow()

    private val _updateDownloaded = MutableStateFlow(false)
    /** True when a background (flexible) update is ready to install. */
    val updateDownloaded: StateFlow<Boolean> = _updateDownloaded.asStateFlow()

    private val installListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) _updateDownloaded.value = true
    }

    /** Call once from onCreate. */
    fun check() {
        appUpdateManager.registerListener(installListener)
        val remoteConfig = FirebaseRemoteConfig.getInstance()
        remoteConfig.setConfigSettingsAsync(
            FirebaseRemoteConfigSettings.Builder()
                .setMinimumFetchIntervalInSeconds(if (BuildConfig.DEBUG) 0L else 3600L)
                .build()
        )
        remoteConfig.setDefaultsAsync(mapOf(KEY_MIN_VERSION to 1L))
        remoteConfig.fetchAndActivate().addOnCompleteListener {
            // On failure the last fetched (or default) values are used.
            val minVersion = remoteConfig.getLong(KEY_MIN_VERSION)
            val required = BuildConfig.VERSION_CODE < minVersion
            if (required) _forceUpdate.value = true
            checkPlay(required)
        }
    }

    private fun checkPlay(required: Boolean) {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                val available = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE
                when {
                    required && available && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) ->
                        start(info, AppUpdateType.IMMEDIATE)
                    !required && available && info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) &&
                        shouldPromptFlexible(info) -> {
                        prefs.edit { putLong(KEY_LAST_PROMPT, System.currentTimeMillis()) }
                        start(info, AppUpdateType.FLEXIBLE)
                    }
                    info.installStatus() == InstallStatus.DOWNLOADED -> _updateDownloaded.value = true
                }
            }
            .addOnFailureListener { Log.d(TAG, "Play update check failed: ${it.message}") }
    }

    private fun shouldPromptFlexible(info: AppUpdateInfo): Boolean {
        val staleDays = info.clientVersionStalenessDays() ?: 0
        val sinceLastPrompt = System.currentTimeMillis() - prefs.getLong(KEY_LAST_PROMPT, 0L)
        return staleDays >= MIN_STALENESS_DAYS && sinceLastPrompt >= PROMPT_GAP_MS
    }

    private fun start(info: AppUpdateInfo, type: Int) {
        try {
            appUpdateManager.startUpdateFlowForResult(info, launcher, AppUpdateOptions.newBuilder(type).build())
        } catch (e: Exception) {
            Log.w(TAG, "Could not start update flow", e)
        }
    }

    /** Call from onResume: finishes a forced update that was interrupted and notices finished downloads. */
    fun onResume() {
        appUpdateManager.appUpdateInfo.addOnSuccessListener { info ->
            if (info.installStatus() == InstallStatus.DOWNLOADED) _updateDownloaded.value = true
            if (_forceUpdate.value &&
                info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            ) {
                start(info, AppUpdateType.IMMEDIATE)
            }
        }
    }

    /** "Update" button in the force-update dialog. */
    fun startForcedUpdate() {
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                val canUpdateInApp = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                    info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
                if (canUpdateInApp) start(info, AppUpdateType.IMMEDIATE) else openPlayStore()
            }
            .addOnFailureListener { openPlayStore() }
    }

    /** "Restart" on the update-downloaded bar. Installs the update and restarts the app. */
    fun completeUpdate() {
        appUpdateManager.completeUpdate()
    }

    fun dismissDownloaded() {
        _updateDownloaded.value = false
    }

    fun release() {
        appUpdateManager.unregisterListener(installListener)
    }

    private fun openPlayStore() {
        val pkg = activity.packageName
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")))
        } catch (e: ActivityNotFoundException) {
            activity.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
            )
        }
    }

    private companion object {
        const val TAG = "AppUpdater"
        const val PREFS = "updates"
        const val KEY_MIN_VERSION = "min_supported_version_code"
        const val KEY_LAST_PROMPT = "last_flexible_prompt"
        const val MIN_STALENESS_DAYS = 2
        const val PROMPT_GAP_MS = 3L * 24 * 60 * 60 * 1000
    }
}
