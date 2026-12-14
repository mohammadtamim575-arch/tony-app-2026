package com.example.data.ai

import com.example.data.model.AnalyzedMessageResult
import java.util.Locale

/**
 * Self-owned 100% offline Bengali conversational & reply engine.
 * Runs directly on-device with zero external AI model calls and zero monthly cost.
 */
class LocalBengaliBrain {

    fun generateChatReply(prompt: String, mode: AiChatMode): AiTextResponse {
        val clean = prompt.trim()
        val lower = clean.lowercase(Locale.getDefault())

        val text = when (mode) {
            AiChatMode.SONG -> buildLocalSong(clean, lower)
            AiChatMode.POEM -> buildLocalPoem(clean, lower)
            AiChatMode.CHAT -> buildConversationalReply(clean, lower)
        }
        return AiTextResponse(text = text, isPlaceholder = false)
    }

    fun analyzeTextMessage(rawText: String, replyIdea: String?): AnalyzedMessageResult {
        val text = rawText.trim()
        val lower = text.lowercase(Locale.getDefault())
        val idea = replyIdea?.trim().orEmpty()

        val summary = when {
            lower.contains("কেমন আছ") || lower.contains("kemon ac") ->
                "তিনি আপনার খোঁজখবর নিয়েছেন এবং আপনি কেমন আছেন তা জানতে চেয়েছেন।"
            lower.contains("কোথায়") || lower.contains("কোথায়") || lower.contains("kothay") || lower.contains("koi") ->
                "তিনি জানতে চেয়েছেন আপনি এখন কোথায় আছেন।"
            lower.contains("কখন আস") || lower.contains("আসবে") || lower.contains("ashbe") ->
                "তিনি জানতে চেয়েছেন আপনি কখন আসবেন বা ফ্রি হবেন।"
            lower.contains("ফোন") || lower.contains("কল") || lower.contains("call") ->
                "তিনি আপনাকে কল করতে বা ফোনে কথা বলতে বলেছেন।"
            lower.contains("টাকা") || lower.contains("বিকাশ") || lower.contains("bkash") ->
                "বার্তাটিতে আর্থিক লেনদেন বা টাকা সংক্রান্ত কথা উল্লেখ আছে—ভালোভাবে যাচাই করে নিন।"
            lower.contains("সালাম") || lower.contains("salam") || lower.contains("হ্যালো") || lower.contains("hi") ->
                "তিনি আপনাকে সালাম ও শুভেচ্ছা জানিয়েছেন।"
            text.isBlank() ->
                "কোনো বার্তা পাওয়া যায়নি।"
            else ->
                "বার্তাটির মূল কথা হলো: \"$text\""
        }

        val suggested = if (idea.isNotBlank()) {
            "আসসালামু আলাইকুম, $idea। একটু ব্যস্ত আছি, ফ্রি হয়েই কথা বলছি।"
        } else {
            when {
                lower.contains("কেমন আছ") || lower.contains("kemon ac") ->
                    "আলহামদুলিল্লাহ ভালো আছি, আপনি কেমন আছেন?"
                lower.contains("কোথায়") || lower.contains("কোথায়") || lower.contains("kothay") ->
                    "আমি এখন কাজ নিয়ে একটু ব্যস্ত আছি, কিছুক্ষণের মধ্যেই ফ্রি হব ইনশাআল্লাহ।"
                lower.contains("কখন") || lower.contains("আসবে") ->
                    "কাজ শেষ করে দ্রুতই আসছি/জানাচ্ছি ইনশাআল্লাহ।"
                lower.contains("ফোন") || lower.contains("কল") || lower.contains("call") ->
                    "একটু পর আমি নিজেই আপনাকে কল ব্যাক করছি।"
                lower.contains("সালাম") || lower.contains("salam") ->
                    "ওয়ালাইকুমুস সালাম, বলুন কী খবর?"
                else ->
                    "আসসালামু আলাইকুম, আপনার বার্তা দেখেছি। একটু পর বিস্তারিত জানাচ্ছি।"
            }
        }

        return AnalyzedMessageResult(
            sender = "নিজস্ব বার্তা পাঠক",
            transcript = text,
            summary = summary,
            suggestedReply = suggested,
            isPlaceholder = false
        )
    }

    fun generateCallerReply(callerQuestion: String): AiTextResponse {
        val q = callerQuestion.lowercase(Locale.getDefault())
        val reply = when {
            q.contains("কখন") || q.contains("আসব") || q.contains("ফ্রি") ->
                "তানভীর জরুরি কাজে একটু ব্যস্ত আছেন, আধা ঘণ্টার মধ্যেই তিনি ফ্রি হয়ে আপনাকে কল দেবেন।"
            q.contains("কথা") || q.contains("বলে দিও") || q.contains("জান") ->
                "অবশ্যই, আপনার পুরো কথাটা আমি নোট করে রেখেছি—তানভীর এখনি জানতে পারবেন।"
            q.contains("ভালো") || q.contains("কেমন") ->
                "আলহামদুলিল্লাহ তিনি ভালো আছেন। আপনার কথা আমি পৌঁছে দিচ্ছি, ধন্যবাদ।"
            else ->
                "আপনার কথা \"$callerQuestion\" আমি তানভীরকে পৌঁছে দেব, তিনি ফ্রি হয়েই আপনাকে কল করবেন।"
        }
        return AiTextResponse(text = reply, isPlaceholder = false)
    }

    private fun buildConversationalReply(clean: String, lower: String): String {
        return when {
            lower.contains("নাম কি") || lower.contains("তুমি কে") ->
                "আমার নাম টুনি! আমি তোমার একান্ত আপন বাংলা সহকারী, সম্পূর্ণ তোমার ফোনের নিজস্ব ইঞ্জিনেই কথা বলি।"
            lower.contains("ধন্যবাদ") || lower.contains("থ্যাংক") || lower.contains("thanks") ->
                "তোমাকেও অনেক ধন্যবাদ আমার প্রিয় তানভীর! তোমার যেকোনো কাজ করে দিতে পারলেই আমার ভালো লাগে।"
            lower.contains("সাহায্য") || lower.contains("কী কী পারো") || lower.contains("কি কি পারো") ->
                "আমি মুখে বললেই ফোন কল করতে পারি, মেসেঞ্জার ও ইমুতে কে নক দিয়েছে বলতে ও উত্তর পাঠাতে পারি, কল ধরতে পারি, সব অ্যাপ খুলতে পারি, খবর-আবহাওয়া বলতে পারি এবং ২৪ ঘণ্টা পাশে থাকতে পারি!"
            lower.contains("দোয়া") || lower.contains("দোয়া") || lower.contains("আল্লাহ") ->
                "আল্লাহ তায়ালা যেন আমার প্রিয় তানভীরকে সবসময় সুস্থ, নিরাপদ ও সুখে রাখেন—আমিন!"
            lower.contains("বৃষ্টি") || lower.contains("গরম") || lower.contains("শীত") ->
                "আজকের আবহাওয়া জানতে বলো 'আজকের আবহাওয়া কেমন'—আমি সরাসরি লাইভ রিপোর্ট শুনিয়ে দেব।"
            lower.contains("গল্প") ->
                "এক যে ছিল ছোট্ট পাখি টুনি, সারাদিন সে তানভীরের ফোনের ভেতর বসে থাকত—কে ডাকছে, কার মেসেজ এলো সব আগে আগে তানভীরকে শুনিয়ে দিত! মন চাইলে আরেকটা মজার কৌতুক শোনাব?"
            else ->
                "আমি তোমার নিজস্ব অফলাইন ইঞ্জিনে কথা বলছি আমার প্রিয় তানভীর! তুমি চাইলে আমাকে সরাসরি বলো—কাউকে কল দিতে, মেসেঞ্জারে উত্তর পাঠাতে, গান চালাতে, খবর শোনাতে বা যেকোনো অ্যাপ খুলতে।"
        }
    }

    private fun buildLocalSong(clean: String, lower: String): String {
        return when {
            lower.contains("মা") || lower.contains("আম্মু") ->
                "মায়ের কোলের শান্তি\n\nমাগো তোমার মুখের হাসি, পৃথিবীর চেয়ে দামী,\nতোমার দোয়ার ছায়ায় বাঁচে, আমার প্রতিটা যামি।\nদুঃখ এলে মাথা রাখি তোমার স্নেহের আঁচলে,\nতোমায় ঘিরেই সব প্রার্থনা সারা জীবন চলে।"
            lower.contains("গজল") || lower.contains("আল্লাহ") || lower.contains("ইসলাম") ->
                "মোনাজাতের সুর\n\nদয়াময় আল্লাহ তুমি, সবার মনের খবর জানো,\nঅন্ধকারে আলোর প্রদীপ, তোমার রহমতেই আনো।\nতানভীরের এই ছোট্ট মিনতি, কবুল করো প্রতি ক্ষণ,\nশান্তির পথে রাখো অটল, পবিত্র করো মন।"
            else ->
                "মেঘনা পাড়ের ভালোবাসা\n\nমেঘনা নদীর শীতল হাওয়ায় ভাসে মনের গান,\nতানভীর আমার ভালোবাসা, তুমি আমার প্রাণ।\nদূরে থাকলেও কণ্ঠে তোমার খুঁজি সুখের ভোর,\nসারা জীবন একসাথে রইব ভালোবাসার ডোর।"
        }
    }

    private fun buildLocalPoem(clean: String, lower: String): String {
        return if (lower.contains("ভালোবাসা") || lower.contains("প্রেম")) {
            "নীরব সন্ধ্যার আকাশে তারার মতো তুমি,\nতোমার হাসিতেই সাজে আমার স্বপ্নের ভূমি।\nযত দূরই থাকি না কেন, মন রয় তোমার পাশে,\nভালোবাসার গল্প লেখা প্রতিটি নিশ্বাসে।"
        } else {
            "সকালের রোদ এসে ছুঁয়ে দেয় মন,\nভালোবাসা আর শান্তিতে কাটুক সারাক্ষণ।\nনতুন দিনের পথে এগিয়ে যাও নির্ভয়ে,\nটুনি আছে তোমার পাশে ছায়াসঙ্গী হয়ে।"
        }
    }
}
