package com.nfcbusinspector.security

/**
 * Masks sensitive card identifiers by default so full UIDs are never persisted or shown
 * in normal inspection views unless explicitly authorized for a developer-owned test tag.
 */
object IdentifierMasker {

    private const val MASK_TOKEN = "••"

    /**
     * Formats raw UID bytes into colon-separated uppercase hex and masks trailing bytes.
     * Example: [0x04, 0xA2, 0x7F, 0x19] -> "04:A2:••:••"
     */
    fun maskUidBytes(uidBytes: ByteArray?): String {
        if (uidBytes == null || uidBytes.isEmpty()) {
            return "Unavailable"
        }
        val hexParts = uidBytes.map { byte -> "%02X".format(byte.toInt() and 0xFF) }
        return maskHexSegments(hexParts)
    }

    /**
     * Masks an already colon-separated or contiguous hex UID string.
     */
    fun maskUidHex(rawHex: String?): String {
        if (rawHex.isNullOrBlank()) return "Unavailable"
        val cleaned = rawHex.trim()
            .replace("-", ":")
            .replace(" ", ":")
        val segments = if (cleaned.contains(":")) {
            cleaned.split(":").filter { it.isNotBlank() }.map { it.uppercase() }
        } else {
            cleaned.chunked(2).map { it.uppercase() }
        }
        if (segments.isEmpty()) return "Unavailable"
        return maskHexSegments(segments)
    }

    /**
     * Formats raw UID bytes as unmasked uppercase colon-separated hex (strictly for
     * in-memory test-tag use when explicit opt-in is enabled).
     */
    fun formatRawUidBytes(uidBytes: ByteArray?): String? {
        if (uidBytes == null || uidBytes.isEmpty()) return null
        return uidBytes.joinToString(":") { byte -> "%02X".format(byte.toInt() and 0xFF) }
    }

    private fun maskHexSegments(segments: List<String>): String {
        return when (segments.size) {
            0 -> "Unavailable"
            1 -> MASK_TOKEN
            2 -> "${segments[0]}:$MASK_TOKEN"
            3 -> "${segments[0]}:$MASK_TOKEN:$MASK_TOKEN"
            else -> {
                val visiblePrefix = segments.take(2)
                val maskedTail = List(segments.size - 2) { MASK_TOKEN }
                (visiblePrefix + maskedTail).joinToString(":")
            }
        }
    }
}
