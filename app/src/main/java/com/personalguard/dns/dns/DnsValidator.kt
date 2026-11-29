package com.personalguard.dns.dns

data class DnsPreset(
    val name: String,
    val hostname: String,
    val description: String
)

object DnsValidator {
    private val LABEL_REGEX = Regex("^[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?$")
    private val IPV4_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")

    val PRESETS: List<DnsPreset> = listOf(
        DnsPreset(
            name = "AdGuard Family",
            hostname = "family.adguard-dns.com",
            description = "Blocks adult sites, ads, trackers & malware"
        ),
        DnsPreset(
            name = "Cloudflare Family",
            hostname = "family.cloudflare-dns.com",
            description = "Blocks malware & adult content (1.1.1.3)"
        ),
        DnsPreset(
            name = "CleanBrowsing Family",
            hostname = "family-filter-dns.cleanbrowsing.org",
            description = "Strict adult filter, SafeSearch & phishing block"
        ),
        DnsPreset(
            name = "Quad9 Security",
            hostname = "dns.quad9.net",
            description = "Blocks malicious & phishing domains"
        ),
        DnsPreset(
            name = "AdGuard Standard",
            hostname = "dns.adguard-dns.com",
            description = "Blocks ads, trackers & malware"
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
