package com.moalfarras.moplayer.data.repository

/** Keep the supplied transport; a failed HTTPS request must never expose credentials over HTTP. */
internal fun httpUrlCandidates(raw: String, trailingSlash: Boolean = false): List<String> {
    val normalized = raw.trim()
    if (normalized.isBlank()) return emptyList()
    val withScheme = if (normalized.startsWith("http://", ignoreCase = true) || normalized.startsWith("https://", ignoreCase = true)) {
        normalized
    } else {
        "http://${normalized.trimStart('/')}"
    }
    val candidates = buildList {
        add(withScheme)
        // An explicitly HTTP-only panel remains usable. Its existing HTTPS upgrade may help
        // a transport failure, but a user-supplied HTTPS address has no cleartext alternative.
        if (withScheme.startsWith("http://", ignoreCase = true) && !withScheme.contains(":80/")) {
            add(withScheme.replaceFirst("http://", "https://", ignoreCase = true))
        }
    }
    return candidates.map { if (trailingSlash && !it.endsWith('/')) "$it/" else it }.distinct()
}
