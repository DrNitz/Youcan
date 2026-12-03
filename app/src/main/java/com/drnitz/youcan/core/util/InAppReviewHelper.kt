package com.drnitz.youcan.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.drnitz.youcan.data.preferences.UserPreferences
import com.google.android.play.core.review.ReviewManagerFactory

/**
 * Policy and launcher for Google Play In-App Review with Play Store deep-link fallback.
 */
object InAppReviewHelper {

    const val STATE_NONE = "NONE"
    const val STATE_RATED = "RATED"
    const val STATE_REMIND_LATER = "REMIND_LATER"
    const val STATE_NOT_NOW = "NOT_NOW"

    const val MIN_DAYS_SINCE_FIRST_SEEN = 1L
    const val MIN_COMPLETED_SESSIONS = 1
    const val REMIND_LATER_COOLDOWN_DAYS = 7L
    const val NOT_NOW_COOLDOWN_DAYS = 30L
    const val MAX_NOT_NOW_DISMISSALS = 2

    private const val DAY_MILLIS = 86_400_000L
    private const val PLAY_STORE_PACKAGE = "com.android.vending"

    fun shouldShowReviewPrompt(
        prefs: UserPreferences,
        completedSessionsCount: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (prefs.reviewPromptState == STATE_RATED) return false
        if (prefs.reviewNotNowCount >= MAX_NOT_NOW_DISMISSALS) return false
        if (prefs.reviewFirstSeenMillis <= 0L) return false
        if (nowMillis - prefs.reviewFirstSeenMillis < MIN_DAYS_SINCE_FIRST_SEEN * DAY_MILLIS) return false
        if (completedSessionsCount < MIN_COMPLETED_SESSIONS) return false

        return when (prefs.reviewPromptState) {
            STATE_REMIND_LATER ->
                nowMillis - prefs.reviewLastPromptMillis >= REMIND_LATER_COOLDOWN_DAYS * DAY_MILLIS
            STATE_NOT_NOW ->
                nowMillis - prefs.reviewLastPromptMillis >= NOT_NOW_COOLDOWN_DAYS * DAY_MILLIS
            else -> true
        }
    }

    /**
     * Launches Google Play's native In-App Review sheet when installed from Play Store,
     * and opens the Play Store listing directly for sideloaded/debug builds or on failure
     * (since Play In-App Review silently no-ops on non-Play installs).
     */
    fun launchPlayInAppReviewOrStore(context: Context) {
        val activity = context.findActivity()
        if (activity != null && isInstalledFromPlayStore(activity)) {
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnCompleteListener { requestTask ->
                if (activity.isFinishing || activity.isDestroyed) return@addOnCompleteListener
                if (requestTask.isSuccessful) {
                    manager.launchReviewFlow(activity, requestTask.result)
                } else {
                    openPlayStoreListing(activity)
                }
            }
        } else {
            openPlayStoreListing(context)
        }
    }

    fun isInstalledFromPlayStore(context: Context): Boolean {
        return runCatching {
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getInstallerPackageName(context.packageName)
            }
            installer == PLAY_STORE_PACKAGE
        }.getOrDefault(false)
    }

    fun openPlayStoreListing(context: Context) {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$pkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(marketIntent) }
            .onFailure {
                runCatching { context.startActivity(webIntent) }
                    .onFailure {
                        Toast.makeText(
                            context,
                            "Google Play Store is not available on this device",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
            }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
