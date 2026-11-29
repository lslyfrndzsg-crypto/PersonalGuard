package com.personalguard.dns.update

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {
    fun toVersionCode(): Int = major * 10_000 + minor * 100 + patch

    val displayName: String get() = "$major.$minor.$patch"

    override fun compareTo(other: SemanticVersion): Int =
        toVersionCode().compareTo(other.toVersionCode())
}

object VersionParser {
    private val SEMVER_REGEX = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:[-+].*)?$")

    fun parse(tagOrVersion: String): SemanticVersion? {
        val match = SEMVER_REGEX.matchEntire(tagOrVersion.trim()) ?: return null
        val major = match.groupValues[1].toIntOrNull() ?: return null
        val minor = match.groupValues[2].toIntOrNull() ?: return null
        val patch = match.groupValues[3].toIntOrNull() ?: return null
        if (minor >= 100 || patch >= 100) return null
        return SemanticVersion(major, minor, patch)
    }

    fun isUpdateAvailable(remoteTag: String, currentVersionCode: Int): Boolean {
        val remote = parse(remoteTag) ?: return false
        return remote.toVersionCode() > currentVersionCode
    }
}
