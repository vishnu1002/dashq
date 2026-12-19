package dev.dashq.phone.core

import org.junit.Assert.assertEquals
import org.junit.Test

class SafeTextTest {

    @Test
    fun shortTextIsUnchanged() {
        assertEquals("dashq", SafeText.truncateUtf8("dashq", 17))
    }

    @Test
    fun asciiIsTruncatedByBytes() {
        assertEquals("0123456789ABCDEFG", SafeText.truncateUtf8("0123456789ABCDEFGHIJ", 17))
    }

    @Test
    fun multibyteCharacterIsNeverSplit() {
        // 10 x 'e with acute' = 20 bytes; 17 bytes fit only 8 characters.
        assertEquals("éééééééé", SafeText.truncateUtf8("éééééééééé", 17))
    }

    @Test
    fun emojiIsNeverSplit() {
        val text = "Go 🚀 now 🚀"
        val result = SafeText.truncateUtf8(text, 10)
        assertEquals("Go 🚀 no", result)
    }

    @Test
    fun zeroOrNegativeLimitGivesEmpty() {
        assertEquals("", SafeText.truncateUtf8("dashq", 0))
        assertEquals("", SafeText.truncateUtf8("dashq", -1))
    }
}
