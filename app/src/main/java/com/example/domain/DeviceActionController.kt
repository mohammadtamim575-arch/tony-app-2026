package com.example.domain

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.view.KeyEvent
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Calendar
import kotlin.math.roundToInt

data class BatteryInfo(val level: Int, val isCharging: Boolean)

data class BengaliDateTimeInfo(
    val timeString: String,
    val dateString: String,
    val spokenGreeting: String
)

data class AppLaunchResult(
    val url: String,
    val appName: String,
    val packageId: String?,
    val isInstalled: Boolean = false
)

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

class DeviceActionController(private val context: Context) {

    private val androidPackageIds = mapOf(
        "imo" to "com.imo.android.imoim",
        "WhatsApp" to "com.whatsapp",
        "WhatsApp Business" to "com.whatsapp.w4b",
        "Telegram" to "org.telegram.messenger",
        "Facebook" to "com.facebook.katana",
        "Facebook Lite" to "com.facebook.lite",
        "Messenger" to "com.facebook.orca",
        "YouTube" to "com.google.android.youtube",
        "YouTube Studio" to "com.google.android.apps.youtube.creator",
        "YouTube Music" to "com.google.android.apps.youtube.music",
        "TikTok" to "com.zhiliaoapp.musically",
        "Instagram" to "com.instagram.android",
        "ChatGPT" to "com.openai.chatgpt",
        "Gemini" to "com.google.android.apps.bard",
        "CapCut" to "com.lemon.lvoverseas",
        "InShot" to "com.camerasideas.instashot",
        "MX Player" to "com.mxtech.videoplayer.ad",
        "MyGP" to "com.portonics.mygp",
        "Al Quran Bangla" to "com.greentech.quran",
        "Google Chrome" to "com.android.chrome",
        "Google Maps" to "com.google.android.apps.maps",
        "Spotify" to "com.spotify.music",
        "Zoom" to "us.zoom.videomeetings",
        "Daraz" to "com.daraz.android",
        "Pathao" to "com.pathao.user",
        "SHAREit" to "com.lenovo.anyshare.gps",
        "Free Fire" to "com.dts.freefireth",
        "Ludo King" to "com.ludo.king",
        "Ridmik Keyboard" to "ridmik.keyboard"
    )

    private val bengaliAppAliases = listOf(
        "হোয়াটসঅ্যাপ বিজনেস" to "WhatsApp Business",
        "হোয়াটসঅ্যাপ বিজনেস" to "WhatsApp Business",
        "হোয়াটসঅ্যাপ" to "WhatsApp",
        "হোয়াটসঅ্যাপ" to "WhatsApp",
        "হোয়াটস্যাপ" to "WhatsApp",
        "ইমো" to "imo",
        "ইমু" to "imo",
        "টেলিগ্রাম" to "Telegram",
        "ফেসবুক লাইট" to "Facebook Lite",
        "ফেসবুক" to "Facebook",
        "এফবি" to "Facebook",
        "মেসেঞ্জার" to "Messenger",
        "ইউটিউব মিউজিক" to "YouTube Music",
        "ইউটিউব স্টুডিও" to "YouTube Studio",
        "ওয়াইটি স্টুডিও" to "YouTube Studio",
        "ইউটিউব" to "YouTube",
        "টিকটক" to "TikTok",
        "ইনস্টাগ্রাম" to "Instagram",
        "ইনস্টা" to "Instagram",
        "চ্যাটজিপিটি" to "ChatGPT",
        "চ্যাটার্জীবিটা" to "ChatGPT",
        "চ্যাট জিপিটি" to "ChatGPT",
        "চ্যাটার্জি" to "ChatGPT",
        "chatgpt" to "ChatGPT",
        "জেমিনি" to "Gemini",
        "জমিনের" to "Gemini",
        "জমিনির" to "Gemini",
        "gemini" to "Gemini",
        "ফ্রি ফায়ার" to "Free Fire",
        "ফ্রি ফায়ার" to "Free Fire",
        "পাবজি" to "PUBG Mobile",
        "ক্যাপকাট" to "CapCut",
        "ইনশট" to "InShot",
        "স্পটিফাই" to "Spotify",
        "কোরআন" to "Al Quran Bangla",
        "কুরআন" to "Al Quran Bangla",
        "দরুদ" to "Dua & Azkar",
        "দারাজ" to "Daraz",
        "পাঠাও" to "Pathao",
        "শেয়ারইট" to "SHAREit",
        "শেয়ারইট" to "SHAREit",
        "জুম" to "Zoom",
        "লুডু" to "Ludo King",
        "মাইজিপি" to "MyGP",
        "জিপি" to "MyGP",
        "ক্রোম ব্রাউজার" to "Google Chrome",
        "ফ্রম ব্রাউজার" to "Google Chrome",
        "ট্রম বাজার" to "Google Chrome",
        "ক্রোম" to "Google Chrome",
        "গুগল ম্যাপ" to "Google Maps",
        "ম্যাপ" to "Google Maps",
        "ভিডিও প্লেয়ার" to "MX Player",
        "এমএক্স প্লেয়ার" to "MX Player",
        "রিদ্মিক" to "Ridmik Keyboard",
        "রিদমিক" to "Ridmik Keyboard",
        "ক্যালকুলেটর" to "Calculator",
        "ঘড়ি" to "Clock",
        "ঘড়ি" to "Clock",
        "ক্যালেন্ডার" to "Calendar",
        "নোটপ্যাড" to "Notes",
        "রেডিও" to "Radio",
        "টুইটার" to "X",
        "এক্স" to "X",
        "স্ন্যাপচ্যাট" to "Snapchat",
        "টেলিভিশন" to "Toffee",
        "টফি" to "Toffee",
        "বাইস্কোপ" to "Bioscope"
    )

    private val privacyBlockedPackageKeywords = listOf(
        "gallery", "photos", "gmail", "bkash", "nagad", "rocket",
        "upay", "bank", "wallet", "com.android.settings"
    )

    fun isAppInstalled(packageId: String): Boolean {
        return runCatching {
            context.packageManager.getLaunchIntentForPackage(packageId) != null
        }.getOrDefault(false)
    }

    @Suppress("DEPRECATION")
    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        return runCatching {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    android.content.pm.PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                pm.queryIntentActivities(mainIntent, 0)
            }
            resolved.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val lowerPkg = pkg.lowercase()
                if (privacyBlockedPackageKeywords.any { lowerPkg.contains(it) }) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                InstalledAppInfo(label = label, packageName = pkg)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    private fun findBestInstalledApp(rawQuery: String, normalizedQuery: String): InstalledAppInfo? {
        val apps = getInstalledLaunchableApps()
        if (apps.isEmpty()) return null
        val candidates = listOf(normalizedQuery.lowercase().trim(), rawQuery.lowercase().trim())
            .filter { it.length >= 2 }
            .distinct()

        for (q in candidates) {
            apps.firstOrNull { it.label.equals(q, ignoreCase = true) }?.let { return it }
            apps.firstOrNull {
                it.label.lowercase().contains(q) || q.contains(it.label.lowercase())
            }?.let { return it }
            val compactQ = q.replace(Regex("[\\s._-]"), "")
            if (compactQ.length >= 3) {
                apps.firstOrNull {
                    it.packageName.lowercase().contains(compactQ) ||
                        it.label.lowercase().replace(Regex("[\\s._-]"), "").contains(compactQ)
                }?.let { return it }
            }
        }
        return null
    }

    fun normalizeAppName(rawName: String): String {
        val lower = rawName.trim().lowercase()
        for ((bn, en) in bengaliAppAliases) {
            if (lower.contains(bn)) return en
        }
        return rawName.trim()
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    fun launchUrl(url: String): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchPackageOrUrl(packageId: String?, fallbackUrl: String): Boolean {
        if (!packageId.isNullOrBlank()) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(packageId)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                return runCatching {
                    context.startActivity(launchIntent)
                    true
                }.getOrDefault(false)
            }
        }
        return launchUrl(fallbackUrl)
    }

    fun shareText(text: String) {
        if (text.isBlank()) return
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(sendIntent, "শেয়ার করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }
    }

    fun makePhoneCall(phone: String): String {
        val cleanNumber = phone.replace(Regex("[^0-9+]"), "")
        val telUrl = "tel:$cleanNumber"
        runCatching {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse(telUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        return telUrl
    }

    fun sendSms(phone: String = "", message: String = ""): String {
        val cleanNumber = phone.replace(Regex("[^0-9+]"), "")
        val smsUri = Uri.parse("smsto:$cleanNumber")
        runCatching {
            val intent = Intent(Intent.ACTION_SENDTO, smsUri).apply {
                putExtra("sms_body", message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        return "smsto:$cleanNumber"
    }

    fun openPlayStore(appName: String, autoLaunch: Boolean = true): AppLaunchResult {
        val cleanName = normalizeAppName(appName)
        val pkgId = androidPackageIds[cleanName]
        val webUrl = when {
            pkgId != null -> "https://play.google.com/store/apps/details?id=${encode(pkgId)}"
            cleanName.isNotEmpty() -> "https://play.google.com/store/search?q=${encode(cleanName)}&c=apps"
            else -> "https://play.google.com/store/apps"
        }
        if (autoLaunch) {
            val marketUrl = when {
                pkgId != null -> "market://details?id=${encode(pkgId)}"
                cleanName.isNotEmpty() -> "market://search?q=${encode(cleanName)}&c=apps"
                else -> "market://apps"
            }
            if (!launchUrl(marketUrl)) {
                launchUrl(webUrl)
            }
        }
        return AppLaunchResult(url = webUrl, appName = cleanName, packageId = pkgId, isInstalled = pkgId != null && isAppInstalled(pkgId))
    }

    fun openAppByName(rawName: String, autoLaunch: Boolean = true): AppLaunchResult {
        val cleanName = normalizeAppName(rawName)
        val staticPkg = androidPackageIds[cleanName]
        val installedStatic = staticPkg != null && isAppInstalled(staticPkg)

        if (installedStatic && staticPkg != null) {
            val playUrl = "https://play.google.com/store/apps/details?id=${encode(staticPkg)}"
            if (autoLaunch) launchPackageOrUrl(staticPkg, playUrl)
            return AppLaunchResult(
                url = playUrl,
                appName = cleanName,
                packageId = staticPkg,
                isInstalled = true
            )
        }

        val dynamicMatch = findBestInstalledApp(rawName, cleanName)
        if (dynamicMatch != null) {
            val playUrl = "https://play.google.com/store/apps/details?id=${encode(dynamicMatch.packageName)}"
            if (autoLaunch) launchPackageOrUrl(dynamicMatch.packageName, playUrl)
            return AppLaunchResult(
                url = playUrl,
                appName = dynamicMatch.label,
                packageId = dynamicMatch.packageName,
                isInstalled = true
            )
        }

        val url = if (staticPkg != null) {
            "https://play.google.com/store/apps/details?id=${encode(staticPkg)}"
        } else {
            "https://play.google.com/store/search?q=${encode(cleanName)}&c=apps"
        }
        if (autoLaunch) {
            launchPackageOrUrl(staticPkg, url)
        }
        return AppLaunchResult(
            url = url,
            appName = cleanName,
            packageId = staticPkg,
            isInstalled = false
        )
    }

    fun sendWhatsApp(phone: String? = null, message: String = "", autoLaunch: Boolean = true): String {
        val cleanNumber = phone?.replace(Regex("[^0-9]"), "") ?: ""
        val sb = StringBuilder("https://api.whatsapp.com/send?")
        if (cleanNumber.isNotEmpty()) {
            val formatted = if (cleanNumber.startsWith("01")) "88$cleanNumber" else cleanNumber
            sb.append("phone=").append(formatted).append("&")
        }
        if (message.isNotEmpty()) {
            sb.append("text=").append(encode(message))
        }
        val url = sb.toString()
        if (autoLaunch) launchUrl(url)
        return url
    }

    fun openFacebook(autoLaunch: Boolean = true): String =
        "https://www.facebook.com".also { if (autoLaunch) launchPackageOrUrl("com.facebook.katana", it) }

    fun openFacebookReels(autoLaunch: Boolean = true): String =
        "https://www.facebook.com/reel".also { if (autoLaunch) launchUrl(it) }

    fun openFacebookProfile(autoLaunch: Boolean = true): String =
        "https://www.facebook.com/me".also { if (autoLaunch) launchUrl(it) }

    fun searchFacebook(query: String, autoLaunch: Boolean = true): String =
        "https://www.facebook.com/search/top?q=${encode(query)}".also { if (autoLaunch) launchUrl(it) }

    fun postToFacebook(text: String, autoLaunch: Boolean = true): String {
        if (text.isNotBlank()) copyToClipboard(text)
        val url = "https://www.facebook.com/sharer/sharer.php?quote=${encode(text)}&u=${encode("https://www.facebook.com")}"
        if (autoLaunch) launchUrl(url)
        return url
    }

    fun openTelegram(autoLaunch: Boolean = true): String =
        "https://t.me".also { if (autoLaunch) launchPackageOrUrl("org.telegram.messenger", it) }

    fun sendTelegram(text: String = "", autoLaunch: Boolean = true): String =
        "https://t.me/share/url?url=&text=${encode(text)}".also { if (autoLaunch) launchUrl(it) }

    fun openImo(autoLaunch: Boolean = true): String =
        "https://imo.im".also { if (autoLaunch) launchPackageOrUrl("com.imo.android.imoim", it) }

    fun openInstagram(autoLaunch: Boolean = true): String =
        "https://www.instagram.com".also { if (autoLaunch) launchPackageOrUrl("com.instagram.android", it) }

    fun openMessenger(autoLaunch: Boolean = true): String =
        "https://www.messenger.com".also { if (autoLaunch) launchPackageOrUrl("com.facebook.orca", it) }

    fun openTikTok(autoLaunch: Boolean = true): String =
        "https://www.tiktok.com".also { if (autoLaunch) launchPackageOrUrl("com.zhiliaoapp.musically", it) }

    fun openYouTube(query: String = "", autoLaunch: Boolean = true): String {
        val clean = query.trim()
        val url = if (clean.isNotEmpty()) {
            "https://www.youtube.com/results?search_query=${encode(clean)}"
        } else {
            "https://www.youtube.com"
        }
        if (autoLaunch) {
            if (clean.isEmpty()) launchPackageOrUrl("com.google.android.youtube", url)
            else launchUrl(url)
        }
        return url
    }

    fun openMaps(location: String = "", autoLaunch: Boolean = true): String {
        val clean = location.trim()
        val url = if (clean.isNotEmpty()) {
            "https://www.google.com/maps/search/?api=1&query=${encode(clean)}"
        } else {
            "https://www.google.com/maps"
        }
        if (autoLaunch) launchUrl(url)
        return url
    }

    fun searchGoogle(query: String, autoLaunch: Boolean = true): String {
        val clean = query.trim()
        val url = if (clean.isNotEmpty()) {
            "https://www.google.com/search?q=${encode(clean)}"
        } else {
            "https://www.google.com"
        }
        if (autoLaunch) launchUrl(url)
        return url
    }

    fun openChatGPT(promptText: String = "", autoLaunch: Boolean = true): String {
        val clean = promptText.trim()
        if (clean.isNotEmpty()) copyToClipboard(clean)
        val url = if (clean.isNotEmpty()) "https://chatgpt.com/?q=${encode(clean)}" else "https://chatgpt.com"
        if (autoLaunch) launchPackageOrUrl("com.openai.chatgpt", url)
        return url
    }

    fun openGeminiApp(promptText: String = "", autoLaunch: Boolean = true): String {
        val clean = promptText.trim()
        if (clean.isNotEmpty()) copyToClipboard(clean)
        val url = "https://gemini.google.com/app"
        if (autoLaunch) launchPackageOrUrl("com.google.android.apps.bard", url)
        return url
    }

    // --- Real Hardware & OS Controls ---

    fun getMediaVolumePercent(): Int {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 60
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            ((cur * 100f) / max).roundToInt().coerceIn(0, 100)
        }.getOrDefault(60)
    }

    fun adjustMediaVolume(direction: Int, setMax: Boolean = false, mute: Boolean = false): Int {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return 60
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            when {
                mute -> am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, AudioManager.FLAG_SHOW_UI)
                setMax -> am.setStreamVolume(AudioManager.STREAM_MUSIC, max, AudioManager.FLAG_SHOW_UI)
                else -> {
                    repeat(2) {
                        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
                    }
                }
            }
            getMediaVolumePercent()
        }.getOrDefault(60)
    }

    fun dispatchMediaKey(keyCode: Int): Boolean {
        return runCatching {
            val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
            val now = SystemClock.uptimeMillis()
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            am.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, keyCode, 0))
            true
        }.getOrDefault(false)
    }

    fun openSystemPanel(panelType: String): Boolean {
        return runCatching {
            val intent = when (panelType) {
                "wifi" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_WIFI)
                } else {
                    Intent(Settings.ACTION_WIFI_SETTINGS)
                }
                "internet" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
                } else {
                    Intent(Settings.ACTION_WIRELESS_SETTINGS)
                }
                "volume" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    Intent(Settings.Panel.ACTION_VOLUME)
                } else {
                    Intent(Settings.ACTION_SOUND_SETTINGS)
                }
                "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                "display" -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
                else -> Intent(Settings.ACTION_SETTINGS)
            }.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String = "টুনির অ্যালার্ম"): Boolean {
        return runCatching {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun extractPickedContact(uri: Uri): Pair<String, String>? {
        return runCatching {
            val resolver = context.contentResolver
            resolver.query(
                uri,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                    val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val num = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else ""
                    if (name.isNotBlank() && num.isNotBlank()) {
                        name.trim() to num.trim()
                    } else null
                } else null
            }
        }.getOrNull()
    }

    fun getBatteryInfo(): BatteryInfo? {
        return runCatching {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val level = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            if (level in 0..100) BatteryInfo(level, charging) else null
        }.getOrNull()
    }

    fun toggleTorch(enable: Boolean): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
            val backId = cm.cameraIdList.firstOrNull { id ->
                val chars = cm.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            cm.setTorchMode(backId, enable)
            true
        }.getOrDefault(false)
    }

    fun getBengaliDateTime(): BengaliDateTimeInfo {
        val cal = Calendar.getInstance()
        val hours = cal.get(Calendar.HOUR_OF_DAY)
        val minutes = cal.get(Calendar.MINUTE)
        val displayHours = if (hours % 12 == 0) 12 else hours % 12

        val period = when {
            hours < 6 -> "রাত"
            hours < 12 -> "সকাল"
            hours < 16 -> "দুপুর"
            hours < 18 -> "বিকাল"
            hours < 20 -> "সন্ধ্যা"
            else -> "রাত"
        }

        val timeString = "$period ${enToBnDigits(displayHours.toString())}টা বেজে ${enToBnDigits(minutes.toString())} মিনিট"

        val bengaliDays = listOf("রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার")
        val bengaliMonths = listOf(
            "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
            "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
        )

        val dayName = bengaliDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val dateNum = enToBnDigits(cal.get(Calendar.DAY_OF_MONTH).toString())
        val monthName = bengaliMonths[cal.get(Calendar.MONTH)]
        val yearNum = enToBnDigits(cal.get(Calendar.YEAR).toString())
        val dateString = "$dayName, $dateNum $monthName $yearNum"

        val greeting = when (hours) {
            in 5..11 -> "সুপ্রভাত আমার জান! কেমন আছো?"
            in 12..14 -> "শুভ দুপুর আমার প্রিয়! বলো কী করব তোমার জন্য?"
            in 15..17 -> "শুভ বিকাল আমার জান! কী সাহায্য করব?"
            in 18..21 -> "শুভ সন্ধ্যা আমার প্রিয়! বলো কী নির্দেশ দেবে?"
            else -> "শুভ রাত্রি আমার জান! আমি সবসময় তোমার পাশেই আছি।"
        }
        return BengaliDateTimeInfo(timeString, dateString, greeting)
    }

    fun copyToClipboard(text: String) {
        if (text.isBlank()) return
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("Tuni", text))
        }
    }

    @Suppress("DEPRECATION")
    fun vibrateShort() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 40, 60), -1))
        }
    }

    companion object {
        fun enToBnDigits(input: String): String {
            val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
            val sb = StringBuilder(input.length)
            for (ch in input) {
                if (ch in '0'..'9') sb.append(bn[ch - '0']) else sb.append(ch)
            }
            return sb.toString()
        }

        fun bnToEnDigits(input: String): String {
            val bn = "০১২৩৪৫৬৭৮৯"
            val sb = StringBuilder(input.length)
            for (ch in input) {
                val idx = bn.indexOf(ch)
                if (idx >= 0) sb.append(('0'.code + idx).toChar()) else sb.append(ch)
            }
            return sb.toString()
        }
    }
}
