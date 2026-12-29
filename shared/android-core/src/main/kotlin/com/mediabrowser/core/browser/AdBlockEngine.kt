package com.mediabrowser.core.browser

import android.net.Uri
import java.util.concurrent.atomic.AtomicInteger

class AdBlockEngine(
    initialBlockedDomains: Set<String> = DEFAULT_BLOCKED_DOMAINS
) {
    private val blockedDomains: MutableSet<String> = initialBlockedDomains.toMutableSet()
    private val blockedCounter = AtomicInteger(0)

    val blockedCount: Int
        get() = blockedCounter.get()

    fun resetCounter() {
        blockedCounter.set(0)
    }

    fun addBlockedDomains(domains: Collection<String>) {
        blockedDomains.addAll(domains.map { it.trim().lowercase() }.filter { it.isNotEmpty() })
    }

    fun shouldBlockRequest(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val host = runCatching { Uri.parse(url).host?.lowercase() }.getOrNull() ?: return false
        if (matchesBlockedHost(host)) {
            blockedCounter.incrementAndGet()
            return true
        }
        val lowerUrl = url.lowercase()
        if (BLOCKED_URL_PATTERNS.any { lowerUrl.contains(it) }) {
            blockedCounter.incrementAndGet()
            return true
        }
        return false
    }

    fun isSuspiciousRedirect(
        currentHost: String?,
        targetUrl: String,
        isRedirect: Boolean,
        hasGesture: Boolean
    ): Boolean {
        val targetHost = runCatching { Uri.parse(targetUrl).host?.lowercase() }.getOrNull() ?: return false
        if (matchesBlockedHost(targetHost)) {
            blockedCounter.incrementAndGet()
            return true
        }
        if (currentHost.isNullOrBlank()) return false
        val sameBaseDomain = baseDomain(currentHost.lowercase()) == baseDomain(targetHost)
        if (!sameBaseDomain && (isRedirect || !hasGesture)) {
            blockedCounter.incrementAndGet()
            return true
        }
        return false
    }

    private fun matchesBlockedHost(host: String): Boolean {
        var candidate = host
        while (candidate.isNotEmpty()) {
            if (blockedDomains.contains(candidate)) return true
            val dotIndex = candidate.indexOf('.')
            if (dotIndex == -1) break
            candidate = candidate.substring(dotIndex + 1)
        }
        return false
    }

    private fun baseDomain(host: String): String {
        val parts = host.split('.')
        return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host
    }

    companion object {
        private val BLOCKED_URL_PATTERNS = listOf(
            "/popunder",
            "/popup.js",
            "adserver",
            "doubleclick.net",
            "googlesyndication",
            "exoclick",
            "propellerads",
            "popads",
            "popcash",
            "adsterra",
            "hilltopads"
        )

        val DEFAULT_BLOCKED_DOMAINS = setOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "googletagmanager.com",
            "google-analytics.com",
            "adnxs.com",
            "adsrvr.org",
            "taboola.com",
            "outbrain.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "exoclick.com",
            "juicyads.com",
            "trafficjunky.net",
            "adsterra.com",
            "hilltopads.net",
            "clickadu.com",
            "monetag.com",
            "mc.yandex.ru",
            "scorecardresearch.com",
            "quantserve.com",
            "criteo.com"
        )
    }
}
