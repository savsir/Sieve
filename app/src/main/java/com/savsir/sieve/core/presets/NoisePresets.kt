package com.savsir.sieve.core.presets

import com.savsir.sieve.core.model.MatchMode
import com.savsir.sieve.core.model.Rule
import com.savsir.sieve.core.model.RuleAction
import com.savsir.sieve.core.model.RuleSource
import com.savsir.sieve.core.model.TextCondition
import com.savsir.sieve.core.model.TextField

/**
 * Noise rules ported from the DoNotNotify prebuilt rules (MIT, (c) 2025 Anuj,
 * https://github.com/anujja/DoNotNotify). DENYLIST rules become BLOCK; the single ALLOWLIST rule
 * (Mygate) is not ported. Patterns are copied verbatim. [TurkishNoisePresets] are Sieve's own.
 */
object NoisePresets {
    private fun regex(p: String) = TextCondition(MatchMode.REGEX, p)

    private fun contains(p: String) = TextCondition(MatchMode.CONTAINS, p)

    /**
     * A rule with one of [title] or [text] becomes a single search in that field, as the editor
     * shows it; one with both keeps the two separate conditions, since both must match.
     */
    private fun noise(pkg: String, app: String, n: Int, title: TextCondition?, text: TextCondition?) = Rule(
        id = 0,
        name = "$app noise",
        packages = setOf(pkg),
        title = title.takeIf { text != null },
        text = text.takeIf { title != null },
        anyText = when {
            title != null && text != null -> null
            title != null -> title.copy(fields = setOf(TextField.TITLE))
            else -> text?.copy(fields = setOf(TextField.TEXT))
        },
        action = RuleAction.BLOCK,
        source = RuleSource.PRESET,
        presetId = "noise.$pkg.$n",
    )

    private val ported: List<Rule> = listOf(
        noise("com.flipkart.android", "Flipkart", 1,
            null, regex("(?i).*(offer|discount|sale|deal|coupon|cashback|limited time|flash sale).*")),
        noise("com.amazon.mShop.android.shopping", "Amazon", 1,
            null, regex("(?i).*(deal|offer|discount|sale|coupon|cashback|today's deal|limited time).*")),
        noise("com.myntra.android", "Myntra", 1,
            null, regex("(?i).*(sale|flat [0-9]+%|deal|discount|offer|flash sale|coupon|limited).*")),
        noise("in.swiggy.android", "Swiggy", 1,
            null, regex("(?i).*(offer|discount|free delivery|cashback|use code|save).*")),
        noise("com.application.zomato", "Zomato", 1,
            null, regex("(?i).*(offer|discount|cashback|limited time|save|deal).*")),
        noise("com.instagram.android", "Instagram", 1,
            null, regex("(?i).*(story|posted|new post|reel|trending|recommended|we miss you|come back).*")),
        noise("com.facebook.katana", "Facebook", 1,
            null, regex("(?i).*(story|new post|suggested for you|people you may know|trending|live now).*")),
        noise("com.google.android.youtube", "YouTube", 1,
            null, regex("(?i).*(new video|trending|recommended|shorts you may like|live now).*")),
        noise("com.duolingo", "Duolingo", 1,
            null, regex("(?i).*(streak|practice now|keep your streak|come back|haven't practiced).*")),
        noise("com.netflix.mediaclient", "Netflix", 1,
            null, regex("(?i).*(new episode|just dropped|now streaming|watch now|premiere).*")),
        noise("com.amazon.avod.thirdpartyclient", "Prime Video", 1,
            null, regex("(?i).*(watch now|trending|new episode|stream now|just released).*")),
        noise("com.king.candycrushsaga", "Candy Crush", 1,
            null, regex("(?i).*(energy|lives are full|bonus|daily reward|challenge|event starting).*")),
        noise("com.truecaller", "Truecaller", 1,
            null, regex("(?i).*(promotion|upgrade|premium|offer|limited time|exclusive).*")),
        noise("com.twitter.android", "X (Twitter)", 1,
            null, regex("(?i).*(trending|new tweet|recommended for you|space starting|who to follow|for you).*")),
        noise("com.zhiliaoapp.musically", "TikTok", 1,
            null, regex("(?i).*(recommended|for you|new video|trending|live now|just posted).*")),
        noise("com.snapchat.android", "Snapchat", 1,
            null, regex("(?i).*(streak|snap|story|new story|they sent a snap|discover|memories).*")),
        noise("com.reddit.frontpage", "Reddit", 1,
            null, regex("(?i).*(new comment|new post|trending|recommended).*")),
        noise("com.pinterest", "Pinterest", 1,
            null, regex("(?i).*(recommended for you|new idea|trending|shop this|sale|coupon).*")),
        noise("com.spotify.music", "Spotify", 1,
            null, regex("(?i).*(new release|recommended playlist|your mix|podcast you may like|concert near you|new episode).*")),
        noise("com.ubercab.eats", "Uber Eats", 1,
            null, regex("(?i).*(offer|discount|free delivery|cashback|use code|save|deal).*")),
        noise("com.dd.doordash", "DoorDash", 1,
            null, regex("(?i).*(offer|discount|free delivery|cashback|use code|limited time|save).*")),
        noise("com.grubhub.android", "Grubhub", 1,
            null, regex("(?i).*(offer|discount|free delivery|coupon|cashback|save|deal).*")),
        noise("com.ebay.mobile", "eBay", 1,
            null, regex("(?i).*(sale|offer|auction ending|you were outbid|price drop|coupon|deal).*")),
        noise("com.alibaba.aliexpresshd", "AliExpress", 1,
            null, regex("(?i).*(sale|coupon|deal|flash sale|limited time|discount|price drop).*")),
        noise("com.etsy.android", "Etsy", 1,
            null, regex("(?i).*(sale|coupon|discount|deal|limited time|price drop).*")),
        noise("com.tinder", "Tinder", 1,
            null, regex("(?i).*(new match|someone likes you|you got a match|top picks).*")),
        noise("tv.twitch.android.app", "Twitch", 1,
            null, regex("(?i).*(live now|stream starting|recommended for you|new clip|go live|channel).*")),
        noise("com.disney.disneyplus", "Disney+", 1,
            null, regex("(?i).*(new episode|just added|premiere|watch now|season now streaming).*")),
        noise("com.hulu.plus", "Hulu", 1,
            null, regex("(?i).*(new episode|watch now|premiere|just dropped|recommended).*")),
        noise("com.linkedin.android", "LinkedIn", 1,
            null, regex("(?i).*(job recommended|people you may know|someone viewed your profile|we found a job|recommended for you).*")),
        noise("com.linkedin.android", "LinkedIn", 2,
            contains("Missed Notifications"), contains("See updates from LinkedIn that you may have missed")),
        noise("com.google.android.apps.nbu.paisa.user", "GPay", 1,
            contains("You earned a reward!"), contains("Tap to reveal")),
        noise("ru.ozon.app.android", "OZON", 1,
            regex("(?i).*(вам понравился заказ|вы выиграли морковки).*"), null),
    )

    val rules: List<Rule> = TurkishNoisePresets.rules + ported
}
