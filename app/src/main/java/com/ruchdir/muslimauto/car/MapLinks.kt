package com.ruchdir.muslimauto.car

import java.net.URLDecoder
import java.net.URLEncoder

/** Turns `geo:` navigation links into a Google Maps page the car browser can show. */
internal object MapLinks {

    private val POINT = Regex("""^(-?\d+(?:\.\d+)?),(-?\d+(?:\.\d+)?)""")

    /** Any other link comes back unchanged. */
    fun forBrowser(link: String): String {
        if (!link.startsWith("geo:", ignoreCase = true)) return link
        val body = link.substring(4)
        val here = POINT.find(body)?.value?.takeIf { it != "0,0" }
        val query = body.substringAfter("?", "")
            .split('&')
            .firstOrNull { it.startsWith("q=") }
            ?.removePrefix("q=")
            ?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
            .orEmpty()

        // "lat,lng(name)" is a destination; other words are something to look for.
        val destination = POINT.find(query)?.value
        return when {
            destination != null ->
                "https://www.google.com/maps/dir/?api=1&destination=$destination"
            query.isNotBlank() -> {
                val words = URLEncoder.encode(query, "UTF-8")
                if (here != null) {
                    "https://www.google.com/maps/search/$words/@$here,14z"
                } else {
                    "https://www.google.com/maps/search/?api=1&query=$words"
                }
            }
            here != null -> "https://www.google.com/maps/search/?api=1&query=$here"
            else -> "https://www.google.com/maps"
        }
    }
}
