package com.mediabrowser.core.browser

import android.net.Uri
import java.net.URLEncoder

/**
 * Normalisiert Nutzereingaben aus der Adressleiste.
 * Fügt bei Domain-Eingaben (z. B. "google.de" oder "huhu.to/watch") automatisch "https://" hinzu,
 * ohne dass der Nutzer das Protokoll eintippen muss.
 */
object UrlNormalizer {

    private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?([/?#].*)?$")
    private val DOMAIN_REGEX = Regex("^[a-zA-Z0-9_-]+(\\.[a-zA-Z0-9_-]+)+(:\\d+)?([/?#].*)?$")

    fun normalize(rawInput: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "https://www.google.com"

        // Fire-TV-Tastaturen fügen nach einem Punkt oft automatisch ein Leerzeichen ein
        val cleaned = trimmed.replace(Regex("\\.\\s+"), ".")

        val lower = cleaned.lowercase()
        if (lower.startsWith("https://") || lower.startsWith("http://")) {
            return cleaned
        }

        // Lokale Adressen oder explizite IPv4-Adressen
        if (lower.startsWith("localhost") || IPV4_REGEX.matches(cleaned)) {
            return "http://$cleaned"
        }

        // Domain-Eingabe ohne Leerzeichen
        if (!cleaned.contains(" ") && DOMAIN_REGEX.matches(cleaned)) {
            return "https://$cleaned"
        }

        // Freie Suchanfrage
        val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrDefault(trimmed.replace(" ", "+"))
        return "https://www.google.com/search?q=$encoded"
    }

    fun displayHost(url: String): String {
        if (url.isBlank()) return ""
        val parsed = runCatching { Uri.parse(url) }.getOrNull()
        val host = parsed?.host?.removePrefix("www.")
        return if (!host.isNullOrBlank()) host else url.removePrefix("https://").removePrefix("http://")
    }
}
