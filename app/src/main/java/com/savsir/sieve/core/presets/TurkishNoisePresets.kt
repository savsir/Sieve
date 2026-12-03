package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition

/**
 * Campaign rules for apps popular in Turkey. Patterns are written in folded form (see
 * [FinancePresets]).
 *
 * A notification is blocked only if its title or text has a campaign word and neither of them has a
 * "keep" word (order, delivery, bill, code...). When in doubt it is let through: a missed ad is
 * cheaper than a missed delivery. Conditions of a rule are ANDed, so each app gets two rules, one
 * for a campaign word in the text and one for the title.
 */
object TurkishNoisePresets {
    /**
     * The matcher tries a regex on the raw field and then on the folded one. On the raw field a
     * folded keep word would miss ("Sipariş" is not "siparis") and the notification would be
     * blocked, so this makes the pattern fail on any field that is not folded yet.
     */
    private const val FOLDED_ONLY = "(?s)^(?-i:(?!.*[\\p{Lu}\\p{M}çğıöşüâîû]))"

    private const val KEEP_COMMON =
        "dogrulama|onay kodu|guvenlik kodu|giris kodu|teslimat kodu|tek kullanimlik|sifre|parola|" +
            "odeme|fatura|\\biade|iptal|mesaj|yanit|cevap"

    private const val KEEP_ORDER =
        "$KEEP_COMMON|siparis(in|iniz)(i|in)?\\b|siparis (no|numara)|" +
            "siparis\\w*.{0,40}(alindi|onaylan|hazir|yola cik|teslim|ulas)|" +
            "kargoya|kargoda|kargon|kurye|teslim (ed|al)|teslimat(in|iniz|i)\\b|yola cik|\\byolda\\b"

    /** Saved searches, favorites and buyer messages are the point of the app. */
    private const val KEEP_LISTING =
        "$KEEP_COMMON|favori|\\baraman|kayitli arama|yeni ilan|teklif|soru"

    private const val KEEP_OPERATOR =
        "$KEEP_COMMON|kullanim|kalan|kota|bakiye|borc|taahhut|abonelig|ariza|kesinti|roaming|yurt ?disi|" +
            "tl yukle|numara tasi|paket\\w*.{0,40}(bit|dol|yenilen|sona er|tuken|tanimlan)|" +
            "hatt?in\\w*.{0,40}(kapa|kisit)"

    private const val AD_SHOP =
        "indirim|kampanya|firsat|kupon|hediye|bedava|cekilis|ucretsiz (kargo|teslimat)|kargo bedava|" +
            "\\d+ al \\d+ ode|puan kazan|kacirma|hemen kesfet|son saatler|" +
            "sepet\\w*.{0,30}(unut|bekliyor|kaldi)"

    private const val AD_FOOD = "$AD_SHOP|\\bjoker|aciktin(iz)? mi|acikmadin(iz)? mi|ne yesek"

    /** Narrow on purpose: "fırsat" and "indirim" alone are common in listings and buyer messages. */
    private const val AD_LISTING =
        "kampanya|cekilis|indirim (kodu|kuponu|firsat)|firsat\\w* (kacirma|kesfet)|" +
            "doping\\w*.{0,30}(indirim|firsat|avantaj|hediye)"

    private const val AD_OPERATOR =
        "indirim|kampanya|firsat|kupon|hediye|bedava|cekilis|salla kazan|(sana|size) ozel|kacirma|hemen kesfet"

    private fun ad(words: String, keep: String) =
        TextCondition(MatchMode.REGEX, "$FOLDED_ONLY(?!.*($keep)).*($words)")

    private fun notKept(keep: String) =
        TextCondition(MatchMode.REGEX, "$FOLDED_ONLY(?!.*($keep))")

    private fun campaign(pkg: String, app: String, words: String, keep: String): List<Rule> = listOf(
        rule(pkg, "$app noise", 1, title = notKept(keep), text = ad(words, keep)),
        rule(pkg, "$app noise (title)", 2, title = ad(words, keep), text = notKept(keep)),
    )

    private fun rule(pkg: String, name: String, n: Int, title: TextCondition, text: TextCondition) = Rule(
        id = 0,
        name = name,
        packages = setOf(pkg),
        title = title,
        text = text,
        action = RuleAction.BLOCK,
        source = RuleSource.PRESET,
        presetId = "noise.$pkg.$n",
    )

    /** Package names verified on Google Play 2026-12-03. */
    val rules: List<Rule> = listOf(
        campaign("trendyol.com", "Trendyol", AD_SHOP, KEEP_ORDER),
        campaign("com.trendyol.go", "Trendyol Go", AD_FOOD, KEEP_ORDER),
        campaign("com.pozitron.hepsiburada", "Hepsiburada", AD_SHOP, KEEP_ORDER),
        campaign("com.dmall.mfandroid", "n11", AD_SHOP, KEEP_ORDER),
        campaign("com.getir", "Getir", AD_FOOD, KEEP_ORDER),
        campaign("com.inovel.app.yemeksepeti", "Yemeksepeti", AD_FOOD, KEEP_ORDER),
        campaign("com.inomera.sm", "Migros", AD_FOOD, KEEP_ORDER),
        campaign("com.sahibinden", "sahibinden", AD_LISTING, KEEP_LISTING),
        campaign("com.ttech.android.onlineislem", "Turkcell", AD_OPERATOR, KEEP_OPERATOR),
        campaign("com.vodafone.selfservis", "Vodafone", AD_OPERATOR, KEEP_OPERATOR),
        campaign("com.tmob.AveaOIM", "Türk Telekom", AD_OPERATOR, KEEP_OPERATOR),
    ).flatten()
}
