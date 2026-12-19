package dev.dashq.phone.core

/** Small text helpers shared by the BLE packet builders. */
object SafeText {

    /**
     * Truncates to at most [maxBytes] bytes of UTF-8 without splitting a
     * multibyte character.
     */
    @JvmStatic
    fun truncateUtf8(text: String, maxBytes: Int): String {
        if (maxBytes <= 0 || text.isEmpty()) return ""
        var end = 0
        var used = 0
        while (end < text.length) {
            val codePoint = text.codePointAt(end)
            val chars = Character.charCount(codePoint)
            val bytes = String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8).size
            if (used + bytes > maxBytes) break
            used += bytes
            end += chars
        }
        return text.substring(0, end)
    }
}
