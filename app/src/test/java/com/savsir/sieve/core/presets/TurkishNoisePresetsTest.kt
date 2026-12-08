package com.savsir.sieve.core.presets

import com.savsir.sieve.core.engine.ConditionMatcher
import com.savsir.sieve.core.engine.RuleEngine
import com.savsir.sieve.core.engine.ThrottleTracker
import com.savsir.sieve.core.model.Decision
import com.savsir.sieve.core.model.NotificationSnapshot
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TurkishNoisePresetsTest {
    private val matcher = ConditionMatcher()
    private val engine = RuleEngine(matcher, ThrottleTracker { 0L })
    private val rules = NoisePresets.rules.mapIndexed { i, r -> r.copy(id = i + 1L) }

    private fun eval(pkg: String, title: String, text: String): Decision = engine.evaluate(
        NotificationSnapshot(
            key = "k",
            packageName = pkg,
            appLabel = "App",
            title = title,
            text = text,
            sender = null,
            postedAt = 0L,
            isSms = false,
            isRedacted = false,
        ),
        rules,
        ZonedDateTime.now(),
    )

    private fun assertBlocked(pkg: String, title: String, text: String) =
        assertTrue("should block: $title / $text", eval(pkg, title, text) is Decision.Block)

    private fun assertPasses(pkg: String, title: String, text: String) =
        assertTrue("should pass: $title / $text", eval(pkg, title, text) is Decision.Pass)

    @Test
    fun patternsCompileAndIdsAreUnique() {
        for (r in TurkishNoisePresets.rules) {
            assertNull(matcher.regexError(r.anyText!!.pattern))
            assertNull(matcher.regexError(r.exclude!!.pattern))
        }
        assertEquals(rules.size, rules.map { it.presetId }.toSet().size)
    }

    @Test
    fun campaignsAreBlocked() {
        assertBlocked(TRENDYOL, "Trendyol", "Sepette %30 İNDİRİM seni bekliyor!")
        assertBlocked(TRENDYOL, "Süper Fırsatlar Başladı ❤️", "Tıkla, incele")
        assertBlocked(TRENDYOL, "KAMPANYA", "")
        assertBlocked(HEPSIBURADA, "Sepetini unutma", "Ürünler tükenmeden al")
        assertBlocked(N11, "n11", "Kuponların tanımlandı\nKaçırma!")
        assertBlocked(GETIR, "Acıktın mı?", "Canın ne çekiyorsa burada")
        assertBlocked(YEMEKSEPETI, "Yemeksepeti", "İlk siparişine özel 100 TL indirim")
        assertBlocked(MIGROS, "Migros", "Ücretsiz teslimat bugün seninle")
        assertBlocked(SAHIBINDEN, "sahibinden.com", "Doping paketlerinde büyük avantaj")
        assertBlocked(TURKCELL, "Salla Kazan", "Hediyen hazır, hemen salla")
        assertBlocked(VODAFONE, "Vodafone Yanımda", "Sana özel 5 GB hediye internet")
        assertBlocked(TURK_TELEKOM, "Türk Telekom", "Yılın son çekilişi başladı")
    }

    @Test
    fun orderUpdatesPassEvenWithCampaignWords() {
        assertPasses(TRENDYOL, "Siparişin kargoya verildi", "Bu arada fırsatlara göz at")
        assertPasses(TRENDYOL, "SİPARİŞİNİZ TESLİM EDİLDİ", "Değerlendir, kupon kazan")
        assertPasses(TRENDYOL, "Fırsat ürünün yola çıktı", "Takip et")
        assertPasses(HEPSIBURADA, "Hepsiburada", "İade tutarın hediye çeki olarak yüklendi")
        assertPasses(GETIR, "Kuryen yolda", "İndirimli ürünlerin birazdan kapında")
        assertPasses(YEMEKSEPETI, "Siparişiniz hazırlanıyor", "Kampanyalı menünüz 20 dakikada hazır")
        assertPasses(MIGROS, "Migros", "Doğrulama kodun: 1234. Fırsatlar seni bekliyor")
    }

    @Test
    fun listingAlertsAndMessagesPass() {
        assertPasses(SAHIBINDEN, "Ayşe Y.", "Merhaba, indirim olur mu?")
        assertPasses(SAHIBINDEN, "Aramanıza uygun yeni ilan", "FIRSAT! Kampanyalı satılık daire")
        assertPasses(SAHIBINDEN, "Favori ilanının fiyatı düştü", "Fırsatı kaçırma")
    }

    @Test
    fun operatorAccountNoticesPass() {
        assertPasses(TURKCELL, "Faturan hazır", "Son ödeme gününü kaçırma")
        assertPasses(VODAFONE, "Vodafone", "İnternet paketinizin %80'i doldu. Ek paket fırsatları için tıklayın")
        assertPasses(TURK_TELEKOM, "Kalan kullanımın", "Hediye internetinden 1 GB kaldı")
    }

    @Test
    fun otherAppsAreNotAffected() = assertPasses("com.example.app", "Kampanya", "Büyük indirim")

    private companion object {
        const val TRENDYOL = "trendyol.com"
        const val HEPSIBURADA = "com.pozitron.hepsiburada"
        const val N11 = "com.dmall.mfandroid"
        const val GETIR = "com.getir"
        const val YEMEKSEPETI = "com.inovel.app.yemeksepeti"
        const val MIGROS = "com.inomera.sm"
        const val SAHIBINDEN = "com.sahibinden"
        const val TURKCELL = "com.ttech.android.onlineislem"
        const val VODAFONE = "com.vodafone.selfservis"
        const val TURK_TELEKOM = "com.tmob.AveaOIM"
    }
}
