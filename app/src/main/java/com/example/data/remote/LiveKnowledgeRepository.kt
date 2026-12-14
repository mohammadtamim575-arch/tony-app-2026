package com.example.data.remote

import android.util.Xml
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlin.math.roundToInt

data class NewsHeadline(
    val title: String,
    val url: String
)

data class LiveNewsResult(
    val headlines: List<NewsHeadline>,
    val sourceLabel: String,
    val feedUrl: String
)

data class LiveWeatherResult(
    val locationLabel: String,
    val temperatureC: Int,
    val humidityPercent: Int,
    val windKmh: Int,
    val conditionBn: String,
    val spokenSummary: String,
    val displaySummary: String
)

data class LiveWikiResult(
    val title: String,
    val summary: String,
    val pageUrl: String
)

class LiveKnowledgeRepository {

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString())

    private suspend fun httpGet(urlString: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "TuniCompanionAndroid/1.0")
                setRequestProperty("Accept-Language", "bn-BD,bn;q=0.9,en;q=0.8")
            }
            conn.useDisconnect {
                if (conn.responseCode in 200..299) {
                    conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                } else {
                    null
                }
            }
        }.getOrNull()
    }

    private inline fun <T> HttpURLConnection.useDisconnect(block: () -> T): T {
        return try {
            block()
        } finally {
            disconnect()
        }
    }

    suspend fun fetchNews(isWorld: Boolean): LiveNewsResult? {
        val candidates = if (isWorld) {
            listOf(
                "https://news.google.com/rss/headlines/section/topic/WORLD?hl=bn&gl=BD&ceid=BD:bn" to "আন্তর্জাতিক সংবাদ",
                "https://feeds.bbci.co.uk/bengali/rss.xml" to "বিবিসি বাংলা বিশ্ব সংবাদ"
            )
        } else {
            listOf(
                "https://news.google.com/rss?hl=bn&gl=BD&ceid=BD:bn" to "বাংলাদেশ ও শীর্ষ সংবাদ",
                "https://feeds.bbci.co.uk/bengali/rss.xml" to "বিবিসি বাংলা সংবাদ"
            )
        }

        for ((url, label) in candidates) {
            val xml = httpGet(url) ?: continue
            val items = parseRssItems(xml, maxItems = 4)
            if (items.isNotEmpty()) {
                return LiveNewsResult(
                    headlines = items,
                    sourceLabel = label,
                    feedUrl = items.first().url.ifBlank { url }
                )
            }
        }
        return null
    }

    private fun parseRssItems(xmlText: String, maxItems: Int): List<NewsHeadline> {
        val results = mutableListOf<NewsHeadline>()
        runCatching {
            val parser = Xml.newPullParser().apply {
                setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                setInput(StringReader(xmlText))
            }
            var eventType = parser.eventType
            var insideItem = false
            var currentTag = ""
            var title = ""
            var link = ""

            while (eventType != XmlPullParser.END_DOCUMENT && results.size < maxItems) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name?.lowercase().orEmpty()
                        if (name == "item") {
                            insideItem = true
                            title = ""
                            link = ""
                        } else if (insideItem) {
                            currentTag = name
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (insideItem) {
                            val text = parser.text.orEmpty()
                            when (currentTag) {
                                "title" -> title += text
                                "link" -> link += text
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val name = parser.name?.lowercase().orEmpty()
                        if (name == "item" && insideItem) {
                            val cleanTitle = cleanHeadline(title)
                            val cleanLink = link.trim()
                            if (cleanTitle.isNotBlank()) {
                                results.add(NewsHeadline(title = cleanTitle, url = cleanLink))
                            }
                            insideItem = false
                            currentTag = ""
                        } else if (insideItem) {
                            currentTag = ""
                        }
                    }
                }
                eventType = parser.next()
            }
        }
        return results
    }

    private fun cleanHeadline(raw: String): String {
        val trimmed = raw.replace(Regex("\\s+"), " ").trim()
        // Google News headlines typically append " - Publisher Name"
        val dashIdx = trimmed.lastIndexOf(" - ")
        return if (dashIdx > 12) trimmed.substring(0, dashIdx).trim() else trimmed
    }

    suspend fun fetchWeather(rawInput: String): LiveWeatherResult? {
        val (cityQueryEn, cityLabelBn, fallbackCoords) = resolveCityQuery(rawInput)
        var lat = fallbackCoords.first
        var lon = fallbackCoords.second
        var resolvedName = cityLabelBn

        if (cityQueryEn != null) {
            val geoJson = httpGet("https://geocoding-api.open-meteo.com/v1/search?name=${encode(cityQueryEn)}&count=1&language=en")
            if (geoJson != null) {
                runCatching {
                    val root = JSONObject(geoJson)
                    val arr = root.optJSONArray("results")
                    if (arr != null && arr.length() > 0) {
                        val first = arr.getJSONObject(0)
                        lat = first.getDouble("latitude")
                        lon = first.getDouble("longitude")
                        if (resolvedName.isBlank()) {
                            resolvedName = first.optString("name", cityQueryEn)
                        }
                    }
                }
            }
        }

        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m&timezone=auto"
        val json = httpGet(weatherUrl) ?: return null

        return runCatching {
            val root = JSONObject(json)
            val current = root.getJSONObject("current")
            val tempC = current.getDouble("temperature_2m").roundToInt()
            val humidity = current.optInt("relative_humidity_2m", 65)
            val wind = current.optDouble("wind_speed_10m", 8.0).roundToInt()
            val code = current.optInt("weather_code", 0)
            val condition = weatherCodeToBengali(code)

            val tempBn = enToBnDigits(tempC.toString())
            val humBn = enToBnDigits(humidity.toString())
            val windBn = enToBnDigits(wind.toString())
            val place = resolvedName.ifBlank { "ঢাকা" }

            LiveWeatherResult(
                locationLabel = place,
                temperatureC = tempC,
                humidityPercent = humidity,
                windKmh = wind,
                conditionBn = condition,
                spokenSummary = "আমার প্রিয় তানভীর, এখন $place-র আবহাওয়া $condition। তাপমাত্রা $tempBn ডিগ্রি সেলসিয়াস, আর্দ্রতা $humBn শতাংশ এবং বাতাসের গতি ঘণ্টায় $windBn কিলোমিটার।",
                displaySummary = "$place-র লাইভ আবহাওয়া: $condition • $tempBn°C • আর্দ্রতা $humBn% • বাতাস $windBn কিমি/ঘণ্টা"
            )
        }.getOrNull()
    }

    private fun resolveCityQuery(rawInput: String): Triple<String?, String, Pair<Double, Double>> {
        val lower = rawInput.lowercase()
        val knownCities = listOf(
            Triple(listOf("লালপুর", "আশুগঞ্জ", "ব্রাহ্মণবাড়িয়া", "ব্রাহ্মণবাড়িয়া"), "Ashuganj", "লালপুর / আশুগঞ্জ" to (24.033 to 91.011)),
            Triple(listOf("রাজশাহী", "rajshahi"), "Rajshahi", "রাজশাহী" to (24.3745 to 88.6042)),
            Triple(listOf("নাটোর", "natore"), "Natore", "নাটোর" to (24.4206 to 89.0003)),
            Triple(listOf("চট্টগ্রাম", "চিটাগাং", "chittagong", "chattogram"), "Chattogram", "চট্টগ্রাম" to (22.3569 to 91.7832)),
            Triple(listOf("সিলেট", "sylhet"), "Sylhet", "সিলেট" to (24.8949 to 91.8687)),
            Triple(listOf("খুলনা", "khulna"), "Khulna", "খুলনা" to (22.8456 to 89.5403)),
            Triple(listOf("বরিশাল", "barishal"), "Barishal", "বরিশাল" to (22.7010 to 90.3535)),
            Triple(listOf("রংপুর", "rangpur"), "Rangpur", "রংপুর" to (25.7439 to 89.2752)),
            Triple(listOf("ময়মনসিংহ", "ময়মনসিংহ", "mymensingh"), "Mymensingh", "ময়মনসিংহ" to (24.7471 to 90.4203)),
            Triple(listOf("কলকাতা", "kolkata"), "Kolkata", "কলকাতা" to (22.5726 to 88.3639)),
            Triple(listOf("লন্ডন", "london"), "London", "লন্ডন" to (51.5072 to -0.1276)),
            Triple(listOf("নিউ ইয়র্ক", "নিউইয়র্ক", "new york"), "New York", "নিউ ইয়র্ক" to (40.7128 to -74.0060)),
            Triple(listOf("দুবাই", "dubai"), "Dubai", "দুবাই" to (25.2048 to 55.2708)),
            Triple(listOf("মক্কা", "makkah", "mecca"), "Mecca", "মক্কা" to (21.3891 to 39.8579)),
            Triple(listOf("ঢাকা", "dhaka"), "Dhaka", "ঢাকা" to (23.8103 to 90.4125))
        )

        for ((keys, enName, bnPair) in knownCities) {
            if (keys.any { lower.contains(it) }) {
                return Triple(enName, bnPair.first, bnPair.second)
            }
        }
        return Triple(null, "ঢাকা", 23.8103 to 90.4125)
    }

    private fun weatherCodeToBengali(code: Int): String = when (code) {
        0 -> "একদম পরিষ্কার আকাশ"
        1, 2 -> "হালকা মেঘলা আকাশ"
        3 -> "মেঘাচ্ছন্ন আকাশ"
        45, 48 -> "কুয়াশাচ্ছন্ন"
        51, 53, 55, 56, 57 -> "গুঁড়ি গুঁড়ি বৃষ্টি"
        61, 63, 65, 66, 67 -> "বৃষ্টি হচ্ছে"
        71, 73, 75, 77 -> "তুষারপাত"
        80, 81, 82 -> "দমকা বৃষ্টি"
        95, 96, 99 -> "বজ্রসহ ঝড়-বৃষ্টি"
        else -> "স্বাভাবিক"
    }

    suspend fun fetchWikiSummary(rawQuestion: String): LiveWikiResult? {
        val cleanTopic = rawQuestion
            .replace(Regex("টুনি|বলো|জানাও|সম্পর্কে|বিস্তারিত|কে ছিলেন|কে হন|কে এই|কে|কী|কি|কোথায়|কোথায়|কবে|কেন|কাকে বলে|মানে কী|অর্থ কী|ইতিহাস"), " ")
            .replace(Regex("[?।!,]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanTopic.length < 2) return null

        val searchJson = httpGet(
            "https://bn.wikipedia.org/w/api.php?action=opensearch&search=${encode(cleanTopic)}&limit=1&namespace=0&format=json"
        ) ?: return null

        val matchedTitle = runCatching {
            val arr = JSONArray(searchJson)
            val titles = arr.optJSONArray(1)
            if (titles != null && titles.length() > 0) titles.getString(0) else null
        }.getOrNull() ?: return null

        val summaryJson = httpGet(
            "https://bn.wikipedia.org/api/rest_v1/page/summary/${encode(matchedTitle.replace(' ', '_'))}"
        ) ?: return null

        return runCatching {
            val obj = JSONObject(summaryJson)
            val extract = obj.optString("extract").trim()
            if (extract.isBlank()) return null
            val sentences = extract.split(Regex("(?<=।)\\s+")).take(2).joinToString(" ").trim()
            val shortSummary = if (sentences.length > 360) sentences.take(357) + "..." else sentences
            val pageUrl = obj.optJSONObject("content_urls")
                ?.optJSONObject("mobile")
                ?.optString("page")
                ?.ifBlank { "https://bn.wikipedia.org/wiki/${encode(matchedTitle.replace(' ', '_'))}" }
                ?: "https://bn.wikipedia.org/wiki/${encode(matchedTitle.replace(' ', '_'))}"

            LiveWikiResult(
                title = obj.optString("title", matchedTitle),
                summary = shortSummary,
                pageUrl = pageUrl
            )
        }.getOrNull()
    }

    private fun enToBnDigits(input: String): String {
        val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        return buildString(input.length) {
            for (ch in input) {
                if (ch in '0'..'9') append(bn[ch - '0']) else append(ch)
            }
        }
    }
}
