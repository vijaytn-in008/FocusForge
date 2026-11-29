package com.focusforge.app.enforcement

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import com.focusforge.app.data.model.AppCategoryTag
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves an installed app's [AppCategoryTag] using Android's [ApplicationInfo.category]
 * (API 26+) combined with package-name heuristics for short-video and game apps.
 * Results are cached in memory for the lifetime of the process.
 */
@Singleton
class AppCategoryResolver @Inject constructor() {

    private val cache = ConcurrentHashMap<String, AppCategoryTag>()

    fun resolve(packageName: String, context: Context): AppCategoryTag {
        cache[packageName]?.let { return it }

        val systemCategory = try {
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getApplicationInfo(
                    packageName,
                    PackageManager.ApplicationInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getApplicationInfo(packageName, 0)
            }
            appInfo.category
        } catch (_: Exception) {
            ApplicationInfo.CATEGORY_UNDEFINED
        }

        val resolved = resolve(packageName, systemCategory)
        cache[packageName] = resolved
        return resolved
    }

    /**
     * Pure resolution function (unit-testable without Android Context).
     */
    fun resolve(packageName: String, systemCategory: Int): AppCategoryTag {
        if (ShortVideoPackages.isShortVideo(packageName)) {
            return AppCategoryTag.SHORT_VIDEO
        }
        if (GamePackageHeuristics.isGame(packageName) ||
            systemCategory == ApplicationInfo.CATEGORY_GAME
        ) {
            return AppCategoryTag.GAMES
        }
        if (systemCategory == ApplicationInfo.CATEGORY_SOCIAL || isKnownSocialPackage(packageName)) {
            return AppCategoryTag.SOCIAL
        }
        if (systemCategory == ApplicationInfo.CATEGORY_VIDEO ||
            systemCategory == ApplicationInfo.CATEGORY_AUDIO ||
            systemCategory == ApplicationInfo.CATEGORY_IMAGE ||
            isKnownEntertainmentPackage(packageName)
        ) {
            return AppCategoryTag.ENTERTAINMENT
        }
        if (systemCategory == ApplicationInfo.CATEGORY_PRODUCTIVITY) {
            return AppCategoryTag.PRODUCTIVITY
        }
        return AppCategoryTag.OTHER
    }

    private fun isKnownSocialPackage(packageName: String): Boolean {
        return packageName in KNOWN_SOCIAL_PACKAGES
    }

    private fun isKnownEntertainmentPackage(packageName: String): Boolean {
        return packageName in KNOWN_ENTERTAINMENT_PACKAGES
    }

    companion object {
        private val KNOWN_SOCIAL_PACKAGES = setOf(
            "com.facebook.katana",
            "com.facebook.lite",
            "com.facebook.orca",
            "com.twitter.android",
            "com.reddit.frontpage",
            "com.discord",
            "org.telegram.messenger",
            "com.whatsapp",
            "com.linkedin.android",
            "com.pinterest",
            "com.tumblr",
            "com.threads.android",
            "com.instagram.barcelona"
        )

        private val KNOWN_ENTERTAINMENT_PACKAGES = setOf(
            "com.netflix.mediaclient",
            "com.amazon.avod.thirdpartyclient",
            "com.disney.disneyplus",
            "in.startv.hotstar",
            "com.spotify.music",
            "tv.twitch.android.app",
            "com.hbo.hbonow",
            "com.jio.media.ondemand",
            "com.sonyliv",
            "com.zee5.wanda"
        )
    }
}
