package com.savsir.sieve.service

import com.savsir.sieve.core.presets.FinancePresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SnapshotExtractorTest {
    private fun extract(
        pkg: String = "com.example.app",
        title: CharSequence? = "Title",
        text: CharSequence? = null,
        bigText: CharSequence? = null,
        sender: CharSequence? = null,
        messageText: CharSequence? = null,
        isSms: Boolean = false,
        apiLevel: Int = 34,
    ) = SnapshotExtractor.fromExtras(
        key = "key",
        pkg = pkg,
        appLabel = "App",
        postedAt = 1_000L,
        title = title,
        text = text,
        bigText = bigText,
        lastMessageSender = sender,
        lastMessageText = messageText,
        isSms = isSms,
        apiLevel = apiLevel,
    )

    @Test
    fun bigTextPreferred() {
        val s = extract(text = "short", bigText = "the long expanded text", messageText = "msg")
        assertEquals("the long expanded text", s.text)
        assertEquals("Title", s.title)
        assertNull(s.sender)

        val fallback = extract(text = "short", messageText = "msg")
        assertEquals("msg", fallback.text)

        val plain = extract(text = "short")
        assertEquals("short", plain.text)

        val empty = extract()
        assertEquals("", empty.text)
    }

    @Test
    fun messagingSenderUsed() {
        val s = extract(text = "2 new messages", sender = "Ayse", messageText = "Are you home?")
        assertEquals("Ayse", s.sender)
        assertEquals("Are you home?", s.text)
    }

    @Test
    fun redactedOnlyOnApi35ForBankOrSms() {
        val bank = FinancePresets.BANK_PACKAGES.first()

        assertTrue(extract(pkg = bank, apiLevel = 35).isRedacted)
        assertTrue(extract(pkg = "com.example.sms", isSms = true, apiLevel = 36).isRedacted)

        // Older API: never redacted.
        assertFalse(extract(pkg = bank, apiLevel = 34).isRedacted)
        // Not a bank or SMS app.
        assertFalse(extract(pkg = "com.example.app", apiLevel = 35).isRedacted)
        // Text present.
        assertFalse(extract(pkg = bank, text = "TRY 100 spent", apiLevel = 35).isRedacted)
        // Blank title.
        assertFalse(extract(pkg = bank, title = " ", apiLevel = 35).isRedacted)
    }
}
