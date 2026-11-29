package com.focusforge.app.enforcement

/**
 * Heuristic package prefixes and exact package names for known mobile games
 * and game launchers, complementing Android's ApplicationInfo.CATEGORY_GAME.
 */
object GamePackageHeuristics {

    val KNOWN_GAME_PREFIXES: Set<String> = setOf(
        "com.supercell.",
        "com.king.",
        "com.miniclip.",
        "com.rovio.",
        "com.pubg.",
        "com.activision.callofduty.",
        "com.mojang.",
        "com.innersloth.",
        "com.ea.",
        "com.gameloft.",
        "com.nianticlabs.",
        "com.miHoYo.",
        "com.HoYoverse.",
        "com.roblox.",
        "com.kiloo.",
        "com.outfit7.",
        "com.playrix.",
        "com.zynga.",
        "com.halfbrick.",
        "com.nekki.",
        "com.krafton.",
        "com.riotgames.",
        "com.epicgames.",
        "com.garena."
    )

    val KNOWN_GAME_PACKAGES: Set<String> = setOf(
        "com.tencent.ig",
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.mobile.legends",
        "com.google.android.play.games"
    )

    fun isGame(packageName: String): Boolean {
        if (KNOWN_GAME_PACKAGES.contains(packageName)) return true
        return KNOWN_GAME_PREFIXES.any { packageName.startsWith(it) }
    }
}
