package com.savsir.sieve.service

import com.savsir.sieve.service.PackageAliases.GEMINI_APP
import com.savsir.sieve.service.PackageAliases.GOOGLE_APP
import org.junit.Assert.assertEquals
import org.junit.Test

class PackageAliasesTest {
    private val installed: (String) -> Boolean = { true }
    private val notInstalled: (String) -> Boolean = { false }

    @Test
    fun geminiChatReplyFromGoogleAppIsAttributedToGemini() {
        val pkg = PackageAliases.effectivePackage(GOOGLE_APP, "gemini_sync_chat_channel", "gemini-shortcut-c_1", installed)
        assertEquals(GEMINI_APP, pkg)
    }

    @Test
    fun geminiChannelWithoutShortcutIsAttributedToGemini() {
        assertEquals(GEMINI_APP, PackageAliases.effectivePackage(GOOGLE_APP, "GeminiChannel_45", null, installed))
    }

    @Test
    fun otherGoogleAppNotificationsStayWithGoogle() {
        assertEquals(GOOGLE_APP, PackageAliases.effectivePackage(GOOGLE_APP, "72", null, installed))
        assertEquals(GOOGLE_APP, PackageAliases.effectivePackage(GOOGLE_APP, null, null, installed))
    }

    @Test
    fun noAliasWhenGeminiIsNotInstalled() {
        assertEquals(GOOGLE_APP, PackageAliases.effectivePackage(GOOGLE_APP, "gemini_sync_chat_channel", null, notInstalled))
    }

    @Test
    fun geminiNamedChannelInAnotherAppIsUntouched() {
        assertEquals("com.example", PackageAliases.effectivePackage("com.example", "gemini", null, installed))
    }
}
