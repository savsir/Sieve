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
 * cheaper than a missed delivery. Each app has one rule: the campaign words are its search, in
 * the title or text, and the keep words its exclusion.
 */
object TurkishNoisePresets {
    /**
     * Used by the older two-rule form only (see [legacyRules]). There the keep words were a negative
     * lookahead inside the pattern, and the matcher also tries a regex on the raw field, where a
     * folded keep word misses ("Sipariş" is not "siparis"); this made the pattern fail on any field
     * that is not folded yet. An exclusion needs no such guard: it matches when either form does.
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

    /** One app's campaign words and the words that keep its notification. */
    internal class Campaign(val pkg: String, val app: String, val words: String, val keep: String)

    /** Package names verified on Google Play 2026-12-03. */
    internal val campaigns: List<Campaign> = listOf(
        Campaign("trendyol.com", "Trendyol", AD_SHOP, KEEP_ORDER),
        Campaign("com.trendyol.go", "Trendyol Go", AD_FOOD, KEEP_ORDER),
        Campaign("com.pozitron.hepsiburada", "Hepsiburada", AD_SHOP, KEEP_ORDER),
        Campaign("com.dmall.mfandroid", "n11", AD_SHOP, KEEP_ORDER),
        Campaign("com.getir", "Getir", AD_FOOD, KEEP_ORDER),
        Campaign("com.inovel.app.yemeksepeti", "Yemeksepeti", AD_FOOD, KEEP_ORDER),
        Campaign("com.inomera.sm", "Migros", AD_FOOD, KEEP_ORDER),
        Campaign("com.sahibinden", "sahibinden", AD_LISTING, KEEP_LISTING),
        Campaign("com.ttech.android.onlineislem", "Turkcell", AD_OPERATOR, KEEP_OPERATOR),
        Campaign("com.vodafone.selfservis", "Vodafone", AD_OPERATOR, KEEP_OPERATOR),
        Campaign("com.tmob.AveaOIM", "Türk Telekom", AD_OPERATOR, KEEP_OPERATOR),
    )

    /** `(?s)` lets `.{0,40}` in a pattern span the lines of a multi-line text. */
    private fun regex(p: String) = TextCondition(MatchMode.REGEX, "(?s)($p)")

    private fun preset(pkg: String, name: String, n: Int) = Rule(
        id = 0,
        name = name,
        packages = setOf(pkg),
        action = RuleAction.BLOCK,
        source = RuleSource.PRESET,
        presetId = "noise.$pkg.$n",
    )

    internal fun rule(c: Campaign): Rule = preset(c.pkg, "${c.app} noise", 1).copy(
        anyText = regex(c.words),
        exclude = regex(c.keep),
    )

    val rules: List<Rule> = campaigns.map(::rule)

    private fun ad(words: String, keep: String) =
        TextCondition(MatchMode.REGEX, "$FOLDED_ONLY(?!.*($keep)).*($words)")

    private fun notKept(keep: String) =
        TextCondition(MatchMode.REGEX, "$FOLDED_ONLY(?!.*($keep))")

    /**
     * The two rules each app had before the search box could look in both fields: one for a
     * campaign word in the text, one for the title. Kept to recognize unedited installed copies.
     */
    internal fun legacyRules(c: Campaign): Pair<Rule, Rule> = Pair(
        preset(c.pkg, "${c.app} noise", 1).copy(title = notKept(c.keep), text = ad(c.words, c.keep)),
        preset(c.pkg, "${c.app} noise (title)", 2).copy(title = ad(c.words, c.keep), text = notKept(c.keep)),
    )
}
