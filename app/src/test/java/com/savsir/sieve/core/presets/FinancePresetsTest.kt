package com.savsir.sieve.core.presets

import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.engine.RuleEngine
import com.savsir.sieve.core.engine.ThrottleTracker
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.NotificationSnapshot
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FinancePresetsTest {
    private val engine = RuleEngine(ConditionMatcher(), ThrottleTracker { 0L })
    private val rules = FinancePresets.rules.mapIndexed { i, r -> r.copy(id = i + 1L) }

    private fun sms(text: String, pkg: String = "com.google.android.apps.messaging") = NotificationSnapshot(
        key = "k",
        packageName = pkg,
        appLabel = "Messages",
        title = "Bank",
        text = text,
        sender = null,
        postedAt = 0L,
        isSms = true,
        isRedacted = false,
    )

    private fun eval(n: NotificationSnapshot): Decision =
        engine.evaluate(n, rules, ZonedDateTime.now())

    private fun assertLevel(expected: Level, d: Decision) {
        assertTrue("expected Prioritize but was $d", d is Decision.Prioritize)
        assertEquals(expected, (d as Decision.Prioritize).level)
    }

    @Test
    fun cardSpendIsCritical() {
        assertLevel(Level.CRITICAL, eval(sms("KARTINIZDAN 1.250,00 TL HARCAMA YAPILMISTIR")))
    }

    @Test
    fun fastTransferIsCritical() {
        assertLevel(Level.CRITICAL, eval(sms("Hesabınıza 500 TL FAST ile para gönderildi")))
    }

    @Test
    fun verificationCodeIsHigh() {
        assertLevel(Level.HIGH, eval(sms("Doğrulama kodunuz: 482913")))
    }

    @Test
    fun campaignPasses() {
        assertTrue(eval(sms("Kampanya! %20 indirim")) is Decision.Pass)
    }

    @Test
    fun passwordChangedFromAnyPackageIsCritical() {
        val n = sms("Şifreniz değiştirildi", pkg = "com.example.mail").copy(isSms = false)
        assertLevel(Level.CRITICAL, eval(n))
    }

    @Test
    fun redactedFromBankPackageIsHigh() {
        val n = sms("", pkg = "com.garanti.cepsubesi").copy(isSms = false, isRedacted = true)
        assertLevel(Level.HIGH, eval(n))
    }

    private fun other(text: String, pkg: String) = sms(text, pkg).copy(isSms = false)

    @Test
    fun cardPaymentIsCritical() = assertLevel(Level.CRITICAL, eval(sms("Kartinizla 300 TL tutarinda odeme yapilmistir")))

    @Test
    fun atmWithdrawalIsCritical() = assertLevel(Level.CRITICAL, eval(sms("ATM'den 1.000 TL cekilmistir")))

    @Test
    fun depositIsCritical() = assertLevel(Level.CRITICAL, eval(sms("Hesabiniza 500 TL yatirilmistir")))

    @Test
    fun maskedCardTransactionIsCritical() =
        assertLevel(Level.CRITICAL, eval(sms("**1234 ile biten kartinizla 89,90 TL tutarinda islem yapildi")))

    @Test
    fun passwordChangedAsciiIsCritical() =
        assertLevel(Level.CRITICAL, eval(other("Sifreniz basariyla degistirilmistir", "com.example.mail")))

    @Test
    fun accountBlockedIsCritical() =
        assertLevel(Level.CRITICAL, eval(other("Hesabiniz gecici olarak bloke edildi", "com.example.app")))

    @Test
    fun promoWithoutAnchorPasses() = assertTrue(eval(sms("500 TL'ye varan indirim, hemen alisveris yap")) is Decision.Pass)

    @Test
    fun fastFoodPasses() = assertTrue(eval(sms("Fast food menusu 150 TL")) is Decision.Pass)

    @Test
    fun airportTransferPasses() = assertTrue(eval(sms("Havaalani transfer 450 TL")) is Decision.Pass)

    @Test
    fun oneTimePasswordIsHighNotCritical() = assertLevel(Level.HIGH, eval(sms("Tek kullanimlik parolaniz: 482913")))

    @Test
    fun passwordResetCodeIsHighNotCritical() = assertLevel(Level.HIGH, eval(sms("Sifre sifirlama kodunuz: 1234")))

    @Test
    fun newDevicePromoPasses() =
        assertTrue(eval(other("Yeni cihaz kampanyasi basladi", "com.example.shop")) is Decision.Pass)

    @Test
    fun resetCodeFromMailPasses() =
        assertTrue(eval(other("Your password reset code is 1234", "com.example.mail")) is Decision.Pass)
}
