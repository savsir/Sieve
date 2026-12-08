package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.Level
import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.SMS_PACKAGE_TOKEN
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField

/**
 * Finance and security rules. Every text pattern is a REGEX written in folded form
 * (lowercase, ASCII-folded Turkish letters), because the matcher also tries the folded field.
 */
object FinancePresets {
    /** Verified on Google Play 2026-12-01. */
    val BANK_PACKAGES: Set<String> = setOf(
        "com.garanti.cepsubesi", // Garanti BBVA
        "com.ziraat.ziraatmobil", // Ziraat Bankasi
        "com.akbank.android.apps.akbank_direkt", // Akbank
        "com.ykb.android", // Yapi Kredi
        "com.pozitron.iscep", // Is Bankasi (IsCep)
        "com.vakifbank.mobile", // VakifBank
        "com.tmobtech.halkbank", // Halkbank
        "com.finansbank.mobile.cepsube", // QNB
        "com.denizbank.mobildeniz", // DenizBank
        "com.teb", // TEB
        "com.ingbanktr.ingmobil", // ING Turkiye
        "com.enparabank.retail", // Enpara
    )

    private val bankAndSms: Set<String> = BANK_PACKAGES + SMS_PACKAGE_TOKEN

    /** Searched in the text only, as these rules always were. */
    private fun regex(p: String) = TextCondition(MatchMode.REGEX, p, setOf(TextField.TEXT))

    private fun preset(
        presetId: String,
        name: String,
        packages: Set<String>,
        text: TextCondition?,
        requiresAmount: Boolean = false,
        requiresRedacted: Boolean = false,
        level: Level,
    ) = Rule(
        id = 0,
        name = name,
        packages = packages,
        anyText = text,
        requiresAmount = requiresAmount,
        requiresRedacted = requiresRedacted,
        action = RuleAction.PRIORITIZE,
        level = level,
        source = RuleSource.PRESET,
        presetId = presetId,
    )

    val rules: List<Rule> = listOf(
        preset(
            "fin.card_spend", "Card spending", bankAndSms,
            regex("(?=.*(kart|hesab|card|account|atm))(?=.*(harcama|alisveris|islem|odeme|cekil|cekim|provizyon|nakit avans|purchase|spent|transaction|charged|payment|withdraw))"),
            requiresAmount = true, level = Level.CRITICAL,
        ),
        preset(
            "fin.transfer", "Money transfer", bankAndSms,
            regex("(?=.*(hesab|account|iban))(?=.*(\\bhavale\\b|\\beft\\b|\\bfast\\b|transfer|para gonder|gelen para|virman|yatiril|yatan|received|sent you))"),
            requiresAmount = true, level = Level.CRITICAL,
        ),
        preset(
            "fin.otp", "One-time code", bankAndSms,
            regex("tek kullanimlik|dogrulama kodu|onay kodu|guvenlik kodu|giris kodu|sifre\\w*|parola\\w*|\\botp\\b|verification code|one.time"),
            level = Level.HIGH,
        ),
        preset(
            "fin.otp_redacted", "One-time code (hidden content)", bankAndSms,
            null,
            requiresRedacted = true, level = Level.HIGH,
        ),
        preset(
            "sec.password_changed", "Password changed", emptySet(),
            regex("(sifre|parola)\\w*.{0,30}(degistiril|guncellen|sifirlan)|password (was |has been )?(changed|reset)(?!\\s*code)"),
            level = Level.CRITICAL,
        ),
        preset(
            "sec.account_locked", "Account locked", emptySet(),
            regex("hesab\\w*.{0,30}(kilitlen|kilitle|bloke|askiya)|account (has been |was |is )?(locked|suspended)"),
            level = Level.CRITICAL,
        ),
        preset(
            "sec.new_login", "New sign-in", emptySet(),
            regex("yeni (bir )?cihaz\\w*\\s+(giris|oturum)|oturum acildi|giris yapildi|new (device|sign.in|login)"),
            level = Level.HIGH,
        ),
    )
}
