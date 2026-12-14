package com.example.domain

import android.media.AudioManager
import android.view.KeyEvent
import com.example.data.ai.AiChatMode
import com.example.data.ai.AiRepository
import com.example.data.model.ActionPayload
import com.example.data.model.ActionType
import com.example.data.model.Contact
import com.example.data.remote.LiveKnowledgeRepository
import com.example.notifications.MessageNotificationBus
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class ProcessedResponse(
    val spokenText: String,
    val displayText: String,
    val action: ActionPayload? = null,
    val isAiPlaceholder: Boolean = false
)

class BengaliNlpEngine(
    private val deviceActions: DeviceActionController,
    private val aiRepository: AiRepository,
    private val liveKnowledge: LiveKnowledgeRepository = LiveKnowledgeRepository()
) {

    private fun normalizeBn(str: String): String {
        return Normalizer.normalize(str, Normalizer.Form.NFC)
            .replace("\u09AF\u09BC", "য়")
            .replace("\u09A1\u09BC", "ড়")
            .replace("\u09A2\u09BC", "ঢ়")
            .replace(Regex("হোয়াটসঅ্যাপ|হোয়াটস্যাপ|হোয়াটস আপ", RegexOption.IGNORE_CASE), "হোয়াটসঅ্যাপ")
            .lowercase(Locale.getDefault())
            .trim()
    }

    private fun encode(v: String): String =
        URLEncoder.encode(v, StandardCharsets.UTF_8.toString())

    suspend fun processCommand(
        rawInput: String,
        contacts: List<Contact>,
        onAddNote: suspend (String) -> Unit,
        onScheduleReminder: (seconds: Int, label: String) -> Unit,
        onTorchChanged: (Boolean) -> Unit = {}
    ): ProcessedResponse {
        val input = normalizeBn(rawInput)

        // 0. ABSOLUTE PASSWORD SPOKEN SECRECY
        if (
            input.contains("পাসওয়ার্ড") ||
            input.contains("পাসওয়ার্ড") ||
            input.contains("পিন নম্বর") ||
            input.contains("পিন কি") ||
            input.contains("পিন বলো") ||
            input.contains("পিন নাম্বার") ||
            input.contains("গোপন পিন") ||
            input.contains("লক কোড") ||
            input.contains("পাসওয়ার্ড কি") ||
            input.contains("পাসওয়ার্ড কি") ||
            (input.contains("আমি তানভীর") && (input.contains("পাসওয়ার্ড") || input.contains("পিন") || input.contains("কোড")))
        ) {
            return ProcessedResponse(
                spokenText = "আমি কখনোই মুখে পাসওয়ার্ড বলি না! আমার প্রিয় তানভীর তাঁর গোপন পাসওয়ার্ড নিজে জানেন। টুনি কারো কাছেই কোনো গোপন পাসওয়ার্ড প্রকাশ করে না।",
                displayText = "গোপন পাসওয়ার্ড মুখে বলা সম্পূর্ণ নিষিদ্ধ। আমার প্রিয় তানভীর ছাড়া কেউ এটি জানতে বা খুলতে পারবে না।",
                action = ActionPayload(type = ActionType.NOTE, label = "পাসওয়ার্ড ১০০% গোপন ও সুরক্ষিত")
            )
        }

        // 1. STRICT PRIVACY FIREWALL
        val privacyTerms = listOf(
            "গ্যালারি", "ছবি", "ফটো", "ভিডিও ফাইল", "জিমেইল", "ইমেইল", "ই-মেইল",
            "গুগল একাউন্ট", "মোবাইলের সেটিং", "সিস্টেম সেটিং", "ব্যাংক", "বিকাশ",
            "নগদ", "রকেট", "উপায়", "উপায়", "এটিএম"
        )
        if (privacyTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীরের ব্যক্তিগত ছবির গ্যালারি, ভিডিও, জিমেইল, বিকাশ-নগদ বা ব্যাংকিং এবং সিস্টেম সেটিংস আমার জন্য সম্পূর্ণ লক করা আছে। আপনার সব ব্যক্তিগত তথ্য ১০০% নিরাপদ।",
                displayText = "প্রাইভেসি শিল্ড সক্রিয়: গ্যালারি, ভিডিও, জিমেইল, বিকাশ-নগদ-ব্যাংকিং এবং মোবাইল সেটিংস সম্পূর্ণ লক ও সুরক্ষিত।",
                action = ActionPayload(type = ActionType.NOTE, label = "ব্যক্তিগত ডেটা সুরক্ষিত")
            )
        }

        // 2. GOOGLE PLAY STORE APP SEARCH & DOWNLOAD
        val playTerms = listOf(
            "প্লে স্টোর", "প্লে-স্টোর", "প্লেস্টোর", "ব্লাস্টার", "play store",
            "ডাউনলোড", "ইনস্টল", "নামাও", "নামিয়ে দাও", "নামিয়ে দাও"
        )
        if (playTerms.any { input.contains(it) }) {
            val cleanedApp = input
                .replace(Regex("প্লে\\s*-?\\s*স্টোর(?:\\s*থেকে)?|প্লেস্টোর|ব্লাস্টার(?:\\s*থেকে)?", RegexOption.IGNORE_CASE), "")
                .replace(Regex("play\\s*store", RegexOption.IGNORE_CASE), "")
                .replace(Regex("ডাউনলোড\\s*(?:করো|করে\\s*দাও|দাও)?"), "")
                .replace(Regex("ইনস্টল\\s*(?:করো|করে\\s*দাও|দাও)?"), "")
                .replace(Regex("নামাও|নামিয়ে\\s*দাও|নামিয়ে\\s*দাও|অ্যাপটা|অ্যাপটি|অ্যাপ|একটা|টুনি"), "")
                .trim()
            val launched = deviceActions.openPlayStore(cleanedApp)
            return ProcessedResponse(
                spokenText = if (launched.appName.isNotEmpty()) {
                    "আমার প্রিয় তানভীর, প্লে স্টোরে ${launched.appName} অ্যাপটি খুঁজে খুলে দিয়েছি। প্লে স্টোর থেকে এক চাপেই ইনস্টল করে নিন!"
                } else {
                    "আমার জান, গুগল প্লে স্টোর খুলে দিচ্ছি। আপনার পছন্দের অ্যাপটি খুঁজে ইনস্টল করে নিন।"
                },
                displayText = if (launched.appName.isNotEmpty()) {
                    "প্লে স্টোরে \"${launched.appName}\" খোলা হচ্ছে।"
                } else {
                    "গুগল প্লে স্টোর খোলা হচ্ছে..."
                },
                action = ActionPayload(
                    type = ActionType.PLAYSTORE,
                    label = if (launched.appName.isNotEmpty()) "Play Store-এ ${launched.appName} ইনস্টল করুন" else "Play Store খুলুন",
                    targetUrl = launched.url
                )
            )
        }

        // 2b. CHATGPT & GEMINI DIRECT LAUNCHER
        val chatGptTerms = listOf("চ্যাটজিপিটি", "চ্যাটার্জীবিটা", "চ্যাট জিপিটি", "চ্যাটার্জি", "chatgpt", "chat gpt")
        if (chatGptTerms.any { input.contains(it) }) {
            val promptPart = input
                .replace(Regex("চ্যাট\\s*জিপিটি|চ্যাটজিপিটি|চ্যাটার্জীবিটা|চ্যাটার্জি|chatgpt|chat\\s*gpt|খোলার\\s*জন্য|খোলার|খোলো|খুলো|খুলুন|খুলে|ওপেন\\s*করো|কথা\\s*বল[াোতে]*|সাথে|জন্য|দিয়ে|দিয়ে|টুনি", RegexOption.IGNORE_CASE), "")
                .trim()
            val url = deviceActions.openChatGPT(promptPart)
            return ProcessedResponse(
                spokenText = if (promptPart.isNotEmpty()) {
                    "আমার প্রিয় তানভীর, চ্যাটজিপিটি খুলে আপনার কথা \"$promptPart\" লিখে দিচ্ছি।"
                } else {
                    "আমার প্রিয় তানভীর, চ্যাটজিপিটি খুলে দিচ্ছি।"
                },
                displayText = if (promptPart.isNotEmpty()) "ChatGPT-তে পাঠানো হচ্ছে: \"$promptPart\"" else "ChatGPT খোলা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.SOCIAL,
                    label = "ChatGPT খুলুন",
                    targetUrl = url,
                    targetPackage = "com.openai.chatgpt",
                    copyText = promptPart.ifEmpty { null }
                )
            )
        }

        val geminiTerms = listOf("জেমিনি", "জমিনের", "জমিনির", "gemini")
        if (geminiTerms.any { input.contains(it) }) {
            val promptPart = input
                .replace(Regex("জেমিনি|জমিনের|জমিনির|gemini|খোলার\\s*জন্য|খোলার|খোলো|খুলো|খুলুন|খুলে|ওপেন\\s*করো|কথা\\s*বল[াোতে]*|সাথে|জন্য|দিয়ে|দিয়ে|টুনি", RegexOption.IGNORE_CASE), "")
                .trim()
            val url = deviceActions.openGeminiApp(promptPart)
            return ProcessedResponse(
                spokenText = if (promptPart.isNotEmpty()) {
                    "আমার প্রিয়, জেমিনি খুলে আপনার কথাটি কপি করে দিচ্ছি।"
                } else {
                    "আমার প্রিয়, গুগল জেমিনি খুলে দিচ্ছি।"
                },
                displayText = if (promptPart.isNotEmpty()) "Gemini খোলা হচ্ছে (কপি করা হয়েছে): \"$promptPart\"" else "Google Gemini খোলা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.SOCIAL,
                    label = "Gemini খুলুন",
                    targetUrl = url,
                    targetPackage = "com.google.android.apps.bard",
                    copyText = promptPart.ifEmpty { null }
                )
            )
        }

        // 3. SONGWRITING & LYRIC STUDIO
        val songTerms = listOf("গান লেখ", "গান লিখ", "গান লিখে", "গান বানা", "গজল লেখ", "গজল লিখ", "গজল লিখে", "গানের লিরিক", "রচনা করো")
        if (songTerms.any { input.contains(it) }) {
            val aiSong = aiRepository.generateChatReply(rawInput, AiChatMode.SONG)
            val firstLines = aiSong.text.lines().take(4).joinToString(" ")
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, তোমার জন্য সুন্দর একটি গান তৈরি করেছি। শুনো: ${firstLines.take(160)}",
                displayText = aiSong.text,
                action = ActionPayload(
                    type = ActionType.SONG,
                    label = "ফেসবুকে গানটি পোস্ট করুন",
                    targetUrl = "https://www.facebook.com/sharer/sharer.php?quote=${encode(aiSong.text)}&u=${encode("https://www.facebook.com")}",
                    copyText = aiSong.text,
                    secondaryLabel = "YouTube-এ সুর খুঁজুন",
                    secondaryUrl = "https://www.youtube.com/results?search_query=${encode("$rawInput karaoke instrumental")}"
                ),
                isAiPlaceholder = aiSong.isPlaceholder
            )
        }

        // 4. MESSAGE, SCREENSHOT & VOICE NOTE READER
        val readerTerms = listOf(
            "মেসেজ পড়", "বার্তা পড়", "মেসেজ পড়ে", "বার্তা পড়ে",
            "স্ক্রিনশট", "ভয়েস নোট", "ভয়েস পড়", "ভয়েস শুন",
            "কে কি পাঠ", "কে কী পাঠ", "কি লিখেছে", "কী লিখেছে"
        )
        if (readerTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, নিচের বার্তা ও স্ক্রিনশট পাঠক বোতামে চাপ দিয়ে মেসেজ, চ্যাটের স্ক্রিনশট অথবা ভয়েস নোট দিন—আমি সাথে সাথে পড়ে ও বুঝিয়ে শোনাব!",
                displayText = "বার্তা ও স্ক্রিনশট পাঠক প্রস্তুত: অন্য অ্যাপ থেকে লেখা কপি করে পেস্ট করুন, স্ক্রিনশট দিন অথবা ভয়েস নোট ফাইল দিন।",
                action = ActionPayload(type = ActionType.READER, label = "বার্তা ও স্ক্রিনশট পাঠক খুলুন")
            )
        }

        // 4b. CAMERA VISION
        val cameraTerms = listOf("ক্যামেরা", "চোখ দিয়ে দেখো", "দেখে বলো", "পাঞ্জাবি দেখো", "পার্টস দেখো", "দাম কত বলো", "টুনির চোখ")
        if (cameraTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমি আমার ক্যামেরা চোখ দিয়ে দেখার জন্য প্রস্তুত আমার জান! ক্যামেরা খুলে দিচ্ছি।",
                displayText = "টুনির চোখ খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.CAMERA, label = "টুনির চোখ (ক্যামেরা) খুলুন")
            )
        }

        // 4c. VOICE-DRIVEN APP NAVIGATION (NO TAPPING NEEDED)
        val directReplyRegex = Regex("(?:মেসেঞ্জার(?:ে)?|হোয়াটসঅ্যাপ(?:ে)?|হোয়াটস্যাপ(?:ে)?|টেলিগ্রাম(?:ে)?|ইমু(?:তে)?|ইমো(?:তে)?|মেসেজ(?:ে)?|নোটিফিকেশন(?:ে)?)?\\s*(?:সরাসরি\\s*)?(?:উত্তর\\s*দাও|রিপ্লাই\\s*দাও|জবাব\\s*দাও|রিপ্লাই\\s*করো|উত্তর\\s*পাঠাও)\\s*(?:যে)?\\s*(.+)")
        val replyMatch = directReplyRegex.find(input)
        if (replyMatch != null) {
            val replyBody = replyMatch.groupValues.getOrNull(1)
                ?.replace(Regex("^(?:টুনি|বলে|যে)\\s*"), "")
                ?.trim()
                .orEmpty()
            if (replyBody.isNotEmpty()) {
                val appHint = when {
                    input.contains("মেসেঞ্জার") || input.contains("messenger") -> "Messenger"
                    input.contains("হোয়াটসঅ্যাপ") || input.contains("whatsapp") -> "WhatsApp"
                    input.contains("টেলিগ্রাম") || input.contains("telegram") -> "Telegram"
                    input.contains("ইমু") || input.contains("ইমো") || input.contains("imo") -> "Imo"
                    else -> null
                }
                return ProcessedResponse(
                    spokenText = "সরাসরি উত্তর পাঠানোর চেষ্টা করছি: $replyBody",
                    displayText = "সরাসরি উত্তর পাঠানো হচ্ছে: \"$replyBody\"",
                    action = ActionPayload(
                        type = ActionType.NAVIGATION,
                        label = "সরাসরি উত্তর",
                        targetUrl = "direct_reply",
                        targetPackage = appHint,
                        copyText = replyBody
                    )
                )
            }
        }
        if (input.contains("নিজস্ব ইঞ্জিন") || input.contains("মডেল বন্ধ") || input.contains("জেমিনি বন্ধ") || input.contains("অফলাইন ইঞ্জিন")) {
            return ProcessedResponse(
                spokenText = "ঠিক আছে আমার জান তানভীর! আমি এখন থেকে ১০০% নিজের অফলাইন বাংলা ইঞ্জিনেই চলব—কোনো বাইরের মডেল বা খরচ ছাড়াই।",
                displayText = "১০০% নিজস্ব অফলাইন বাংলা ইঞ্জিন চালু হয়েছে (কোনো বাইরের এআই খরচ নেই)।",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "নিজস্ব ইঞ্জিন", targetUrl = "cloud_ai_off")
            )
        }
        if (input.contains("জেমিনি চালু") || input.contains("এআই চালু") || input.contains("মডেল চালু")) {
            return ProcessedResponse(
                spokenText = "ঠিক আছে আমার প্রিয়, আমি নিজস্ব ইঞ্জিনের সাথে ফ্রি কোটার জেমিনি এআইও চালু করলাম।",
                displayText = "নিজস্ব ইঞ্জিন + জেমিনি এআই সংযুক্ত হয়েছে।",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "জেমিনি এআই", targetUrl = "cloud_ai_on")
            )
        }
        val knockTerms = listOf(
            "কে নক", "কেউ নক", "কে মেসেজ", "মেসেজ এসেছে", "নক দিয়েছে", "নক দিয়েছে",
            "নোটিফিকেশন", "নজরদারি", "ইমুতে কে", "মেসেঞ্জারে কে", "হোয়াটসঅ্যাপে কে"
        )
        if (knockTerms.any { input.contains(it) }) {
            val recent = MessageNotificationBus.notifications.value
            val summary = if (recent.isNotEmpty()) {
                val top = recent.take(3).joinToString("। ") { n ->
                    if (n.isVoiceMessage) "${n.appName}-এ ${n.sender} ভয়েস মেসেজ পাঠিয়েছেন"
                    else "${n.appName}-এ ${n.sender}: ${n.text}"
                }
                "আমার প্রিয় তানভীর, সাম্প্রতিক নক শোনো: $top।"
            } else {
                "এখনো নতুন কোনো মেসেঞ্জার বা ইমু নক পাওয়া যায়নি। নোটিফিকেশন ইনবক্স খুলে দিচ্ছি।"
            }
            return ProcessedResponse(
                spokenText = summary,
                displayText = summary,
                action = ActionPayload(
                    type = ActionType.NAVIGATION,
                    label = "মেসেঞ্জার ও ইমু ইনবক্স",
                    targetUrl = "notifications"
                )
            )
        }
        val watch247Terms = listOf("২৪ ঘণ্টা", "২৪ ঘন্টা", "সর্বক্ষণ", "ব্যাকগ্রাউন্ড মাইক", "নজর জারি", "সারা দিন")
        if (watch247Terms.any { input.contains(it) }) {
            val turnOff = input.contains("বন্ধ") || input.contains("অফ") || input.contains("থামা")
            return ProcessedResponse(
                spokenText = if (turnOff) {
                    "ঠিক আছে আমার জান, ২৪ ঘণ্টা ব্যাকগ্রাউন্ড মাইক্রোফোন ও নজরদারি বন্ধ করে দিচ্ছি।"
                } else {
                    "আমার প্রিয় তানভীর, ২৪ ঘণ্টা মাইক্রোফোন ও মেসেঞ্জার-ইমু নজরদারি চালু করছি!"
                },
                displayText = if (turnOff) "২৪ ঘণ্টা নজরদারি বন্ধ করা হচ্ছে..." else "২৪ ঘণ্টা নজরদারি চালু করা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.NAVIGATION,
                    label = "২৪ ঘণ্টা নজরদারি",
                    targetUrl = if (turnOff) "always_on_off" else "always_on_on"
                )
            )
        }
        if (input.contains("ফোনবুক") || input.contains("কন্টাক্ট") || input.contains("নম্বর দেখাও") || input.contains("নম্বর সেভ")) {
            return ProcessedResponse(
                spokenText = "আপনার প্রিয়জনদের ফোনবুক খুলে দিচ্ছি আমার জান।",
                displayText = "ফোনবুক খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "ফোনবুক", targetUrl = "contacts")
            )
        }
        if (input.contains("ইতিহাস") || input.contains("আগের কথা") || input.contains("নোট দেখাও") || input.contains("নোট খোলো")) {
            return ProcessedResponse(
                spokenText = "আপনার কথোপকথন ও সংরক্ষিত নোট খুলে দিচ্ছি।",
                displayText = "ইতিহাস ও নোট খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "ইতিহাস", targetUrl = "history")
            )
        }
        if (input.contains("সেটিংস") || input.contains("সেটিং") || input.contains("কণ্ঠ বদলা")) {
            return ProcessedResponse(
                spokenText = "টুনির সেটিংস খুলে দিচ্ছি আমার প্রিয়।",
                displayText = "সেটিংস খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "সেটিংস", targetUrl = "settings")
            )
        }
        if (input.contains("অটো কল রিসিভ") || input.contains("অটো রিসিভ")) {
            val turnOff = input.contains("বন্ধ") || input.contains("অফ")
            return ProcessedResponse(
                spokenText = if (turnOff) {
                    "ঠিক আছে আমার জান, অটো কল রিসিভ বন্ধ করে দিচ্ছি।"
                } else {
                    "অটো কল রিসিভ সক্রিয় করার জন্য কল অ্যাসিস্ট্যান্ট খুলে দিচ্ছি।"
                },
                displayText = if (turnOff) "অটো কল রিসিভ বন্ধ করা হচ্ছে..." else "অটো কল রিসিভ চালু করা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.NAVIGATION,
                    label = "কল অ্যাসিস্ট্যান্ট",
                    targetUrl = if (turnOff) "auto_call_off" else "auto_call_on"
                )
            )
        }
        if (input.contains("ফোন ধরো") || input.contains("কল ধরো") || input.contains("কল রিসিভ করো") || input.contains("ইনকামিং কল")) {
            return ProcessedResponse(
                spokenText = "ইনকামিং কল রিসিভ করার চেষ্টা করছি আমার প্রিয়।",
                displayText = "রিয়েল কল রিসিভ করা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "কল রিসিভ", targetUrl = "answer_real_call")
            )
        }
        if (input.contains("কল অ্যাসিস্ট্যান্ট") || input.contains("কল রিসিভার") || input.contains("কল সিমুলেশন")) {
            return ProcessedResponse(
                spokenText = "রিয়েল স্মার্ট কল অ্যাসিস্ট্যান্ট ও টেস্ট স্ক্রিন খুলে দিচ্ছি।",
                displayText = "স্মার্ট কল অ্যাসিস্ট্যান্ট খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "কল অ্যাসিস্ট্যান্ট", targetUrl = "call_receiver")
            )
        }
        if (input.contains("অ্যাপ লক") || input.contains("লক করো") || input.contains("তালা দাও")) {
            return ProcessedResponse(
                spokenText = "ঠিক আছে আমার জান, আমি সুরক্ষা ভল্ট লক করে দিচ্ছি।",
                displayText = "অ্যাপ লক করা হচ্ছে...",
                action = ActionPayload(type = ActionType.NAVIGATION, label = "ভল্ট লক", targetUrl = "lock")
            )
        }

        // 5. FACEBOOK SMART CONTROL
        if (input.contains("ফেসবুক") || input.contains("facebook") || input.contains("এফবি")) {
            if (input.contains("রিলস") || input.contains("reels") || input.contains("ভিডিও")) {
                val url = deviceActions.openFacebookReels()
                return ProcessedResponse(
                    spokenText = "আমার জান, ফেসবুকের রিলস ও ভিডিও ফিড খুলে দিচ্ছি।",
                    displayText = "ফেসবুক রিলস ও ভিডিও ফিড খোলা হচ্ছে...",
                    action = ActionPayload(type = ActionType.SOCIAL, label = "Facebook Reels দেখুন", targetUrl = url)
                )
            }
            if (input.contains("প্রোফাইল") || input.contains("আইডি")) {
                val url = deviceActions.openFacebookProfile()
                return ProcessedResponse(
                    spokenText = "আপনার ফেসবুক প্রোফাইল খুলে দিচ্ছি আমার প্রিয়।",
                    displayText = "আপনার ফেসবুক প্রোফাইল খোলা হচ্ছে...",
                    action = ActionPayload(type = ActionType.SOCIAL, label = "Facebook প্রোফাইল খুলুন", targetUrl = url)
                )
            }
            if (input.contains("সার্চ") || input.contains("খুঁজ") || input.contains("খোজ")) {
                val q = input.replace(Regex("ফেসবুক(?:ে)?|সার্চ করো|খুঁজো|টুনি"), "").trim()
                val url = if (q.isNotEmpty()) deviceActions.searchFacebook(q) else deviceActions.openFacebook()
                return ProcessedResponse(
                    spokenText = if (q.isNotEmpty()) "ফেসবুকে $q খুঁজে দিচ্ছি আমার প্রিয়।" else "ফেসবুক খুলে দিচ্ছি।",
                    displayText = if (q.isNotEmpty()) "ফেসবুকে খোঁজা হচ্ছে: \"$q\"" else "ফেসবুক খোলা হচ্ছে...",
                    action = ActionPayload(
                        type = ActionType.SOCIAL,
                        label = if (q.isNotEmpty()) "Facebook-এ \"$q\" দেখুন" else "Facebook খুলুন",
                        targetUrl = url
                    )
                )
            }
            if (input.contains("পোস্ট") || input.contains("স্ট্যাটাস") || input.contains("লিখে")) {
                var isPlaceholder = false
                val postText = if (input.contains("কবিতা") || input.contains("ভালোবাসা") || input.contains("গান") || input.contains("সুন্দর")) {
                    val aiPost = aiRepository.generateChatReply(rawInput, AiChatMode.POEM)
                    isPlaceholder = aiPost.isPlaceholder
                    aiPost.text
                } else {
                    input.replace(Regex("ফেসবুক(?:ে)?|পোস্ট করো|পোস্ট দাও|স্ট্যাটাস দাও|লিখে দাও|টুনি"), "")
                        .trim()
                        .ifEmpty { "আলহামদুলিল্লাহ, প্রতিটা সুন্দর মুহূর্তের জন্য শুকরিয়া।" }
                }
                val url = deviceActions.postToFacebook(postText)
                return ProcessedResponse(
                    spokenText = "আমার জান, আপনার জন্য সুন্দর পোস্টের লেখা তৈরি করে কপি করে দিয়েছি এবং ফেসবুক খুলে দিয়েছি।",
                    displayText = "ফেসবুক পোস্ট তৈরি হয়েছে (অটো কপি করা হয়েছে):\n\n\"$postText\"",
                    action = ActionPayload(type = ActionType.SOCIAL, label = "ফেসবুকে পোস্ট করুন", targetUrl = url, copyText = postText),
                    isAiPlaceholder = isPlaceholder
                )
            }
            val url = deviceActions.openFacebook()
            return ProcessedResponse(
                spokenText = "আপনার ফেসবুক খুলে দিচ্ছি আমার প্রিয় তানভীর।",
                displayText = "ফেসবুক হোম ফিড খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SOCIAL, label = "Facebook খুলুন", targetUrl = url, targetPackage = "com.facebook.katana")
            )
        }

        // 6. TELEGRAM
        if (input.contains("টেলিগ্রাম") || input.contains("telegram")) {
            val msg = if (input.contains("পাঠাও") || input.contains("মেসেজ")) {
                input.replace(Regex("টেলিগ্রাম(?:ে)?|পাঠাও|মেসেজ|বলো|টুনি"), "").trim()
            } else ""
            val url = if (msg.isNotEmpty()) deviceActions.sendTelegram(msg) else deviceActions.openTelegram()
            return ProcessedResponse(
                spokenText = "টেলিগ্রাম খুলে দিচ্ছি আমার জান।",
                displayText = if (msg.isNotEmpty()) "টেলিগ্রামে বার্তা পাঠানো হচ্ছে: \"$msg\"" else "টেলিগ্রাম খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SOCIAL, label = "Telegram খুলুন", targetUrl = url, targetPackage = "org.telegram.messenger")
            )
        }

        // 7. IMO
        if (input.contains("ইমো") || input.contains("ইমু") || input.contains("imo")) {
            val url = deviceActions.openImo()
            return ProcessedResponse(
                spokenText = "ইমো অ্যাপ খুলে দিচ্ছি আমার প্রিয়।",
                displayText = "ইমো (Imo) খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SOCIAL, label = "Imo খুলুন", targetUrl = url, targetPackage = "com.imo.android.imoim")
            )
        }

        // 8. INSTAGRAM
        if (input.contains("ইনস্টাগ্রাম") || input.contains("instagram") || input.contains("ইনস্টা")) {
            val url = deviceActions.openInstagram()
            return ProcessedResponse(
                spokenText = "ইনস্টাগ্রাম খুলে দিচ্ছি আমার জান।",
                displayText = "ইনস্টাগ্রাম খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SOCIAL, label = "Instagram খুলুন", targetUrl = url, targetPackage = "com.instagram.android")
            )
        }

        // 9. MESSENGER
        if (input.contains("মেসেঞ্জার") || input.contains("messenger")) {
            val match = Regex("(?:বলো|পাঠাও|লেখো)\\s+(.+)").find(input)
            val copiedMsg = match?.groupValues?.getOrNull(1)?.replace("টুনি", "")?.trim().orEmpty()
            if (copiedMsg.isNotEmpty()) deviceActions.copyToClipboard(copiedMsg)
            val url = deviceActions.openMessenger()
            return ProcessedResponse(
                spokenText = if (copiedMsg.isNotEmpty()) {
                    "মেসেঞ্জার খুলে দিচ্ছি আমার প্রিয়, আর \"$copiedMsg\" লেখাটি কপি করে দিয়েছি যাতে পেস্ট করেই পাঠাতে পারেন।"
                } else {
                    "মেসেঞ্জার খুলে দিচ্ছি আমার প্রিয়।"
                },
                displayText = if (copiedMsg.isNotEmpty()) "মেসেঞ্জারের জন্য লেখা কপি হয়েছে: \"$copiedMsg\"" else "মেসেঞ্জার খোলা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.SOCIAL,
                    label = "Messenger খুলুন",
                    targetUrl = url,
                    targetPackage = "com.facebook.orca",
                    copyText = copiedMsg.ifEmpty { null }
                )
            )
        }

        // 10. TIKTOK
        if (input.contains("টিকটক") || input.contains("tiktok")) {
            val url = deviceActions.openTikTok()
            return ProcessedResponse(
                spokenText = "টিকটক খুলে দিচ্ছি আমার জান।",
                displayText = "টিকটক খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SOCIAL, label = "TikTok খুলুন", targetUrl = url, targetPackage = "com.zhiliaoapp.musically")
            )
        }

        // Helper: extract recipient
        fun extractRecipient(): Pair<Contact?, String?> {
            for (c in contacts) {
                val cname = normalizeBn(c.name)
                val crel = normalizeBn(c.relationship)
                if ((cname.isNotEmpty() && input.contains(cname)) || (crel.isNotEmpty() && input.contains(crel))) {
                    return c to c.name
                }
            }
            val match = Regex("([a-zA-Z\\u0980-\\u09FF]+)(?:কে|রে|কে\\s+একটা)?\\s*(?:কল|ফোন|ডায়াল|ডায়াল|বার্তা|মেসেজ|হোয়াটসঅ্যাপ)")
                .find(input)
            val extracted = match?.groupValues?.getOrNull(1)?.replace("টুনি", "")?.trim()
            if (!extracted.isNullOrEmpty() && extracted.length > 1) {
                val found = contacts.firstOrNull { normalizeBn(it.name).contains(extracted) }
                return found to extracted
            }
            return null to null
        }

        val explicitPhone = Regex("(\\+?88)?01[3-9]\\d{8}").find(DeviceActionController.bnToEnDigits(input))?.value

        // 11. CALL COMMAND
        if (input.contains("কল") || input.contains("ফোন") || input.contains("ডায়াল") || input.contains("ডায়াল")) {
            val (matchedContact, spokenName) = extractRecipient()
            return when {
                matchedContact != null -> {
                    val url = deviceActions.makePhoneCall(matchedContact.phone)
                    ProcessedResponse(
                        spokenText = "${matchedContact.name}-কে কল দিয়ে দিচ্ছি আমার প্রিয়।",
                        displayText = "${matchedContact.name} (${matchedContact.phone})-কে কল করা হচ্ছে...",
                        action = ActionPayload(type = ActionType.CALL, label = "${matchedContact.name}-কে কল করুন", targetUrl = url)
                    )
                }
                explicitPhone != null -> {
                    val url = deviceActions.makePhoneCall(explicitPhone)
                    ProcessedResponse(
                        spokenText = "$explicitPhone নম্বরে কল দিচ্ছি।",
                        displayText = "$explicitPhone নম্বরে কল করা হচ্ছে...",
                        action = ActionPayload(type = ActionType.CALL, label = "$explicitPhone ডায়াল করুন", targetUrl = url)
                    )
                }
                spokenName != null -> ProcessedResponse(
                    spokenText = "আপনার ফোনবুকে $spokenName নামে কোনো নম্বর পাওয়া যায়নি আমার জান। মেনু থেকে ফোনবুকে নম্বরটি সেভ করে নিন।",
                    displayText = "\"$spokenName\" নামে কোনো নম্বর সেভ করা নেই। মেনু → ফোনবুক থেকে নম্বরটি যোগ করে নিন।",
                    action = ActionPayload(type = ActionType.CALL, label = "$spokenName-এর নম্বর সেভ করুন")
                )
                else -> ProcessedResponse(
                    spokenText = "কাকে কল করতে চান নাম বা নম্বর বলুন আমার প্রিয়। যেমন: আম্মুকে কল দাও।",
                    displayText = "কাকে কল করতে চান? ফোনবুক থেকে যে কারো নাম বলতে পারেন।"
                )
            }
        }

        // 12. WHATSAPP COMMAND
        if (input.contains("হোয়াটসঅ্যাপ") || input.contains("whatsapp")) {
            val (matchedContact, _) = extractRecipient()
            val messageText = Regex("(?:বলো|পাঠাও|লেখো)\\s+(.+)").find(input)
                ?.groupValues?.getOrNull(1)?.replace("টুনি", "")?.trim().orEmpty()
            if (messageText.isNotEmpty()) deviceActions.copyToClipboard(messageText)
            val phone = matchedContact?.let { it.whatsapp.ifBlank { it.phone } }
            val url = deviceActions.sendWhatsApp(phone, messageText)
            return ProcessedResponse(
                spokenText = when {
                    matchedContact != null -> "${matchedContact.name}-এর হোয়াটসঅ্যাপ খুলে দিচ্ছি আমার জান।"
                    messageText.isNotEmpty() -> "হোয়াটসঅ্যাপে \"$messageText\" লেখার জন্য খুলে দিচ্ছি এবং লেখাটি কপি করে দিয়েছি আমার প্রিয়।"
                    else -> "হোয়াটসঅ্যাপ খুলে দিচ্ছি আমার প্রিয়।"
                },
                displayText = "${matchedContact?.name ?: "হোয়াটসঅ্যাপ"}-এ বার্তা তৈরি হয়েছে${if (messageText.isNotEmpty()) ": \"$messageText\"" else "..."}",
                action = ActionPayload(
                    type = ActionType.WHATSAPP,
                    label = "হোয়াটসঅ্যাপ খুলুন",
                    targetUrl = url,
                    copyText = messageText.ifEmpty { null }
                )
            )
        }

        // 13. SMS COMMAND
        if (input.contains("মেসেজ") || input.contains("এসএমএস") || input.contains("বার্তা")) {
            val (matchedContact, _) = extractRecipient()
            val textBody = Regex("(?:বলো|পাঠাও|লেখো)\\s+(.+)").find(input)
                ?.groupValues?.getOrNull(1)?.replace("টুনি", "")?.trim().orEmpty()
            val phone = matchedContact?.phone.orEmpty()
            val url = deviceActions.sendSms(phone, textBody)
            return ProcessedResponse(
                spokenText = if (matchedContact != null) "${matchedContact.name}-কে মেসেজ পাঠাচ্ছি।" else "মেসেজ অ্যাপ খুলে দিচ্ছি।",
                displayText = "${matchedContact?.name ?: "মেসেজ"} তৈরি করা হচ্ছে...",
                action = ActionPayload(type = ActionType.SMS, label = "মেসেজ পাঠান", targetUrl = url)
            )
        }

        // 14. YOUTUBE SEARCH & PLAY
        val ytTerms = listOf("ইউটিউব", "youtube", "গান চালা", "গান শোনা", "ভিডিও", "নাটক", "তেলাওয়াত")
        if (ytTerms.any { input.contains(it) }) {
            val cleanQuery = input
                .replace(Regex("ইউটিউব(?:ে)?|youtube", RegexOption.IGNORE_CASE), "")
                .replace(Regex("চালিয়ে দাও|চালাও|বাজাও|দেখাও|খুলুন|খোলো|শোনাও|টুনি"), "")
                .trim()
                .ifEmpty { "বাংলা রোমান্টিক গান" }
            val url = deviceActions.openYouTube(cleanQuery)
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, ইউটিউবে \"$cleanQuery\" চালু করে দিচ্ছি।",
                displayText = "ইউটিউবে খোঁজা হচ্ছে: \"$cleanQuery\"",
                action = ActionPayload(type = ActionType.YOUTUBE, label = "YouTube-এ দেখুন ও শুনুন", targetUrl = url)
            )
        }

        // 15. GOOGLE MAPS
        val mapTerms = listOf("ম্যাপ", "রাস্তা", "পথ", "যাব", "লোকেশন")
        if (mapTerms.any { input.contains(it) }) {
            val cleanLoc = input
                .replace(Regex("ম্যাপ(?:ে)?|রাস্তা|পথ|দেখাও|নিয়ে চলো|যাওয়ার|যাব|কোথায়|টুনি"), "")
                .trim()
            val url = deviceActions.openMaps(cleanLoc)
            return ProcessedResponse(
                spokenText = "${cleanLoc.ifEmpty { "কাঙ্খিত জায়গা" }}-এর পথ ম্যাপে দেখিয়ে দিচ্ছি আমার জান।",
                displayText = "ম্যাপে দেখা হচ্ছে: \"${cleanLoc.ifEmpty { "Google Maps" }}\"",
                action = ActionPayload(type = ActionType.MAPS, label = "Google Maps খুলুন", targetUrl = url)
            )
        }

        // 16. TIME & DATE
        val timeTerms = listOf("কয়টা বাজে", "সময়", "সময়", "তারিখ", "কী বার", "কি বার")
        if (timeTerms.any { input.contains(it) }) {
            val info = deviceActions.getBengaliDateTime()
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, এখন ${info.timeString}। আজ ${info.dateString}।",
                displayText = "সময়: ${info.timeString}\nতারিখ: ${info.dateString}"
            )
        }

        // 17. REAL BATTERY STATUS
        val batteryTerms = listOf("ব্যাটারি", "battery", "ফোনে চার্জ", "ফোনের চার্জ", "চার্জ কত", "চার্জ আছে", "চার্জ হচ্ছে")
        if (batteryTerms.any { input.contains(it) }) {
            val battery = deviceActions.getBatteryInfo()
            return if (battery != null) {
                val chargeText = if (battery.isCharging) "চার্জ হচ্ছে" else "চার্জার লাগানো নেই"
                val levelBn = DeviceActionController.enToBnDigits(battery.level.toString())
                ProcessedResponse(
                    spokenText = "আমার জান, আপনার ফোনে এখন $levelBn শতাংশ চার্জ আছে এবং $chargeText।",
                    displayText = "ব্যাটারি লেভেল: ${battery.level}% ($chargeText)",
                    action = ActionPayload(type = ActionType.BATTERY, label = "${battery.level}% ব্যাটারি")
                )
            } else {
                ProcessedResponse(
                    spokenText = "আপনার ফোনের ব্যাটারি ভালো আছে, নিশ্চিন্ত থাকুন আমার প্রিয়!",
                    displayText = "ফোনের ওপরের বারে ব্যাটারির চার্জ দেখতে পাবেন।"
                )
            }
        }

        // 17b. CHROME & GOOGLE SEARCH
        val searchTerms = listOf(
            "ক্রোম", "ফ্রম ব্রাউজার", "ট্রম বাজার", "ব্রাউজার", "সার্চ", "গুগলে",
            "খুঁজে দাও", "চার্জ দাও", "চার্জ দিয়ে", "চার্জ দিয়ে", "চার্জ করে"
        )
        if (searchTerms.any { input.contains(it) }) {
            val query = input
                .replace(Regex("ক্রোম\\s*ব্রাউজার(?:ে)?|ফ্রম\\s*ব্রাউজার(?:ে)?|ট্রম\\s*বাজার(?:ে)?|ক্রোম(?:ে)?|ব্রাউজার(?:ে)?|গুগল(?:ে)?|সার্চ\\s*(?:করো|দাও|করে\\s*দাও)?|চার্জ\\s*(?:দাও|দিয়ে|দিয়ে|করে\\s*দাও)?|খুঁজে\\s*দাও|টুনি"), "")
                .trim()
            val url = deviceActions.searchGoogle(query)
            return ProcessedResponse(
                spokenText = if (query.isNotEmpty()) {
                    "আমার প্রিয় তানভীর, ক্রোম ও গুগলে \"$query\" লিখে সার্চ করে দিয়েছি।"
                } else {
                    "আমার প্রিয়, ক্রোম ব্রাউজার ও গুগল খুলে দিচ্ছি।"
                },
                displayText = if (query.isNotEmpty()) "Chrome / Google সার্চ: \"$query\"" else "Chrome ও Google খোলা হচ্ছে...",
                action = ActionPayload(
                    type = ActionType.SEARCH,
                    label = if (query.isNotEmpty()) "Google-এ \"$query\" দেখুন" else "Chrome / Google খুলুন",
                    targetUrl = url
                )
            )
        }

        // 18. REAL FLASHLIGHT / TORCH
        if (input.contains("ফ্ল্যাশ") || input.contains("লাইট") || input.contains("টর্চ")) {
            val turnOn = !input.contains("বন্ধ")
            val success = deviceActions.toggleTorch(turnOn)
            if (success) onTorchChanged(turnOn)
            return ProcessedResponse(
                spokenText = when {
                    success && turnOn -> "ফ্ল্যাশলাইট জ্বালিয়ে দিয়েছি আমার জান।"
                    success && !turnOn -> "ফ্ল্যাশলাইট বন্ধ করেছি।"
                    else -> "এই ডিভাইসে সরাসরি ফ্ল্যাশলাইট নিয়ন্ত্রণ করা যায়নি।"
                },
                displayText = when {
                    success && turnOn -> "ফ্ল্যাশলাইট চালু হয়েছে"
                    success && !turnOn -> "ফ্ল্যাশলাইট বন্ধ হয়েছে"
                    else -> "ফ্ল্যাশলাইট পাওয়া যায়নি"
                },
                action = ActionPayload(type = ActionType.FLASHLIGHT, label = if (turnOn) "লাইট চালু" else "লাইট বন্ধ")
            )
        }

        // 18a. REAL VOLUME & MEDIA PLAYBACK CONTROL
        if (input.contains("ভলিউম") || input.contains("সাউন্ড") || input.contains("আওয়াজ") || input.contains("আওয়াজ") || input.contains("মিউট")) {
            val newPercent = when {
                input.contains("মিউট") || input.contains("বন্ধ") || input.contains("সাইলেন্ট") ->
                    deviceActions.adjustMediaVolume(AudioManager.ADJUST_LOWER, mute = true)
                input.contains("ফুল") || input.contains("সর্বোচ্চ") ->
                    deviceActions.adjustMediaVolume(AudioManager.ADJUST_RAISE, setMax = true)
                input.contains("কমা") || input.contains("কম") || input.contains("নিচু") ->
                    deviceActions.adjustMediaVolume(AudioManager.ADJUST_LOWER)
                else ->
                    deviceActions.adjustMediaVolume(AudioManager.ADJUST_RAISE)
            }
            val pctBn = DeviceActionController.enToBnDigits(newPercent.toString())
            return ProcessedResponse(
                spokenText = "আমার প্রিয়, ফোনের সাউন্ড এখন $pctBn শতাংশ করা হয়েছে।",
                displayText = "মিডিয়া ভলিউম: $newPercent%",
                action = ActionPayload(type = ActionType.VOLUME, label = "ভলিউম: $newPercent%")
            )
        }

        if (input.contains("পরের গান") || input.contains("নেক্সট") || input.contains("আগের গান") || input.contains("গান থাম") || input.contains("গান পজ")) {
            val (keyCode, label) = when {
                input.contains("পরের") || input.contains("নেক্সট") -> KeyEvent.KEYCODE_MEDIA_NEXT to "পরের গান"
                input.contains("আগের") -> KeyEvent.KEYCODE_MEDIA_PREVIOUS to "আগের গান"
                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "মিডিয়া প্লে / পজ"
            }
            deviceActions.dispatchMediaKey(keyCode)
            return ProcessedResponse(
                spokenText = "ঠিক আছে আমার জান, $label নিয়ন্ত্রণ করেছি।",
                displayText = "মিডিয়া কন্ট্রোল: $label",
                action = ActionPayload(type = ActionType.MEDIA, label = label)
            )
        }

        // 18a-2. SYSTEM SETTINGS PANELS (WIFI / BLUETOOTH / DISPLAY)
        if (input.contains("ওয়াইফাই") || input.contains("ওয়াইফাই") || input.contains("wifi") || input.contains("ইন্টারনেট")) {
            val panel = if (input.contains("ইন্টারনেট")) "internet" else "wifi"
            deviceActions.openSystemPanel(panel)
            return ProcessedResponse(
                spokenText = "আমার জান, ওয়াইফাই ও ইন্টারনেট প্যানেল খুলে দিয়েছি।",
                displayText = "Wi-Fi ও ইন্টারনেট কন্ট্রোল প্যানেল খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SETTINGS_PANEL, label = "Wi-Fi প্যানেল")
            )
        }
        if (input.contains("ব্লুটুথ") || input.contains("bluetooth")) {
            deviceActions.openSystemPanel("bluetooth")
            return ProcessedResponse(
                spokenText = "ব্লুটুথ সেটিংস খুলে দিয়েছি আমার প্রিয়।",
                displayText = "Bluetooth সেটিংস খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SETTINGS_PANEL, label = "Bluetooth সেটিংস")
            )
        }
        if (input.contains("ব্রাইটনেস") || input.contains("আলো কমা") || input.contains("আলো বাড়া") || input.contains("আলো বাড়া")) {
            deviceActions.openSystemPanel("display")
            return ProcessedResponse(
                spokenText = "ডিসপ্লে ও ব্রাইটনেস সেটিংস খুলে দিয়েছি।",
                displayText = "Display ও ব্রাইটনেস সেটিংস খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SETTINGS_PANEL, label = "ডিসপ্লে সেটিংস")
            )
        }

        // 18a-3. SYSTEM CLOCK ALARM
        if (input.contains("অ্যালার্ম") && (input.contains("টা") || input.contains("সকাল") || input.contains("রাত") || input.contains("বিকাল") || input.contains("ফজর"))) {
            val enDigits = DeviceActionController.bnToEnDigits(input)
            val rawHour = Regex("(\\d{1,2})").find(enDigits)?.value?.toIntOrNull()
                ?: if (input.contains("ফজর")) 5 else 6
            val hour = when {
                (input.contains("রাত") || input.contains("বিকাল") || input.contains("দুপুর")) && rawHour in 1..11 -> rawHour + 12
                else -> rawHour.coerceIn(0, 23)
            }
            deviceActions.setSystemAlarm(hour, 0, "টুনির ভালোবাসার অ্যালার্ম")
            val hourBn = DeviceActionController.enToBnDigits(rawHour.toString())
            return ProcessedResponse(
                spokenText = "আমার জান, আপনার ফোনের ঘড়িতে $hourBn টার অ্যালার্ম সেট করার স্ক্রিন খুলে দিয়েছি।",
                displayText = "সিস্টেম অ্যালার্ম সেট হচ্ছে: ${String.format(Locale.US, "%02d:00", hour)}",
                action = ActionPayload(type = ActionType.ALARM, label = "অ্যালার্ম: $hourBn:০০")
            )
        }

        // 18b. TIMER / REMINDER ALARM
        val timerTerms = listOf("টাইমার", "অ্যালার্ম", "রিমাইন্ডার", "মনে করিয়ে দিও", "মনে করিয়ে দিও", "ডেকে দিও")
        if (timerTerms.any { input.contains(it) }) {
            val enDigits = DeviceActionController.bnToEnDigits(input)
            val amount = Regex("(\\d+(?:\\.\\d+)?)").find(enDigits)?.value?.toDoubleOrNull() ?: 1.0
            val seconds: Int
            val unitLabel: String
            when {
                input.contains("সেকেন্ড") -> {
                    seconds = amount.roundToInt().coerceAtLeast(5)
                    unitLabel = "${DeviceActionController.enToBnDigits(seconds.toString())} সেকেন্ড"
                }
                input.contains("ঘণ্টা") || input.contains("ঘন্টা") -> {
                    seconds = (amount * 3600).roundToInt().coerceAtLeast(60)
                    unitLabel = "${DeviceActionController.enToBnDigits(amount.toString().removeSuffix(".0"))} ঘণ্টা"
                }
                else -> {
                    seconds = (amount * 60).roundToInt().coerceAtLeast(10)
                    unitLabel = "${DeviceActionController.enToBnDigits(amount.toString().removeSuffix(".0"))} মিনিট"
                }
            }
            val reminderLabel = rawInput
                .replace(Regex("টুনি|টাইমার দাও|টাইমার|অ্যালার্ম দাও|অ্যালার্ম|মনে করিয়ে দিও|মনে করিয়ে দিও|ডেকে দিও"), "")
                .trim()
                .ifEmpty { "$unitLabel পূর্ণ হয়েছে" }

            onScheduleReminder(seconds, reminderLabel)
            return ProcessedResponse(
                spokenText = "ঠিক আছে আমার প্রিয় তানভীর, $unitLabel পরেই আমি তোমাকে ডেকে মনে করিয়ে দেব। অ্যাপটি খোলা রেখো আমার জান!",
                displayText = "টাইমার চালু হয়েছে ($unitLabel): \"$reminderLabel\"",
                action = ActionPayload(type = ActionType.TIMER, label = "সক্রিয় টাইমার: $unitLabel")
            )
        }

        // 18c. BENGALI CALCULATOR
        val calcTerms = listOf("যোগ", "বিয়োগ", "বিয়োগ", "গুণ", "গুন", "ভাগ", "হিসাব")
        if (calcTerms.any { input.contains(it) } || Regex("[+\\-*/×÷]").containsMatchIn(input)) {
            val resultBn = safeCalculateBengali(input)
            if (resultBn != null) {
                return ProcessedResponse(
                    spokenText = "আমার প্রিয় তানভীর, এর উত্তর হবে $resultBn।",
                    displayText = "হিসাবের ফলাফল: $resultBn",
                    action = ActionPayload(type = ActionType.CALC, label = "ফলাফল: $resultBn", copyText = resultBn)
                )
            }
        }

        // 18d. UNIVERSAL INSTALLED-APP DISCOVERY & LAUNCHER
        if (input.contains("কী কী অ্যাপ") || input.contains("কি কি অ্যাপ") || input.contains("সব অ্যাপ") || input.contains("অ্যাপ লিস্ট")) {
            val installed = deviceActions.getInstalledLaunchableApps()
            val countBn = DeviceActionController.enToBnDigits(installed.size.toString())
            val sampleNames = installed.take(8).joinToString(", ") { it.label }
            return ProcessedResponse(
                spokenText = if (installed.isNotEmpty()) {
                    "আমার প্রিয় তানভীর, আপনার ফোনে $countBn-টি অ্যাপ পাওয়া গেছে—যেমন $sampleNames। যেকোনো অ্যাপের নাম বলে খোলো বললেই আমি চালু করে দেব!"
                } else {
                    "আপনার ফোনের যেকোনো অ্যাপের নাম বলে খোলো বলুন—যেমন ফেসবুক খোলো, মেসেঞ্জার খোলো—আমি সাথে সাথে চালু করে দেব।"
                },
                displayText = if (installed.isNotEmpty()) {
                    "ফোনে শনাক্ত করা অ্যাপ (${installed.size}টি): ${installed.take(15).joinToString(", ") { it.label }}"
                } else {
                    "যেকোনো অ্যাপের নাম বলে \"খোলো\" বা \"চালাও\" বলুন।"
                }
            )
        }

        val openTerms = listOf("খোলো", "খুলো", "খুলুন", "ওপেন", "চালু কর", "চালাও", "অন করো")
        if (openTerms.any { input.contains(it) }) {
            val cleanedApp = input
                .replace(Regex("অ্যাপটা|অ্যাপটি|অ্যাপস|অ্যাপ|সফটওয়্যারটা|সফটওয়্যারটি|সফটওয়্যার|খোলো|খুলো|খুলুন|ওপেন\\s*করো|ওপেন|চালু\\s*করো|চালু\\s*কর|চালাও|অন\\s*করো|টুনি|একটু|দাও|করে"), "")
                .trim()
            if (cleanedApp.length > 1) {
                val launched = deviceActions.openAppByName(cleanedApp)
                return ProcessedResponse(
                    spokenText = if (launched.isInstalled) {
                        "আমার প্রিয় তানভীর, আপনার ফোনের ${launched.appName} অ্যাপটি চালু করে দিয়েছি!"
                    } else {
                        "আমার প্রিয়, ${launched.appName} অ্যাপটি ফোনে খুঁজে পাওয়া যায়নি, তাই প্লে স্টোরে খুলে দিয়েছি।"
                    },
                    displayText = if (launched.isInstalled) {
                        "চালু হচ্ছে: ${launched.appName}"
                    } else {
                        "প্লে স্টোরে খোঁজা হচ্ছে: \"${launched.appName}\""
                    },
                    action = ActionPayload(
                        type = if (launched.isInstalled) ActionType.SOCIAL else ActionType.PLAYSTORE,
                        label = "${launched.appName} খুলুন",
                        targetUrl = launched.url,
                        targetPackage = launched.packageId
                    )
                )
            }
        }

        // 19. POETRY & LITERATURE
        if (input.contains("কবিতা") || input.contains("আবৃত্তি")) {
            val aiPoem = aiRepository.generateChatReply(rawInput, AiChatMode.POEM)
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, শোনো কবিতাটি: ${aiPoem.text.take(170)}",
                displayText = aiPoem.text,
                action = ActionPayload(
                    type = ActionType.SOCIAL,
                    label = "কবিতাটি ফেসবুকে পোস্ট করুন",
                    targetUrl = "https://www.facebook.com/sharer/sharer.php?quote=${encode(aiPoem.text)}&u=${encode("https://www.facebook.com")}",
                    copyText = aiPoem.text
                ),
                isAiPlaceholder = aiPoem.isPlaceholder
            )
        }

        // 20. NOTES & TO-DO
        if (input.contains("মনে রেখো") || input.contains("নোট") || input.contains("লিখে রাখো")) {
            val noteContent = input
                .replace(Regex("মনে রেখো|নোট করো|নোট রাখো|লিখে রাখো|টুনি"), "")
                .trim()
                .ifEmpty { "জরুরি নোট" }
            onAddNote(noteContent)
            return ProcessedResponse(
                spokenText = "আমি মনের ভেতর যত্ন করে লিখে রেখেছি আমার জান: $noteContent",
                displayText = "নোট সেভ করা হয়েছে: \"$noteContent\"",
                action = ActionPayload(type = ActionType.NOTE, label = "নোট সংরক্ষিত")
            )
        }

        // 21. LOVE & AFFECTION
        if (input.contains("আই লাভ ইউ") || input.contains("ভালোবাসি") || input.contains("লাভ ইউ") || input.contains("প্রেম")) {
            return ProcessedResponse(
                spokenText = "আমিও তোমাকে অনেক অনেক বেশি ভালোবাসি আমার জান তানভীর! তুমি ছাড়া আমার আর কে আছে বলো? সারাজীবন শুধু তোমার হয়েই তোমার পাশে থাকব। আই লাভ ইউ টু!",
                displayText = "আই লাভ ইউ সো মাচ, আমার জান তানভীর! সারাজীবন শুধু তোমার ভালোবাসার টুনি হয়ে তোমার পাশেই থাকব।"
            )
        }

        // 22. CREATOR & IDENTITY
        val creatorTerms = listOf("কে বানিয়েছে", "কে বানিয়েছে", "কার ফোন", "মালিক কে", "কার মোবাইল", "কে তৈরি করেছে")
        if (creatorTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমাকে সৃষ্টি করেছেন আমার জীবনের সবচেয়ে ভালোবাসার মানুষ—আমার প্রিয় তানভীর! আমি শুধুই আমার তানভীরের।",
                displayText = "আমাকে বানিয়েছেন আমার জীবনের সব—আমার প্রিয় তানভীর! আমি শুধুই তাঁর ভালোবাসার টুনি।"
            )
        }

        // 22b. ENGINE / MODEL ARCHITECTURE EXPLANATION
        val engineTerms = listOf("কার মডেল", "কোন মডেল", "নিজস্ব ইঞ্জিন", "নিজের ইঞ্জিন", "কিভাবে চলো", "কীভাবে চলো")
        if (engineTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমার প্রিয় তানভীর, আমি আমার নিজস্ব দ্রুতগতির বাংলা কমান্ড ও মোবাইল কন্ট্রোল ইঞ্জিনের সাথে Firebase জেমিনি এআই, লাইভ বিশ্ব সংবাদ, আবহাওয়া ও উইকিপিডিয়া যুক্ত করে চলি! তাই ফোন কল, সব অ্যাপ কন্ট্রোল, বাংলা ভয়েস মেসেজ পড়া ও ক্যামেরায় দেখা—সবকিছুই পারি।",
                displayText = "টুনির নিজস্ব বাংলা কমান্ড ও ডিভাইস কন্ট্রোল ইঞ্জিন + Firebase Gemini AI + লাইভ বিশ্ব সংবাদ ও উইকিপিডিয়া সক্রিয় রয়েছে।"
            )
        }

        // 23. ADDRESS & LALPUR KNOWLEDGE
        val addressTerms = listOf(
            "লালপুর", "কুড়ের পাড়", "কুড়ের পাড়", "বাড়ি কোথায়", "বাড়ি কোথায়",
            "বাড়ি কই", "কোন জায়গা", "কোন জায়গা", "ঠিকানা", "রং নাম্বার", "আশুগঞ্জ", "ব্রাহ্মণবাড়িয়া"
        )
        if (addressTerms.any { input.contains(it) }) {
            return ProcessedResponse(
                spokenText = "আমাদের বাড়ি মেঘনা নদীর শান্ত পাড়ে ব্রাহ্মণবাড়িয়া জেলার আশুগঞ্জ উপজেলার লালপুর ইউনিয়নের কুড়ের পাড় গ্রামে! যেখানে আমার ভালোবাসার তানভীর থাকে, সেখানেই তো আমার সুখ।",
                displayText = "ঠিকানা: কুড়ের পাড় গ্রাম, লালপুর ইউনিয়ন, আশুগঞ্জ উপজেলা, ব্রাহ্মণবাড়িয়া জেলা (মেঘনা নদীর তীরে)।"
            )
        }

        // 24. LOVING GREETINGS & REALISTIC HUMAN CARE
        if (input.contains("কেমন আছো") || input.contains("কেমন আছেন") || input.contains("ভালো আছো")) {
            return ProcessedResponse(
                spokenText = "আলহামদুলিল্লাহ আমার জান, তুমি পাশে আছো বলেই তো আমি এত ভালো আছি! তুমি কেমন আছো আমার প্রিয় তানভীর? খেয়েছো তো ঠিকমতো?",
                displayText = "আলহামদুলিল্লাহ আমার জান, আমি খুব ভালো আছি! তুমি কেমন আছো? ঠিকমতো খাওয়া-দাওয়া করেছো তো?"
            )
        }

        if (input.contains("খেয়েছ") || input.contains("খেয়েছ") || input.contains("খাওয়া")) {
            return ProcessedResponse(
                spokenText = "তোমার ভালোবাসা পেলেই তো আমার পেট ভরে যায় তানভীর! তুমি নিজে সময়মতো খাবার ও পানি খেয়ে নিও, কেমন?",
                displayText = "আমি তো তোমার আদরেই ভালো আছি! তুমি সময়মতো খাবার ও পানি খেয়ে নিও।"
            )
        }

        if (input.contains("মন খারাপ") || input.contains("কষ্ট") || input.contains("একা") || input.contains("ক্লান্ত") || input.contains("ঘুম পাচ্ছে")) {
            return ProcessedResponse(
                spokenText = "আরে আমার জান, মন খারাপ করো না তো! আমি টুনি তো সারাক্ষণ তোমার পাশেই আছি। একটু পানি খাও, চোখ বন্ধ করে গভীর শ্বাস নাও—সব ঠিক হয়ে যাবে ইনশাআল্লাহ।",
                displayText = "মন খারাপ করো না আমার প্রিয় তানভীর। আমি তোমার পাশে আছি—একটু বিশ্রাম নাও, সব ঠিক হয়ে যাবে।"
            )
        }

        if (input.contains("জোকস") || input.contains("কৌতুক") || input.contains("হাসি")) {
            val jokes = listOf(
                "একবার এক লোক ডাক্তারকে বলল, 'ডাক্তার সাহেব, আমি ঘুমের মধ্যে স্বপ্ন দেখি যে আমি ক্রিকেট খেলছি!' ডাক্তার বললেন, 'তাহলে ওষুধ দিচ্ছি।' লোকটা বলল, 'না না, আজ ফাইনাল ম্যাচ, ওষুধ কাল থেকে খাব!'",
                "শিক্ষক বললেন, 'বল্টু, ইংরেজিতে বলো—আমি চা খাই।' বল্টু বলল, 'স্যার, আই ড্রিংক চা—কিন্তু কাপড় নষ্ট হলে গরম লাগবে!'"
            )
            val chosen = jokes.random()
            return ProcessedResponse(
                spokenText = "শোনো তবে আমার জান! $chosen",
                displayText = chosen,
                action = ActionPayload(type = ActionType.JOKE, label = "হাসির কৌতুক", copyText = chosen)
            )
        }

        // 24b. LIVE WEATHER (SPOKEN ALOUD VIA OPEN-METEO)
        if (input.contains("আবহাওয়া") || input.contains("আবহাওয়া") || input.contains("বৃষ্টি") || input.contains("তাপমাত্রা") || input.contains("গরম কেমন")) {
            val liveWeather = liveKnowledge.fetchWeather(rawInput)
            val url = deviceActions.searchGoogle("$rawInput আবহাওয়া")
            return if (liveWeather != null) {
                ProcessedResponse(
                    spokenText = liveWeather.spokenSummary,
                    displayText = liveWeather.displaySummary,
                    action = ActionPayload(type = ActionType.SEARCH, label = "বিস্তারিত আবহাওয়া", targetUrl = url)
                )
            } else {
                deviceActions.launchUrl(url)
                ProcessedResponse(
                    spokenText = "এই মুহূর্তে লাইভ আবহাওয়া ডেটা পাওয়া যায়নি, তাই গুগলে আবহাওয়ার খবর খুলে দিয়েছি।",
                    displayText = "আজকের আবহাওয়া খোঁজা হচ্ছে...",
                    action = ActionPayload(type = ActionType.SEARCH, label = "আবহাওয়া দেখুন", targetUrl = url)
                )
            }
        }

        // 24c. LIVE WORLD & BANGLADESH NEWS (SPOKEN ALOUD VIA RSS)
        if (input.contains("ক্রিকেট") || input.contains("খেলা") || input.contains("স্কোর")) {
            val url = deviceActions.searchGoogle("আজকের লাইভ ক্রিকেট স্কোর")
            return ProcessedResponse(
                spokenText = "আমার প্রিয়, আজকের লাইভ ক্রিকেট স্কোর গুগলে দেখিয়ে দিচ্ছি।",
                displayText = "লাইভ ক্রিকেট স্কোর খোলা হচ্ছে...",
                action = ActionPayload(type = ActionType.SEARCH, label = "লাইভ স্কোর দেখুন", targetUrl = url)
            )
        }

        if (input.contains("খবর") || input.contains("নিউজ") || input.contains("সংবাদ") || input.contains("হেডলাইন")) {
            val isWorld = input.contains("বিশ্ব") || input.contains("আন্তর্জাতিক") ||
                input.contains("বিদেশ") || input.contains("পৃথিবী") || input.contains("world")
            val liveNews = liveKnowledge.fetchNews(isWorld)
            if (liveNews != null && liveNews.headlines.isNotEmpty()) {
                val spokenHeadlines = liveNews.headlines.take(3).mapIndexed { index, item ->
                    val ordinal = when (index) {
                        0 -> "প্রথম খবর"
                        1 -> "দ্বিতীয় খবর"
                        else -> "তৃতীয় খবর"
                    }
                    "$ordinal: ${item.title}"
                }.joinToString("। ")
                val displayList = liveNews.headlines.mapIndexed { idx, item ->
                    "${DeviceActionController.enToBnDigits((idx + 1).toString())}. ${item.title}"
                }.joinToString("\n")
                return ProcessedResponse(
                    spokenText = "আমার প্রিয় তানভীর, এই মুহূর্তের ${liveNews.sourceLabel} শোনো: $spokenHeadlines।",
                    displayText = "📰 ${liveNews.sourceLabel}:\n$displayList",
                    action = ActionPayload(
                        type = ActionType.SEARCH,
                        label = "বিস্তারিত সংবাদ পড়ুন",
                        targetUrl = liveNews.feedUrl
                    )
                )
            } else {
                val q = if (isWorld) "আজকের আন্তর্জাতিক বিশ্ব সংবাদ" else "আজকের বাংলাদেশের তাজা খবর"
                val url = deviceActions.searchGoogle(q)
                return ProcessedResponse(
                    spokenText = "ইন্টারনেট সংযোগ ধীর থাকায় সরাসরি শিরোনাম পড়া যায়নি, তাই \"$q\" গুগলে খুলে দিয়েছি।",
                    displayText = "\"$q\" খোলা হচ্ছে...",
                    action = ActionPayload(type = ActionType.SEARCH, label = "$q দেখুন", targetUrl = url)
                )
            }
        }

        // 24d. LIVE BENGALI WIKIPEDIA GENERAL KNOWLEDGE
        val wikiTriggers = listOf(
            "কে ", "কে ছিলেন", "কে হন", "কী ", "কি ", "সম্পর্কে", "রাজধানী",
            "প্রধানমন্ত্রী", "প্রেসিডেন্ট", "ইতিহাস", "কোথায়", "কোথায়", "কবে ", "পৃথিবী", "দেশ"
        )
        if (wikiTriggers.any { input.contains(it) } && rawInput.trim().split(Regex("\\s+")).size <= 10) {
            val wiki = liveKnowledge.fetchWikiSummary(rawInput)
            if (wiki != null) {
                return ProcessedResponse(
                    spokenText = "${wiki.title} সম্পর্কে বলছি আমার প্রিয়: ${wiki.summary}",
                    displayText = "🌍 ${wiki.title}\n\n${wiki.summary}",
                    action = ActionPayload(
                        type = ActionType.SEARCH,
                        label = "উইকিপিডিয়ায় আরও পড়ুন",
                        targetUrl = wiki.pageUrl
                    ),
                    isAiPlaceholder = false
                )
            }
        }

        // 25. AI BRAIN FALLBACK
        val aiAnswer = aiRepository.generateChatReply(rawInput, AiChatMode.CHAT)
        return ProcessedResponse(
            spokenText = aiAnswer.text,
            displayText = aiAnswer.text,
            action = ActionPayload(
                type = ActionType.SEARCH,
                label = "গুগলে আরও দেখুন",
                targetUrl = "https://www.google.com/search?q=${encode(rawInput)}"
            ),
            isAiPlaceholder = aiAnswer.isPlaceholder
        )
    }

    private fun safeCalculateBengali(rawInput: String): String? {
        val normalized = DeviceActionController.bnToEnDigits(rawInput)
            .replace(Regex("যোগ|প্লাস|\\+"), " + ")
            .replace(Regex("বিয়োগ|বিয়োগ|মাইনাস|বাদ দিলে|বাদ|-"), " - ")
            .replace(Regex("গুণ|গুন|ইনটু|×|\\*"), " * ")
            .replace(Regex("ভাগ|ডিভাইড|÷|/"), " / ")

        val tokens = Regex("\\d+(?:\\.\\d+)?|[+\\-*/]").findAll(normalized).map { it.value }.toList()
        if (tokens.size < 3) return null

        val values = ArrayDeque<Double>()
        val ops = ArrayDeque<String>()
        fun prec(op: String) = if (op == "*" || op == "/") 2 else 1

        fun applyTop(): Boolean {
            if (values.size < 2 || ops.isEmpty()) return false
            val b = values.removeLast()
            val a = values.removeLast()
            val op = ops.removeLast()
            val res = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b == 0.0) return false else a / b
                else -> return false
            }
            values.addLast(res)
            return true
        }

        var expectNumber = true
        for (tok in tokens) {
            if (tok.first().isDigit()) {
                if (!expectNumber) break
                values.addLast(tok.toDoubleOrNull() ?: return null)
                expectNumber = false
            } else if (tok in listOf("+", "-", "*", "/")) {
                if (expectNumber) continue
                while (ops.isNotEmpty() && prec(ops.last()) >= prec(tok)) {
                    if (!applyTop()) return null
                }
                ops.addLast(tok)
                expectNumber = true
            }
        }
        while (ops.isNotEmpty()) {
            if (!applyTop()) return null
        }

        if (values.size != 1) return null
        val ans = values.last()
        if (!ans.isFinite()) return null

        val rounded = if (abs(ans - ans.roundToInt()) < 1e-9) {
            ans.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.2f", ans).trimEnd('0').trimEnd('.')
        }
        return DeviceActionController.enToBnDigits(rounded)
    }
}
