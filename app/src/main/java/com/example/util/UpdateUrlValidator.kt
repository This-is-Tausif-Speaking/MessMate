package com.example.util

import java.net.URI

/**
 * Central URL allowlists shared across repository, ViewModel, and UI so untrusted
 * update links or external avatar tracking URLs can never slip past a single layer.
 */
object UpdateUrlValidator {
    private val allowedManifestHosts = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com"
    )

    private val allowedRepoPrefixes = listOf(
        "/This-is-Tausif-Speaking/MessMate/",
        "/This-is-Tausif-Speaking/MessMate-Releases/"
    )

    private val googleAvatarHostRegex = Regex("^lh[0-9]+\\.googleusercontent\\.com$")

    fun isAllowedManifestUrl(rawUrl: String): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        if (uri.rawUserInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.path.orEmpty()
        return when (host) {
            "github.com" -> allowedRepoPrefixes.any { path.startsWith(it, ignoreCase = true) }
            "objects.githubusercontent.com", "release-assets.githubusercontent.com" -> true
            else -> false
        }
    }

    fun isAllowedApkUrl(rawUrl: String): Boolean {
        val uri = parseHttpsUri(rawUrl) ?: return false
        if (uri.rawUserInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        val path = uri.path.orEmpty()
        if (!path.endsWith(".apk", ignoreCase = true)) return false
        return when (host) {
            "github.com" -> allowedRepoPrefixes.any { path.startsWith(it, ignoreCase = true) }
            "objects.githubusercontent.com", "release-assets.githubusercontent.com" -> true
            else -> false
        }
    }

    fun isAllowedAvatarUrl(rawUrl: String): Boolean {
        if (rawUrl.length > 512) return false
        val uri = parseHttpsUri(rawUrl) ?: return false
        if (uri.rawUserInfo != null) return false
        val host = uri.host?.lowercase() ?: return false
        return googleAvatarHostRegex.matches(host)
    }

    private fun parseHttpsUri(rawUrl: String): URI? {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://")) return null
        return runCatching { URI(trimmed) }.getOrNull()
            ?.takeIf { it.scheme.equals("https", ignoreCase = true) && !it.host.isNullOrBlank() }
    }
}
