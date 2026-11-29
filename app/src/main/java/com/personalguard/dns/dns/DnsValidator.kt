package com.personalguard.dns.dns

enum class DnsCategory(val label: String) {
    FAMILY("Family & Adult Block"),
    SECURITY("Malware & Security"),
    ADBLOCK("Ad-Block & Privacy"),
    GENERAL("Fast & General")
}

data class DnsPreset(
    val name: String,
    val hostname: String,
    val category: DnsCategory,
    val description: String
)

object DnsValidator {
    private val LABEL_REGEX = Regex("^[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$")
    private val IPV4_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

    val PRESETS: List<DnsPreset> = listOf(
        DnsPreset(
            name = "AdGuard Family",
            hostname = "family.adguard-dns.com",
            category = DnsCategory.FAMILY,
            description = "Blocks adult sites, ads, trackers & malware + SafeSearch"
        ),
        DnsPreset(
            name = "Cloudflare Family",
            hostname = "family.cloudflare-dns.com",
            category = DnsCategory.FAMILY,
            description = "Blocks malware & adult content (1.1.1.3)"
        ),
        DnsPreset(
            name = "CleanBrowsing Family",
            hostname = "family-filter-dns.cleanbrowsing.org",
            category = DnsCategory.FAMILY,
            description = "Strict adult filter, SafeSearch & phishing block"
        ),
        DnsPreset(
            name = "CleanBrowsing Adult",
            hostname = "adult-filter-dns.cleanbrowsing.org",
            category = DnsCategory.FAMILY,
            description = "Blocks adult & malicious sites without forcing SafeSearch"
        ),
        DnsPreset(
            name = "Control D Family",
            hostname = "family.freedns.controld.com",
            category = DnsCategory.FAMILY,
            description = "Blocks malware, ads, trackers & adult content"
        ),
        DnsPreset(
            name = "Mullvad All-Block",
            hostname = "all.dns.mullvad.net",
            category = DnsCategory.FAMILY,
            description = "Blocks ads, trackers, malware, adult & gambling"
        ),
        DnsPreset(
            name = "DNS0.eu Kids",
            hostname = "kids.dns0.eu",
            category = DnsCategory.FAMILY,
            description = "European privacy DNS blocking adult sites & malware"
        ),
        DnsPreset(
            name = "Quad9 Security",
            hostname = "dns.quad9.net",
            category = DnsCategory.SECURITY,
            description = "Blocks malicious, ransomware & phishing domains"
        ),
        DnsPreset(
            name = "Cloudflare Malware",
            hostname = "security.cloudflare-dns.com",
            category = DnsCategory.SECURITY,
            description = "Blocks malware & phishing domains (1.1.1.2)"
        ),
        DnsPreset(
            name = "NextDNS",
            hostname = "dns.nextdns.io",
            category = DnsCategory.ADBLOCK,
            description = "Custom blocklists, parental controls & analytics (enter Profile ID for <id>.dns.nextdns.io)"
        ),
        DnsPreset(
            name = "AdGuard Standard",
            hostname = "dns.adguard-dns.com",
            category = DnsCategory.ADBLOCK,
            description = "Blocks ads, trackers & phishing domains"
        ),
        DnsPreset(
            name = "Control D Ads & Malware",
            hostname = "p2.freedns.controld.com",
            category = DnsCategory.ADBLOCK,
            description = "Blocks malware, ads & trackers"
        ),
        DnsPreset(
            name = "Cloudflare 1.1.1.1",
            hostname = "one.one.one.one",
            category = DnsCategory.GENERAL,
            description = "Fast privacy-focused encrypted DNS (no filtering)"
        ),
        DnsPreset(
            name = "Google Public DNS",
            hostname = "dns.google",
            category = DnsCategory.GENERAL,
            description = "Fast global encrypted DNS (no filtering)"
        )
    )

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun isValidHostname(raw: String): Boolean {
        val host = normalize(raw)
        if (host.isEmpty() || host.length > 253) return false
        if (host.contains("://") || host.contains("/") || host.contains(" ") || host.contains(":")) {
            return false
        }
        if (IPV4_REGEX.matches(host)) return false
        val labels = host.split('.')
        if (labels.size < 2) return false
        if (labels.last().all { it.isDigit() }) return false
        return labels.all { LABEL_REGEX.matches(it) }
    }
}
