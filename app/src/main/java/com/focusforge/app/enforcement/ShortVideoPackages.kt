package com.focusforge.app.enforcement

/**
 * Heuristic set of known short-video / vertical-feed packages.
 * Used for informational category badges in App Shield (Standard & Full flavors).
 * Does not require AccessibilityService or extra permissions.
 */
object ShortVideoPackages {

    val KNOWN_SHORT_VIDEO_PACKAGES: Set<String> = setOf(
        // TikTok variants
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme",
        "com.zhiliaoapp.musically.go",
        // YouTube (Shorts)
        "com.google.android.youtube",
        // Instagram (Reels)
        "com.instagram.android",
        "com.instagram.lite",
        // Snapchat (Spotlight)
        "com.snapchat.android",
        // Regional / other short-video apps
        "video.like",
        "com.eterno.shortvideos",       // Josh
        "in.mohalla.video",             // Moj
        "in.mohalla.sharechat",         // ShareChat
        "com.next.innovation.takatak",  // MX TakaTak
        "com.kwai.video",               // Kwai
        "com.kuaishou.nebula",
        "com.roposo.android",
        "com.chingari.app"
    )

    fun isShortVideo(packageName: String): Boolean {
        return KNOWN_SHORT_VIDEO_PACKAGES.contains(packageName)
    }
}
