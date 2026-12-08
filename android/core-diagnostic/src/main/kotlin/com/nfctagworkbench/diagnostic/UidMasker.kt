package com.nfctagworkbench.diagnostic

object UidMasker {
    const val MASK_TOKEN = "••"
    private val HEX_BYTE_REGEX = Regex("^[0-9A-F]{2}$")

    fun mask(uidBytes: ByteArray): String {
        if (uidBytes.isEmpty()) return ""
        val visibleCount = when (uidBytes.size) {
            1 -> 0
            2 -> 1
            else -> 2
        }
        return uidBytes.indices.joinToString(":") { index ->
            if (index < visibleCount) {
                "%02X".format(uidBytes[index].toInt() and 0xFF)
            } else {
                MASK_TOKEN
            }
        }
    }

    fun formatRaw(uidBytes: ByteArray): String =
        uidBytes.joinToString(":") { "%02X".format(it.toInt() and 0xFF) }

    fun maskHex(rawHex: String): String {
        val cleaned = rawHex.replace(":", "")
            .replace("-", "")
            .replace(" ", "")
            .trim()
        if (cleaned.isEmpty()) return ""
        require(cleaned.length % 2 == 0) { "Hex UID string must contain an even number of hex digits." }
        val bytes = ByteArray(cleaned.length / 2) { i ->
            cleaned.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
        return mask(bytes)
    }

    fun isProperlyMasked(maskedUid: String?, expectedByteLength: Int? = null): Boolean {
        if (maskedUid.isNullOrBlank()) return false
        val segments = maskedUid.split(":")
        if (expectedByteLength != null && expectedByteLength > 0 && segments.size != expectedByteLength) {
            return false
        }
        var maskedCount = 0
        for (segment in segments) {
            if (segment == MASK_TOKEN) {
                maskedCount++
            } else if (!HEX_BYTE_REGEX.matches(segment)) {
                return false
            }
        }
        return maskedCount >= 1
    }
}
