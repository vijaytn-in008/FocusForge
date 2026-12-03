package com.focusforge.app.enforcement

/**
 * Fast, pure-JVM heuristic classifier for adult domains and their subdomains.
 * Complements the binary blocklist and CleanBrowsing Adult Filter upstream DNS.
 */
object AdultDomainClassifier {

    private val ADULT_TLDS = setOf(
        "xxx", "porn", "sex", "adult", "sexy"
    )

    // Unambiguous adult brand/compound tokens matched anywhere in a label.
    private val ADULT_BRAND_SUBSTRINGS = listOf(
        "pornhub", "xvideos", "xnxx", "redtube", "youporn", "xhamster",
        "chaturbate", "stripchat", "bongacams", "spankbang", "onlyfans",
        "brazzers", "nhentai", "rule34", "hanime", "livejasmin", "myfreecams",
        "eporner", "sexchat", "camgirl", "tube8", "txxx", "upornia",
        "fapello", "simpcity", "coomer", "javhd", "hentaihaven", "bangbros",
        "realitykings", "naughtyamerica", "evilangel", "kink", "adultfriendfinder",
        "camsoda", "flirt4free", "jerkmate", "motherless", "efukt", "heavy-r",
        "daftsex", "hqporner", "vporn", "tnaflix", "drtuber", "xtube",
        "sunporno", "alotporn", "4tube", "porntrex", "yespornplease"
    )

    // Exact label-part tokens (split on '-' and '_') to avoid false positives like "essex" or "cambridge".
    private val EXACT_ADULT_TOKENS = setOf(
        "porn", "porno", "xxx", "nsfw", "hentai", "erotica", "erotic",
        "fetish", "bdsm", "milf", "nude", "nudes", "sex", "sexy",
        "camgirls", "webcams", "escort", "escorts", "jav", "boobs", "tits"
    )

    /**
     * Returns true if [rawDomain] (or any of its parent labels/TLD) matches adult domain heuristics.
     */
    fun isLikelyAdultDomain(rawDomain: String): Boolean {
        val normalized = DomainNormalizer.normalize(rawDomain)
        if (normalized.isEmpty()) return false

        val labels = normalized.split(".")
        if (labels.size < 2) return false

        val tld = labels.last()
        if (tld in ADULT_TLDS) return true

        // Inspect all non-TLD labels (covers both root domain and subdomains like porn.example.com)
        for (i in 0 until labels.size - 1) {
            val label = labels[i]
            if (label.isEmpty()) continue

            for (brand in ADULT_BRAND_SUBSTRINGS) {
                if (label.contains(brand)) return true
            }

            val tokens = label.split('-', '_')
            for (token in tokens) {
                if (token in EXACT_ADULT_TOKENS) return true
            }
        }
        return false
    }

    /**
     * Extracts the registrable root domain (eTLD+1) for subdomain-wide caching.
     * Example: "cdn1.media.example.com" -> "example.com", "a.b.co.uk" -> "b.co.uk".
     */
    fun extractRegistrableRoot(rawDomain: String): String {
        val normalized = DomainNormalizer.normalize(rawDomain)
        if (normalized.isEmpty()) return ""
        val parts = normalized.split(".")
        if (parts.size <= 2) return normalized

        // Common two-label public suffixes (ccTLD second-level domains)
        val last = parts.last()
        val secondLast = parts[parts.size - 2]
        val isTwoLevelSuffix = last.length == 2 && secondLast in COMMON_CC_SLDS && parts.size >= 3
        return if (isTwoLevelSuffix) {
            parts.takeLast(3).joinToString(".")
        } else {
            parts.takeLast(2).joinToString(".")
        }
    }

    private val COMMON_CC_SLDS = setOf(
        "co", "com", "net", "org", "edu", "gov", "ac", "or", "ne"
    )
}
