package io.github.dipu69_star.kairox.ui.support

/**
 * Kai — the support assistant behind "Need Help" (1.7.5).
 *
 * Two answer sources, one interface ([SupportAnswerSource]):
 *  1. This object: the prepared, on-device rule engine. Fixed topics
 *     with answers written from how KaiRox actually works — both
 *     troubleshooting and how-to topics (1.7.6: My List shelves,
 *     theme/photo/schedule/voting/requests/resume…), keyword routing
 *     for free text (English + Bangla), and the real device ACTION
 *     buttons. Always available, no network.
 *  2. A cloud AI brain (GeminiSupportBrain, data layer) for open-ended
 *     questions the prepared topics don't match — used only when the
 *     runtime config in appSettings/supportConfig enables it.
 *
 * Language: the bot serves every user in THEIR OWN language. Prepared
 * answers exist in English and Bangla (Bengali script); the answer
 * language follows the user — Bengali script in their message (or the
 * conversation's current language) selects Bangla, otherwise English.
 * The AI brain is instructed to reply in whatever language the user
 * wrote in, so any other language is covered there.
 *
 * Every prepared answer's facts were checked against the app: the
 * player's "Audio & Subtitles" dialog, Settings → Preferred Video
 * Quality / Preferred Subtitle Language, Google-only sign-in from the
 * Profile tab, the automatic in-app updater, and the Library shelves.
 */
enum class SupportAction {
    CLEAR_CACHE,
    CHECK_UPDATE,
    TEST_CONNECTION,
    REPORT_BROKEN_EPISODE,
    OPEN_SETTINGS,
    CONTACT_SUPPORT
}

fun SupportAction.label(): String = when (this) {
    SupportAction.CLEAR_CACHE -> "Clear app cache"
    SupportAction.CHECK_UPDATE -> "Check for updates"
    SupportAction.TEST_CONNECTION -> "Test connection"
    SupportAction.REPORT_BROKEN_EPISODE -> "Report a broken episode"
    SupportAction.OPEN_SETTINGS -> "Open app settings"
    SupportAction.CONTACT_SUPPORT -> "Contact support"
}

/** Languages the prepared engine carries. The AI brain covers any language. */
enum class SupportLang { EN, BN }

/** One conversation turn, handed to answer sources as context. */
data class SupportChatTurn(
    val sender: String,
    val text: String
)

/**
 * A source of free-text answers. Implementations return the answer
 * text, or null when they cannot answer (unmatched / unavailable /
 * failed) so the caller can fall through to the next source and
 * finally to the prepared fallback.
 */
interface SupportAnswerSource {
    suspend fun answer(
        question: String,
        history: List<SupportChatTurn>,
        lang: SupportLang
    ): String?
}

/** Detects Bangla from Bengali Unicode script (U+0980–U+09FF) in the text. */
fun detectSupportLang(text: String): SupportLang {
    return if (text.any { it in '\u0980'..'\u09FF' }) SupportLang.BN else SupportLang.EN
}

data class SupportTopic(
    val id: String,
    val chipLabel: String,
    val answerEn: String,
    val answerBn: String,
    val actions: List<SupportAction> = emptyList(),
    val keywords: List<String> = emptyList()
) {
    fun answer(lang: SupportLang): String = when (lang) {
        SupportLang.BN -> answerBn.ifBlank { answerEn }
        SupportLang.EN -> answerEn
    }
}

/** Fixed bot phrasing (greetings, results, prompts) in both languages. */
object SupportStrings {

    fun greeting(displayName: String?, lang: SupportLang): String = when (lang) {
        SupportLang.EN -> {
            val hello = if (!displayName.isNullOrBlank()) {
                "Hi ${displayName.trim()}!"
            } else {
                "Hi there!"
            }
            "$hello I'm Kai, the KaiRox assistant. Ask me anything about " +
                "the app — how a feature works, where a setting lives, or " +
                "fixing a problem — most things I can sort out right here, " +
                "no waiting for a human. Pick a topic below, or type your " +
                "question in your own words."
        }

        SupportLang.BN -> {
            val hello = if (!displayName.isNullOrBlank()) {
                "হ্যালো ${displayName.trim()}!"
            } else {
                "হ্যালো!"
            }
            "$hello আমি Kai, KaiRox-এর সহকারী। অ্যাপ নিয়ে যেকোনো প্রশ্ন " +
                "করুন — কোন ফিচার কীভাবে কাজ করে, কোন সেটিং কোথায় আছে, " +
                "অথবা কোনো সমস্যার সমাধান — বেশিরভাগই আমি এখানেই করে দিতে " +
                "পারি, মানুষের জন্য অপেক্ষা করতে হবে না। নিচে থেকে একটা " +
                "টপিক বেছে নিন, অথবা নিজের ভাষায় প্রশ্নটা লিখুন।"
        }
    }

    fun fallback(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Hmm, I didn't quite catch that. You can ask me anything " +
                "about using KaiRox — watching and downloads, My List, " +
                "community, themes and settings — or about a problem like " +
                "buffering or no sound. Tap one of the topics below, or " +
                "try a few words (for example \"how to add to my list\" " +
                "or \"video buffering\"). If I still can't help, tap " +
                "\"Contact support\" and our team will take over."

        SupportLang.BN ->
            "দুঃখিত, ঠিক বুঝতে পারলাম না। KaiRox ব্যবহার নিয়ে যেকোনো " +
                "প্রশ্ন করতে পারেন — দেখা আর ডাউনলোড, My List, কমিউনিটি, " +
                "থিম আর সেটিংস — অথবা বাফারিং বা শব্দ না থাকার মতো সমস্যা " +
                "নিয়েও। নিচের টপিকগুলোর একটা বেছে নিন, অথবা কয়েকটা শব্দে " +
                "আবার লিখুন (যেমন \"লিস্টে যোগ করব কীভাবে\" বা \"ভিডিও " +
                "বাফারিং\")। তবু সাহায্য করতে না পারলে \"Contact support\"-এ " +
                "চাপ দিন, আমাদের টিম দায়িত্ব নেবে।"
    }

    fun typing(lang: SupportLang): String = when (lang) {
        SupportLang.EN -> "Kai is typing…"
        SupportLang.BN -> "Kai লিখছে…"
    }

    fun feedbackQuestion(lang: SupportLang): String = when (lang) {
        SupportLang.EN -> "Did this solve it?"
        SupportLang.BN -> "এতে কি সমস্যার সমাধান হয়েছে?"
    }

    fun feedbackYes(lang: SupportLang): String = when (lang) {
        SupportLang.EN -> "Yes"
        SupportLang.BN -> "হ্যাঁ"
    }

    fun feedbackNo(lang: SupportLang): String = when (lang) {
        SupportLang.EN -> "No — contact support"
        SupportLang.BN -> "না — সাপোর্টে যোগাযোগ করুন"
    }

    fun solvedThanks(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Great — glad that helped! If anything else comes up, I'm here. " +
                "Enjoy watching!"

        SupportLang.BN ->
            "দারুণ — সাহায্য করতে পেরে খুশি হলাম! আর কিছু লাগলে আমি আছি। " +
                "ভালো করে দেখুন!"
    }

    fun notSolvedIntro(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Sorry that didn't fix it. Let's bring in a human — fill in " +
                "this short form and the support team (the admin and " +
                "moderators) will reply right here in the app. This " +
                "conversation is attached automatically."

        SupportLang.BN ->
            "দুঃখিত, এতে ঠিক হলো না। এবার একজন মানুষকে ডাকি — এই ছোট " +
                "ফর্মটা পূরণ করুন, সাপোর্ট টিম (অ্যাডমিন আর মডারেটররা) " +
                "অ্যাপের ভিতরেই উত্তর দেবে। এই কথোপকথনটা নিজে থেকেই সাথে " +
                "যুক্ত হয়ে যাবে।"
    }

    fun brokenEpisodeAsk(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Sure — which series and episode is broken? Type it below, " +
                "for example: \"Naruto, Season 1 Episode 5 — the video " +
                "never starts.\""

        SupportLang.BN ->
            "অবশ্যই — কোন সিরিজের কোন এপিসোডটা ভাঙা? নিচে লিখুন, যেমন: " +
                "\"Naruto, Season 1 Episode 5 — ভিডিও শুরুই হচ্ছে না।\""
    }

    fun brokenEpisodeFilled(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Thanks — I've filled in the broken-episode report for you. " +
                "Just check it and tap Send, and the team will get it " +
                "(with this conversation attached)."

        SupportLang.BN ->
            "ধন্যবাদ — ভাঙা এপিসোডের রিপোর্ট ফর্মটা আপনার জন্য পূরণ করে " +
                "দিয়েছি। একবার দেখে Send চাপলেই টিমের কাছে পৌঁছে যাবে " +
                "(এই কথোপকথনসহ)।"
    }

    fun cacheCleared(freedFormatted: String, lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Done — I cleared the app cache and freed $freedFormatted. " +
                "Your downloads, watchlist and settings were not touched. " +
                "Try the video again."

        SupportLang.BN ->
            "হয়ে গেছে — অ্যাপের ক্যাশ পরিষ্কার করে $freedFormatted জায়গা " +
                "খালি করেছি। আপনার ডাউনলোড, ওয়াচলিস্ট আর সেটিংসে হাত " +
                "দিইনি। ভিডিওটা আবার চালিয়ে দেখুন।"
    }

    fun cacheAlreadyClean(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Done — the cache was already clean, so there was nothing to " +
                "free. Try the video again; if it still fails, use " +
                "\"Contact support\" and the team will dig in."

        SupportLang.BN ->
            "হয়ে গেছে — ক্যাশ আগেই পরিষ্কার ছিল, খালি করার কিছু পাইনি। " +
                "ভিডিওটা আবার চালিয়ে দেখুন; তবু না হলে \"Contact support\" " +
                "ব্যবহার করুন, টিম খতিয়ে দেখবে।"
    }

    fun updateAvailable(versionName: String, lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Good news — KaiRox $versionName is available! I'm opening " +
                "the update prompt for you now; tap \"Update Now\" there " +
                "to download it inside the app."

        SupportLang.BN ->
            "ভালো খবর — KaiRox $versionName এসেছে! আপডেটের বার্তাটা এখনই " +
                "খুলে দিচ্ছি; ওখানে \"Update Now\" চাপলেই অ্যাপের ভিতরে " +
                "ডাউনলোড শুরু হবে।"
    }

    fun upToDate(versionName: String, lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "You're up to date — KaiRox $versionName is the latest version."

        SupportLang.BN ->
            "আপনি সর্বশেষ ভার্সনেই আছেন — KaiRox $versionName-ই এখনকার সর্বশেষ।"
    }

    fun updateCheckFailed(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "I couldn't reach the update server just now — that usually " +
                "means the connection dropped. KaiRox also checks " +
                "automatically every time it opens, so you'll still get " +
                "the prompt when a new version is out."

        SupportLang.BN ->
            "এই মুহূর্তে আপডেট সার্ভারে পৌঁছাতে পারলাম না — সাধারণত " +
                "সংযোগ বিচ্ছিন্ন হলেই এমন হয়। KaiRox প্রতিবার খোলার সময় " +
                "নিজে থেকেও খোঁজে, তাই নতুন ভার্সন এলে বার্তাটা আপনি " +
                "পেয়েই যাবেন।"
    }

    fun connectionPassed(ms: Long, lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Connection test passed — KaiRox reached the server in " +
                "$ms ms, so your internet is talking to us fine. If a " +
                "video still won't play, the problem is likely that " +
                "episode itself — try the \"Report a broken episode\" action."

        SupportLang.BN ->
            "সংযোগ টেস্ট পাস — KaiRox $ms মিলিসেকেন্ডে সার্ভারে পৌঁছেছে, " +
                "মানে আপনার ইন্টারনেট আমাদের সাথে ঠিকঠাক কথা বলছে। এরপরও " +
                "ভিডিও না চললে সমস্যাটা সম্ভবত ওই নির্দিষ্ট এপিসোডেই — " +
                "\"Report a broken episode\" ব্যবহার করে জানান।"
    }

    fun connectionFailed(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "The connection test failed — KaiRox could not reach the " +
                "server. Check that your Wi-Fi or mobile data is on, turn " +
                "off any VPN, and try again. If other apps also fail, the " +
                "network itself is down."

        SupportLang.BN ->
            "সংযোগ টেস্ট ব্যর্থ — KaiRox সার্ভারে পৌঁছাতে পারল না। Wi-Fi " +
                "বা মোবাইল ডেটা চালু আছে কিনা দেখুন, VPN থাকলে বন্ধ করুন, " +
                "তারপর আবার চেষ্টা করুন। অন্য অ্যাপগুলোও না চললে " +
                "নেটওয়ার্কটাই বন্ধ আছে।"
    }

    fun ticketCreated(lang: SupportLang): String = when (lang) {
        SupportLang.EN ->
            "Done — your message is with the support team. They usually " +
                "reply right here in the app: open \"My Tickets\" at the " +
                "top of this screen to see the conversation and answer back."

        SupportLang.BN ->
            "হয়ে গেছে — আপনার বার্তা সাপোর্ট টিমের কাছে গেছে। ওরা " +
                "সাধারণত এই অ্যাপের ভিতরেই উত্তর দেয়: এই স্ক্রিনের উপরে " +
                "\"My Tickets\"-এ গেলে কথোপকথনটা দেখতে আর উত্তর দিতে পারবেন।"
    }
}

object KaiSupportBot {

    const val BOT_NAME = "Kai"

    fun greeting(displayName: String?, lang: SupportLang): String =
        SupportStrings.greeting(displayName, lang)

    fun fallbackAnswer(lang: SupportLang): String = SupportStrings.fallback(lang)

    val topics: List<SupportTopic> = listOf(
        SupportTopic(
            id = "playback",
            chipLabel = "Video won't play",
            answerEn = "Let's get your video playing again. Try these in order:\n" +
                "1. Check your internet — a quick test is below.\n" +
                "2. Go back and open the episode again; if one episode is " +
                "stuck, try a different episode to see if it's just that one.\n" +
                "3. Clear the app cache (button below) — a corrupted cached " +
                "file is a common cause of black screens.\n" +
                "4. Close KaiRox fully and reopen it.\n" +
                "If a specific episode never starts, its link may be broken — " +
                "you can report it with the button below and the team will fix it.",
            answerBn = "চলুন, ভিডিওটা আবার চালু করি। একে একে এগুলো চেষ্টা করুন:\n" +
                "1. ইন্টারনেট সংযোগ ঠিক আছে কিনা দেখুন — নিচে টেস্ট করার বোতাম আছে।\n" +
                "2. ফিরে গিয়ে এপিসোডটা আবার খুলুন; একটা এপিসোড আটকে থাকলে অন্য " +
                "একটা এপিসোড চালিয়ে দেখুন, শুধু ওইটাতেই সমস্যা কিনা।\n" +
                "3. অ্যাপের ক্যাশ পরিষ্কার করুন (নিচের বোতাম) — নষ্ট হয়ে যাওয়া " +
                "ক্যাশ ফাইলের কারণে অনেক সময় কালো স্ক্রিন আসে।\n" +
                "4. KaiRox পুরোপুরি বন্ধ করে আবার খুলুন।\n" +
                "কোনো নির্দিষ্ট এপিসোড কিছুতেই না চললে ওটার লিংক ভাঙা হতে পারে — " +
                "নিচের বোতামে রিপোর্ট করলে টিম ঠিক করে দেবে।",
            actions = listOf(
                SupportAction.TEST_CONNECTION,
                SupportAction.CLEAR_CACHE,
                SupportAction.REPORT_BROKEN_EPISODE
            ),
            keywords = listOf(
                "play", "playing", "black screen", "buffer", "buffering",
                "won't load", "not loading", "load", "stuck", "error",
                "video not", "can't watch", "cannot watch", "cache",
                "চলছে না", "চলে না", "বাফার", "লোড", "ভিডিও আসছে না", "কালো স্ক্রিন"
            )
        ),
        SupportTopic(
            id = "slow",
            chipLabel = "Slow or stuttering video",
            answerEn = "For slow starts and stuttering:\n" +
                "1. KaiRox streams adaptively — playback starts at a lower " +
                "quality and improves as your connection allows, so the " +
                "first seconds can look soft on slow networks.\n" +
                "2. Set a fixed lower quality: Settings → Preferred Video " +
                "Quality → 720p or 480p. That stops most stuttering on " +
                "slower connections.\n" +
                "3. Clear the app cache (below) and close other heavy apps " +
                "before watching.\n" +
                "4. If every episode stutters on Wi-Fi too, run the " +
                "connection test from the \"Video won't play\" topic.",
            answerBn = "ধীরে চলা বা আটকে যাওয়ার জন্য:\n" +
                "1. KaiRox নিজে থেকে কোয়ালিটি ঠিক করে নেয় — ধীর নেটওয়ার্কে " +
                "শুরুতে কম কোয়ালিটিতে চলে, সংযোগ অনুযায়ী পরে ভালো হয়, তাই " +
                "প্রথম কয়েক সেকেন্ড একটু ঝাপসা লাগতে পারে।\n" +
                "2. নির্দিষ্ট কম কোয়ালিটি সেট করুন: Settings → Preferred Video " +
                "Quality → 720p বা 480p। ধীর সংযোগে বেশিরভাগ আটকানো এতে থেমে যায়।\n" +
                "3. অ্যাপের ক্যাশ পরিষ্কার করুন (নিচে) আর দেখার আগে অন্য ভারী " +
                "অ্যাপগুলো বন্ধ রাখুন।\n" +
                "4. Wi-Fi-তেও সব এপিসোড আটকালে \"Video won't play\" টপিক থেকে " +
                "সংযোগ টেস্ট করুন।",
            actions = listOf(SupportAction.OPEN_SETTINGS, SupportAction.CLEAR_CACHE),
            keywords = listOf(
                "slow", "stutter", "stuttering", "lag", "lagging", "freeze",
                "freezing", "choppy", "hang", "ধীর", "আটকে", "স্লো", "ঝাপসা"
            )
        ),
        SupportTopic(
            id = "audio",
            chipLabel = "No sound / wrong language",
            answerEn = "Audio language is chosen inside the player:\n" +
                "1. While the episode is playing, tap the \"Audio & " +
                "Subtitles\" button in the player controls.\n" +
                "2. Under \"Audio\", pick the track you want — for example " +
                "English or Hindi. KaiRox starts in English automatically " +
                "whenever an English track exists.\n" +
                "3. If there is no sound at all, check your phone's media " +
                "volume and try another episode.\n" +
                "Note: Hindi audio exists only for some series — if no Hindi " +
                "track is listed for an episode, that episode simply doesn't " +
                "have one yet.",
            answerBn = "শব্দের ভাষা প্লেয়ারের ভিতর থেকে বদলাতে হয়:\n" +
                "1. এপিসোড চলার সময় প্লেয়ারের কন্ট্রোলে \"Audio & Subtitles\" " +
                "বোতামে চাপ দিন।\n" +
                "2. \"Audio\"-র নিচে পছন্দের ট্র্যাক বেছে নিন — যেমন English বা " +
                "Hindi। English ট্র্যাক থাকলে KaiRox নিজে থেকেই English দিয়ে " +
                "শুরু করে।\n" +
                "3. একদম শব্দ না এলে ফোনের মিডিয়া ভলিউম দেখুন আর অন্য একটা " +
                "এপিসোড চালিয়ে দেখুন।\n" +
                "মনে রাখবেন: Hindi শব্দ সব সিরিজে নেই — কোনো এপিসোডে Hindi " +
                "ট্র্যাকের নাম না থাকলে ওই এপিসোডে Hindi এখনো যোগ হয়নি।",
            actions = emptyList(),
            keywords = listOf(
                "sound", "audio", "no sound", "language", "hindi", "english",
                "dub", "voice", "শব্দ", "হিন্দি", "ভাষা", "অডিও", "বাংলা"
            )
        ),
        SupportTopic(
            id = "subtitles",
            chipLabel = "Subtitles missing",
            answerEn = "To turn subtitles on:\n" +
                "1. While playing, tap the \"Audio & Subtitles\" button in " +
                "the player controls.\n" +
                "2. Under \"Subtitles\", choose a language instead of \"Off\".\n" +
                "3. To make a language the default for every episode, set " +
                "Settings → Preferred Subtitle Language.\n" +
                "Some episodes have no subtitle track at all — if the list " +
                "only shows \"Off\", that episode doesn't include subtitles yet.",
            answerBn = "সাবটাইটেল চালু করতে:\n" +
                "1. ভিডিও চলার সময় প্লেয়ারের কন্ট্রোলে \"Audio & Subtitles\" " +
                "বোতামে চাপ দিন।\n" +
                "2. \"Subtitles\"-এর নিচে \"Off\"-এর বদলে একটা ভাষা বেছে নিন।\n" +
                "3. সব এপিসোডের জন্য ডিফল্ট করতে Settings → Preferred Subtitle " +
                "Language সেট করুন।\n" +
                "কিছু এপিসোডে সাবটাইটেল ট্র্যাকই নেই — তালিকায় শুধু \"Off\" " +
                "থাকলে ওই এপিসোডে সাবটাইটেল এখনো যোগ হয়নি।",
            actions = listOf(SupportAction.OPEN_SETTINGS),
            keywords = listOf(
                "subtitle", "subtitles", "caption", "captions", "cc",
                "সাবটাইটেল", "সাব"
            )
        ),
        SupportTopic(
            id = "missing",
            chipLabel = "Episode or series missing",
            answerEn = "The KaiRox catalog is added gradually, series by " +
                "series, so a title or a season may not be there yet — try " +
                "the search (magnifier icon at the top of Home) to be sure.\n" +
                "If a series IS listed but an episode is missing, or an " +
                "episode's link is broken, tell us exactly which one with " +
                "the button below and the team will add or fix it.",
            answerBn = "KaiRox-এর ক্যাটালগ ধীরে ধীরে, সিরিজ ধরে ধরে যোগ করা হয় — " +
                "তাই কোনো টাইটেল বা সিজন এখনো নাও থাকতে পারে। নিশ্চিত হতে " +
                "Home-এর ওপরে থাকা সার্চ আইকনে চাপ দিয়ে খুঁজে দেখুন।\n" +
                "সিরিজটা তালিকায় আছে কিন্তু কোনো এপিসোড নেই, অথবা এপিসোডের " +
                "লিংক ভাঙা — নিচের বোতামে ঠিক কোনটা জানালে টিম যোগ করে বা ঠিক " +
                "করে দেবে।",
            actions = listOf(SupportAction.REPORT_BROKEN_EPISODE),
            keywords = listOf(
                "missing", "not found", "where is", "season", "episode not",
                "no episode", "add anime", "request", "নেই", "পর্ব", "পাইনি",
                "খুঁজে পাচ্ছি না"
            )
        ),
        SupportTopic(
            id = "signin",
            chipLabel = "Sign-in problems",
            answerEn = "KaiRox sign-in uses your Google account:\n" +
                "1. Open the Profile tab and tap \"Sign in with Google\".\n" +
                "2. You need an internet connection and Google Play " +
                "services on the phone — if the account picker never " +
                "appears, update Google Play services and try again.\n" +
                "3. If you cancelled the picker by mistake, just tap the " +
                "button again and choose your account.\n" +
                "Good news: signing in is optional. Guests can browse and " +
                "watch the full catalog — sign-in is only needed for " +
                "comments and syncing your library.",
            answerBn = "KaiRox-এ সাইন ইন হয় Google অ্যাকাউন্ট দিয়ে:\n" +
                "1. Profile ট্যাবে গিয়ে \"Sign in with Google\"-এ চাপ দিন।\n" +
                "2. ইন্টারনেট সংযোগ আর ফোনে Google Play services লাগবে — " +
                "অ্যাকাউন্ট বাছার অপশন না এলে Google Play services আপডেট করে " +
                "আবার চেষ্টা করুন।\n" +
                "3. ভুল করে বাতিল করে ফেললে আবার বোতামে চাপ দিয়ে অ্যাকাউন্ট " +
                "বেছে নিন।\n" +
                "ভালো খবর: সাইন ইন বাধ্যতামূলক নয়। অতিথি হিসেবেও পুরো " +
                "ক্যাটালগ দেখা যায় — সাইন ইন শুধু কমেন্ট আর লাইব্রেরি " +
                "সিঙ্কের জন্য লাগে।",
            actions = listOf(SupportAction.TEST_CONNECTION),
            keywords = listOf(
                "sign in", "signin", "login", "log in", "google", "account",
                "can't sign", "সাইন ইন", "লগইন", "অ্যাকাউন্ট", "গুগল"
            )
        ),
        SupportTopic(
            id = "update",
            chipLabel = "App updates",
            answerEn = "KaiRox checks for updates by itself every time the " +
                "app opens. When a new version is published, a prompt " +
                "appears with an \"Update Now\" button — the download " +
                "happens inside the app (fast and resumable), and Android " +
                "may ask once for permission to install updates.\n" +
                "Want to check right now? Use the button below.",
            answerBn = "KaiRox নিজে থেকেই প্রতিবার খোলার সময় আপডেট খোঁজে। নতুন " +
                "ভার্সন এলে \"Update Now\" বোতামসহ বার্তা আসে — ডাউনলোড " +
                "অ্যাপের ভিতরেই হয় (দ্রুত আর মাঝপথে থামলেও আবার শুরু করা " +
                "যায়), আর Android একবার ইনস্টলের অনুমতি চাইতে পারে।\n" +
                "এখনই দেখতে চাইলে নিচের বোতামটা ব্যবহার করুন।",
            actions = listOf(SupportAction.CHECK_UPDATE),
            keywords = listOf(
                "update", "new version", "latest version", "upgrade",
                "আপডেট", "নতুন ভার্সন"
            )
        ),
        SupportTopic(
            id = "comments",
            chipLabel = "Comments not posting",
            answerEn = "A few things can stop a comment:\n" +
                "1. Comments need sign-in — guests can read comments but " +
                "not post them. Sign in from the Profile tab.\n" +
                "2. Check your connection (test below) and try sending " +
                "again.\n" +
                "3. Accounts that break community rules can be blocked " +
                "from posting by the moderators.\n" +
                "If you're signed in and it still fails, contact support " +
                "and tell us which episode or post it was on.",
            answerBn = "কমেন্ট আটকে যাওয়ার কয়েকটা কারণ হতে পারে:\n" +
                "1. কমেন্ট করতে সাইন ইন লাগে — অতিথিরা কমেন্ট পড়তে পারে, " +
                "কিন্তু পোস্ট করতে পারে না। Profile ট্যাব থেকে সাইন ইন করুন।\n" +
                "2. সংযোগ ঠিক আছে কিনা দেখুন (নিচে টেস্ট) আর আবার পাঠানোর " +
                "চেষ্টা করুন।\n" +
                "3. কমিউনিটির নিয়ম ভাঙলে মডারেটররা অ্যাকাউন্টের পোস্ট করা " +
                "বন্ধ করে দিতে পারে।\n" +
                "সাইন ইন করার পরও না হলে সাপোর্টে জানান, কোন এপিসোড বা " +
                "পোস্টে সমস্যা হয়েছে সেটা লিখে দিন।",
            actions = listOf(SupportAction.TEST_CONNECTION, SupportAction.CONTACT_SUPPORT),
            keywords = listOf(
                "comment", "comments", "posting", "can't post", "reply",
                "কমেন্ট", "মন্তব্য"
            )
        ),
        SupportTopic(
            id = "library",
            chipLabel = "My List & library",
            answerEn = "Your personal lists live in the My List tab: " +
                "Watchlist, Favorites, Watch History and Continue Watching.\n" +
                "• Signed in: your lists sync with your account.\n" +
                "• The On Hold and Dropped shelves are stored on this " +
                "device only, so they don't follow you to another phone.\n" +
                "• Downloaded episodes are under Profile → Downloads and " +
                "play offline.\n" +
                "If an item disappeared, check you're signed in with the " +
                "same Google account you used before.",
            answerBn = "আপনার ব্যক্তিগত তালিকা My List ট্যাবে থাকে: Watchlist, " +
                "Favorites, Watch History আর Continue Watching।\n" +
                "• সাইন ইন থাকলে: তালিকাগুলো আপনার অ্যাকাউন্টের সাথে সিঙ্ক হয়।\n" +
                "• On Hold আর Dropped তালিকা শুধু এই ফোনেই থাকে, তাই অন্য " +
                "ফোনে ওগুলো যাবে না।\n" +
                "• ডাউনলোড করা এপিসোড Profile → Downloads-এ থাকে আর অফলাইনে চলে।\n" +
                "কিছু হারিয়ে গেলে দেখুন, আগের একই Google অ্যাকাউন্ট দিয়েই " +
                "সাইন ইন করেছেন কিনা।",
            actions = emptyList(),
            keywords = listOf(
                "my list", "watchlist", "library", "favorites", "favourites",
                "history", "continue watching", "saved", "download",
                "লিস্ট", "লাইব্রেরি", "ডাউনলোড"
            )
        ),
        SupportTopic(
            id = "report",
            chipLabel = "Report content",
            answerEn = "Spotted something wrong — a bad post, spam, or " +
                "content that shouldn't be in KaiRox? Send the details to " +
                "the support team with the button below: tell us the post " +
                "or episode name and what is wrong with it. The admin and " +
                "moderators review every report and can remove content " +
                "and block accounts.",
            answerBn = "কিছু ভুল দেখেছেন — খারাপ পোস্ট, স্প্যাম, অথবা KaiRox-এ " +
                "থাকা উচিত নয় এমন কিছু? নিচের বোতামে সাপোর্ট টিমকে জানান: " +
                "কোন পোস্ট বা এপিসোড আর সমস্যাটা কী, লিখে দিন। অ্যাডমিন আর " +
                "মডারেটররা প্রতিটি রিপোর্ট দেখে ব্যবস্থা নেয় — কনটেন্ট " +
                "সরানো বা অ্যাকাউন্ট ব্লক করাও তাদের হাতে।",
            actions = listOf(SupportAction.CONTACT_SUPPORT),
            keywords = listOf(
                "report", "inappropriate", "spam", "abuse", "wrong content",
                "রিপোর্ট", "অভিযোগ"
            )
        ),
        // --- How-to topics (1.7.6): Kai helps with using the app, not
        // only with problems. Keyword sets use distinctive phrases so
        // they out-score the troubleshooting topics on how-to wording.
        SupportTopic(
            id = "howto_mylist",
            chipLabel = "Add to My List",
            answerEn = "To add an anime to My List:\n" +
                "1. Open the anime's Details page (tap its poster).\n" +
                "2. Tap the \"My List\" button and pick a shelf: Watching, " +
                "Plan to Watch, Completed, On Hold or Dropped.\n" +
                "3. The same button moves it between shelves later, or " +
                "removes it.\n" +
                "Watching, Plan to Watch and Completed sync with your " +
                "account when you're signed in. On Hold and Dropped live " +
                "only on this device. All your shelves are in the My List tab.",
            answerBn = "My List-এ অ্যানিমে যোগ করতে:\n" +
                "1. অ্যানিমেটার Details পেজ খুলুন (পোস্টারে চাপ দিন)।\n" +
                "2. \"My List\" বোতামে চাপ দিয়ে একটা তালিকা বেছে নিন: " +
                "Watching, Plan to Watch, Completed, On Hold বা Dropped।\n" +
                "3. পরে একই বোতাম দিয়ে তালিকা বদলাতে বা সরিয়ে দিতে পারবেন।\n" +
                "সাইন ইন থাকলে Watching, Plan to Watch আর Completed আপনার " +
                "অ্যাকাউন্টের সাথে সিঙ্ক হয়। On Hold আর Dropped শুধু এই " +
                "ফোনেই থাকে। সব তালিকা My List ট্যাবে পাবেন।",
            actions = emptyList(),
            keywords = listOf(
                "add to my list", "add to list", "how to add", "add anime to",
                "move to watching", "shelf", "shelves", "on hold", "dropped",
                "plan to watch", "mark completed", "mark as completed",
                "লিস্টে যোগ", "তালিকায় যোগ", "ওয়াচলিস্টে"
            )
        ),
        SupportTopic(
            id = "howto_theme",
            chipLabel = "Theme & colours",
            answerEn = "To change how KaiRox looks:\n" +
                "1. Open the Profile tab (settings live there).\n" +
                "2. Theme: choose Dark, Light or System — Light is the " +
                "bright Classic Light look.\n" +
                "3. Accent colour: pick one of the preset colours, or tap " +
                "Custom to mix your own.\n" +
                "Changes apply instantly, everywhere in the app.",
            answerBn = "KaiRox-এর চেহারা বদলাতে:\n" +
                "1. Profile ট্যাব খুলুন (সেটিংস ওখানেই থাকে)।\n" +
                "2. Theme: Dark, Light বা System বেছে নিন — Light হলো " +
                "উজ্জ্বল Classic Light রূপ।\n" +
                "3. Accent colour: তৈরি রংগুলোর একটা বেছে নিন, অথবা Custom " +
                "চেপে নিজের রং বানান।\n" +
                "বদলটা সাথে সাথে পুরো অ্যাপে কার্যকর হয়ে যায়।",
            actions = listOf(SupportAction.OPEN_SETTINGS),
            keywords = listOf(
                "theme", "dark mode", "light mode", "dark theme",
                "light theme", "accent", "colour", "color", "change colour",
                "change color", "থিম", "ডার্ক মোড", "রং বদল", "কালার"
            )
        ),
        SupportTopic(
            id = "howto_photo",
            chipLabel = "Profile photo",
            answerEn = "To set your profile photo:\n" +
                "1. Sign in first (Profile tab → \"Sign in with Google\") — " +
                "a profile belongs to an account.\n" +
                "2. Open the Profile tab and tap Edit Profile.\n" +
                "3. Tap the photo area and pick a picture from your " +
                "gallery, then Save.\n" +
                "Your name and bio can be edited on the same screen.",
            answerBn = "প্রোফাইল ছবি দিতে:\n" +
                "1. আগে সাইন ইন করুন (Profile ট্যাব → \"Sign in with " +
                "Google\") — প্রোফাইল অ্যাকাউন্টের সাথে থাকে।\n" +
                "2. Profile ট্যাব খুলে Edit Profile-এ চাপ দিন।\n" +
                "3. ছবির জায়গায় চাপ দিয়ে গ্যালারি থেকে একটা ছবি বেছে " +
                "নিন, তারপর Save করুন।\n" +
                "নাম আর bio-ও একই স্ক্রিন থেকে বদলাতে পারবেন।",
            actions = emptyList(),
            keywords = listOf(
                "profile photo", "profile picture", "change photo",
                "set photo", "avatar", "photo upload", "প্রোফাইল ছবি",
                "ছবি বদল", "ফটো"
            )
        ),
        SupportTopic(
            id = "howto_schedule",
            chipLabel = "Airing schedule",
            answerEn = "The Schedule shows what airs when — open it from " +
                "the calendar icon in the Home top bar. It has two tabs:\n" +
                "• Live: the real-world airing schedule for today and " +
                "the next 6 days.\n" +
                "• Catalog: the weekly schedule of anime inside KaiRox — " +
                "pick a weekday to see which series air that day and at " +
                "what time.\n" +
                "Tap any entry to open that anime's Details page.",
            answerBn = "Schedule-এ দেখা যায় কোনটা কখন আসে — Home-এর উপরের " +
                "ক্যালেন্ডার আইকন থেকে খুলুন। দুটো ট্যাব আছে:\n" +
                "• Live: আজ আর পরের ৬ দিনের আসল সম্প্রচারের সময়সূচি।\n" +
                "• Catalog: KaiRox-এর ভিতরের অ্যানিমের সাপ্তাহিক সূচি — " +
                "সপ্তাহের দিন বেছে নিলে দেখবেন ওই দিন কোন সিরিজ, কখন আসে।\n" +
                "যেকোনো এন্ট্রিতে চাপ দিলে ওই অ্যানিমের Details পেজ খুলবে।",
            actions = emptyList(),
            keywords = listOf(
                "schedule", "airs", "airing", "which day", "what day",
                "release schedule", "weekly", "শিডিউল", "সময়সূচি",
                "কোন দিন", "কবে আসবে"
            )
        ),
        SupportTopic(
            id = "howto_vote",
            chipLabel = "Polls & voting",
            answerEn = "Voting lives in the Community tab (sign-in needed):\n" +
                "• Poll: open the post and tap an option to vote. Tap a " +
                "different option to change your vote; the bars show the " +
                "current percentages.\n" +
                "• Matchup: two anime head to head — tap the side you're " +
                "backing.\n" +
                "• Posts themselves take up/down votes with the arrows.\n" +
                "You can also build your own poll, matchup or tier list " +
                "when creating a post.",
            answerBn = "ভোট দেওয়ার জায়গা Community ট্যাব (সাইন ইন লাগবে):\n" +
                "• Poll: পোস্টটা খুলে একটা অপশনে চাপ দিলেই ভোট পড়বে। অন্য " +
                "অপশনে চাপ দিলে ভোট বদলে যাবে; বারগুলোতে বর্তমান শতাংশ " +
                "দেখা যায়।\n" +
                "• Matchup: দুটো অ্যানিমে মুখোমুখি — যেটাকে সমর্থন করেন " +
                "সেদিকে চাপ দিন।\n" +
                "• পোস্টেও তীর চিহ্ন দিয়ে আপ/ডাউন ভোট দেওয়া যায়।\n" +
                "নিজে পোস্ট বানানোর সময় নিজের poll, matchup বা tier list-ও " +
                "তৈরি করতে পারবেন।",
            actions = emptyList(),
            keywords = listOf(
                "vote", "voting", "poll", "matchup", "versus", "tier list",
                "ভোট", "পোল", "ভোট দেব"
            )
        ),
        SupportTopic(
            id = "howto_find_dub",
            chipLabel = "Hindi & English dubs",
            answerEn = "How to find a dub:\n" +
                "1. Open any anime's Details page — the \"Audio\" line " +
                "lists the languages its episodes carry, for example " +
                "\"English Dub · Hindi\".\n" +
                "2. English plays automatically whenever an English track " +
                "exists; to switch, use the \"Audio & Subtitles\" button " +
                "in the player while watching.\n" +
                "3. Hindi audio exists only on selected series for now — " +
                "if a title's Audio line doesn't mention Hindi, that " +
                "series doesn't have it yet. More are added over time.",
            answerBn = "ডাব খুঁজে পেতে:\n" +
                "1. যেকোনো অ্যানিমের Details পেজ খুলুন — \"Audio\" লাইনে " +
                "লেখা থাকে ওটার এপিসোডে কোন কোন ভাষা আছে, যেমন \"English " +
                "Dub · Hindi\"।\n" +
                "2. English ট্র্যাক থাকলে নিজে থেকেই English চলে; বদলাতে " +
                "দেখার সময় প্লেয়ারের \"Audio & Subtitles\" বোতাম ব্যবহার " +
                "করুন।\n" +
                "3. Hindi শব্দ আপাতত বেছে নেওয়া কিছু সিরিজেই আছে — কোনো " +
                "টাইটেলের Audio লাইনে Hindi না থাকলে ওই সিরিজে এখনো Hindi " +
                "আসেনি। সময়ের সাথে আরও যোগ হচ্ছে।",
            actions = emptyList(),
            keywords = listOf(
                "hindi anime", "hindi dub", "hindi dubbed", "english dub",
                "english dubbed", "dubbed anime", "dubbed", "find hindi",
                "hindi series", "has hindi", "which anime has hindi",
                "হিন্দি ডাব", "হিন্দি অ্যানিমে", "ডাব"
            )
        ),
        SupportTopic(
            id = "howto_request",
            chipLabel = "Request a series",
            answerEn = "Want a series that isn't in KaiRox yet? The " +
                "catalog grows series by series, and requests are how " +
                "the team picks what to add next:\n" +
                "1. Tap \"Contact support\" below.\n" +
                "2. Write the series name (and the season, if it's a " +
                "specific one) — that's your request ticket.\n" +
                "The team adds requests as sources allow. New arrivals " +
                "show up on Home and in Discover search.",
            answerBn = "KaiRox-এ নেই এমন সিরিজ চান? ক্যাটালগ সিরিজ ধরে ধরে " +
                "বাড়ে, আর অনুরোধ দেখেই টিম ঠিক করে এরপর কোনটা যোগ হবে:\n" +
                "1. নিচে \"Contact support\"-এ চাপ দিন।\n" +
                "2. সিরিজের নাম লিখুন (নির্দিষ্ট সিজন হলে সেটাও) — এটাই " +
                "আপনার অনুরোধের টিকিট।\n" +
                "সোর্স পাওয়া গেলে টিম অনুরোধ অনুযায়ী যোগ করে। নতুন " +
                "আসাগুলো Home আর Discover-এর সার্চে দেখা যাবে।",
            actions = listOf(SupportAction.CONTACT_SUPPORT),
            keywords = listOf(
                "request", "request anime", "request a series",
                "request series", "series request", "anime request",
                "please add", "add this anime", "want this anime",
                "অনুরোধ", "যোগ করুন", "এই অ্যানিমে চাই"
            )
        ),
        SupportTopic(
            id = "howto_resume",
            chipLabel = "Resume watching",
            answerEn = "KaiRox remembers where you stopped, automatically:\n" +
                "1. Look for the \"Continue Watching\" row on Home, or in " +
                "the My List tab.\n" +
                "2. Tap the episode there — it starts again from the " +
                "point you left off.\n" +
                "Reopening the episode from its Details page also " +
                "continues from the same point. Progress is saved while " +
                "you watch, so there's nothing to set up.",
            answerBn = "KaiRox নিজে থেকেই মনে রাখে কোথায় থেমেছিলেন:\n" +
                "1. Home-এ অথবা My List ট্যাবে \"Continue Watching\" সারিটা " +
                "খুঁজুন।\n" +
                "2. ওখানে এপিসোডটায় চাপ দিন — যেখানে ছেড়েছিলেন ঠিক " +
                "সেখান থেকেই আবার শুরু হবে।\n" +
                "Details পেজ থেকে এপিসোডটা আবার খুললেও একই জায়গা থেকে " +
                "চলবে। দেখার সময় অগ্রগতি নিজে থেকেই সেভ হয়, আলাদা কিছু " +
                "করতে হয় না।",
            actions = emptyList(),
            keywords = listOf(
                "resume", "continue watching", "where i left", "left off",
                "pick up", "রিজিউম", "থেকে দেখছিলাম", "আবার দেখব"
            )
        )
    )

    fun topicById(id: String?): SupportTopic? = topics.firstOrNull { it.id == id }

    /**
     * Routes free text to the closest topic by keyword hits (each topic
     * scores the number of its keywords found in the text; ties keep the
     * earlier topic). Returns null when nothing matches, so the caller
     * can try the AI brain and finally fall back gracefully.
     */
    fun route(text: String): SupportTopic? {
        val clean = text.lowercase().trim()
        if (clean.isBlank()) return null
        var best: SupportTopic? = null
        var bestScore = 0
        for (topic in topics) {
            val score = topic.keywords.count { keyword -> clean.contains(keyword) }
            if (score > bestScore) {
                bestScore = score
                best = topic
            }
        }
        return best
    }
}
