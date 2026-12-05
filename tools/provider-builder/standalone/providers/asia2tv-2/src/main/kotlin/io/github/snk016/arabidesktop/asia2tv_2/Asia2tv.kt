package io.github.snk016.arabidesktop.asia2tv_2

import android.util.Log
import com.lagradost.cloudstream3.*
import com.lagradost.cloudstream3.utils.ExtractorLink
import com.lagradost.cloudstream3.utils.ExtractorLinkType
import com.lagradost.cloudstream3.utils.newExtractorLink
import com.lagradost.cloudstream3.utils.loadExtractor
import com.lagradost.cloudstream3.utils.Qualities
import com.lagradost.cloudstream3.utils.M3u8Helper
import com.lagradost.cloudstream3.utils.getQualityFromName
import org.jsoup.nodes.Element
import org.json.JSONObject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import kotlinx.coroutines.CancellationException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

class Asia2tvProvider : MainAPI() {
    override var mainUrl = "https://ww1.asia2tv.pw"
    override var name = "Asia2TV 2 (3arabi Desktop)"
    override val hasMainPage = true
    override var lang = "ar"
    override val supportedTypes = setOf(TvType.AsianDrama, TvType.TvSeries, TvType.Movie)

    private fun resolveHttp(base: String, value: String): String? {
        val reference = value.trim()
        if (reference.isEmpty() || reference.startsWith('#')) return null
        return base.toHttpUrlOrNull()?.resolve(reference)
            ?.takeIf { it.username.isEmpty() && it.password.isEmpty() }
            ?.toString()
    }

    private fun poster(img: Element?, page: String): String? =
        img?.let { resolveHttp(page, it.attr("data-src")) ?: resolveHttp(page, it.attr("src")) }

    private fun Element.link(page: String): String? = resolveHttp(page, attr("href"))

    private fun isMovieDetail(doc: Element): Boolean =
        doc.select(".info-detail-single li").any { row ->
            row.selectFirst("span")?.text()?.trim()?.trimEnd(':') == "عدد الحلقات" &&
                row.ownText().trim() == "فيلم"
        }

    override suspend fun getMainPage(page: Int, request: MainPageRequest): HomePageResponse {
        val urls = listOf(
            Pair("$mainUrl/category/asian-drama/", "الدراما الآسيوية"),
            Pair("$mainUrl/category/asian-drama/korean/", "دراما كورية"),
            Pair("$mainUrl/category/asian-drama/japanese/", "دراما يابانية"),
            Pair("$mainUrl/category/asian-movies/", "أفلام آسيوية"),
            Pair("$mainUrl/completed-dramas/", "دراما مكتملة")
        )

        val items = urls.amap { (url, name) ->
            val pageUrl = if (page > 1) "$url/page/$page/" else url
            val response = app.get(pageUrl)
            val soup = response.document
            val home = soup.select("div.box-item").mapNotNull {
                val a = it.selectFirst("div.postmovie-photo a") ?: return@mapNotNull null
                val title = a.attr("title")
                if (title.isBlank()) return@mapNotNull null
                val href = a.link(response.url) ?: return@mapNotNull null
                val posterUrl = poster(it.selectFirst("div.image img"), response.url)
                if (url.endsWith("/asian-movies/")) {
                    newMovieSearchResponse(title, href, TvType.Movie) {
                        this.posterUrl = posterUrl
                    }
                } else {
                    newTvSeriesSearchResponse(title, href, TvType.AsianDrama) {
                        this.posterUrl = posterUrl
                    }
                }
            }
            HomePageList(name, home)
        }
        return newHomePageResponse(items.filter { it.list.isNotEmpty() })
    }

    override suspend fun search(query: String): List<SearchResponse> {
        val url = "$mainUrl/?s=$query"
        val response = app.get(url)
        val document = response.document
        return document.select("div.box-item").mapNotNull {
            val a = it.selectFirst("div.postmovie-photo a") ?: return@mapNotNull null
            val title = a.attr("title")
            if (title.isBlank()) return@mapNotNull null
            val href = a.link(response.url) ?: return@mapNotNull null
            val posterUrl = poster(it.selectFirst("div.image img"), response.url)
            val type = if (href.contains("/category/asian-movies/")) TvType.Movie else TvType.TvSeries
            newMovieSearchResponse(title, href, type) {
                this.posterUrl = posterUrl
            }
        }
    }

    override suspend fun load(url: String): LoadResponse {
        val response = app.get(url)
        val soup = response.document

        val title = soup.selectFirst("h1 span.title")?.text()?.trim() ?: "Unknown"
        val poster = poster(soup.selectFirst("div.single-thumb-bg > img"), response.url)
            ?: soup.selectFirst("meta[property=og:image]")?.let { resolveHttp(response.url, it.attr("content")) }

        val plot = soup.selectFirst("div.getcontent p")?.text()?.trim()
        val tags = soup.select("div.box-tags a, li:contains(البلد) a").map { it.text() }
        val year = soup.select("div.post-date")?.last()?.text()?.toIntOrNull()
        val episodeElements = soup.select("div.loop-episode a")
        if (isMovieDetail(soup) || episodeElements.isEmpty()) {
            val watchUrl = episodeElements.firstNotNullOfOrNull { it.link(response.url) } ?: response.url
            return newMovieLoadResponse(title, url, TvType.Movie, watchUrl) {
                this.posterUrl = poster
                this.plot = plot
                this.tags = tags
                this.year = year
            }
        }
        val episodes = episodeElements.mapNotNull { element ->
            val href = element.link(response.url) ?: return@mapNotNull null
            val episodeName = element.selectFirst("div.titlepisode")?.text()?.trim()
            if (episodeName.isNullOrBlank()) return@mapNotNull null
            val episodeNumber = episodeName.filter { it.isDigit() }.toIntOrNull()

            newEpisode(href) {
                this.name = episodeName
                this.episode = episodeNumber
                this.posterUrl = poster
            }
        }.reversed()

        return newTvSeriesLoadResponse(title, url, TvType.TvSeries, episodes) {
            this.posterUrl = poster
            this.plot = plot
            this.tags = tags
            this.year = year
        }
    }

    private fun deobfuscatePacker(packed: String): String {
        try {
            val packerRegex = """eval\(function\(p,a,c,k,e,[rd]\)\{.*?\}\((['"])(.*?)\1\s*,\s*(\d+)\s*,\s*(\d+)\s*,\s*(['"])(.*?)\5\.split\(['"]\|['"]\)""".toRegex()
            val match = packerRegex.find(packed) ?: return ""
            val (_, p, aStr, cStr, _, kStr) = match.destructured
            val a = aStr.toIntOrNull() ?: return ""
            val c = cStr.toIntOrNull() ?: return ""
            val k = kStr.split('|')

            fun getBaseNString(num: Int, base: Int): String {
                val chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
                if (base <= 36) return num.toString(base)
                var n = num
                var res = ""
                while (n > 0) {
                    res = chars[n % base] + res
                    n /= base
                }
                return if (res.isEmpty()) "0" else res
            }

            val dict = mutableMapOf<String, String>()
            for (i in 0 until c) {
                val key = getBaseNString(i, a)
                val value = if (i < k.size && k[i].isNotEmpty()) k[i] else key
                dict[key] = value
            }

            val wordRegex = """\b\w+\b""".toRegex()
            return wordRegex.replace(p) { matchResult ->
                val word = matchResult.value
                dict[word] ?: word
            }
        } catch (e: Exception) {
            return ""
        }
    }

    private fun extractLogic(htmlText: String): String {
        try {
            val startMarker = "eval(function(p,a,c,k,e,d)"
            val startIdx = htmlText.indexOf(startMarker)
            if (startIdx != -1) {
                val endMarker = ".split('|')))"
                val endIdx = htmlText.indexOf(endMarker, startIdx)
                if (endIdx != -1) {
                    val packedJs = htmlText.substring(startIdx, endIdx + endMarker.length)
                    val unpacked = deobfuscatePacker(packedJs)
                    if (unpacked.isNotEmpty()) {
                        return unpacked
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(name, "Could not parse media response.")
        }
        return htmlText
    }

    private fun findVideoLinks(text: String): List<String> {
        val found = LinkedHashSet<String>()
        Regex("""var\s+links\s*=\s*(\{[^;]+\})""").find(text)?.groupValues?.get(1)?.let { rawJson ->
            runCatching {
                val obj = JSONObject(rawJson)
                for (k in listOf("hls4", "hls2", "hls3", "hls", "file")) {
                    val l = obj.optString(k).trim().replace("\\/", "/")
                    if (l.startsWith("http")) found.add(l)
                }
            }
        }
        Regex("""getElementById\(['"][^'"]+['"]\)\.innerHTML\s*=\s*['"]([^'"]+)['"]\s*\+\s*\(?['"]([^'"]+)['"]\)?""").find(text)?.let { m ->
            var direct = m.groupValues[1] + m.groupValues[2]
            if (direct.startsWith("//")) direct = "https:$direct"
            if (!direct.contains("&stream=")) direct += "&stream=1"
            found.add(direct)
        }
        val fileRegex = """(?:file|sources)\s*[:=]\s*\[?["']([^"']+)["']\]?""".toRegex()
        fileRegex.findAll(text).forEach { m ->
            val l = m.groupValues[1].trim().replace("\\/", "/")
            if (l.startsWith("http")) found.add(l)
        }
        val m3u8Regex = """(https?://[^\s"\'<>]+?\.m3u8[^\s"\'<>?]*(?:\?[^\s"\'<>]*)?)""".toRegex()
        m3u8Regex.findAll(text).forEach { m ->
            found.add(m.groupValues[1].trim().replace("\\/", "/"))
        }

        return found.toList()
    }

    /**
     * استنتاج الجودة من مسار الرابط
     */
    private fun parseQualityFromUrl(url: String): Pair<Int, String> {
        val lower = url.lowercase()
        return when {
            lower.contains("2160") || lower.contains("4k") -> Pair(Qualities.P2160.value, "4K")
            lower.contains("1440") || lower.contains("2k") -> Pair(Qualities.P1440.value, "2K")
            lower.contains("1080") || lower.contains("fhd") -> Pair(Qualities.P1080.value, "1080p")
            lower.contains("720") || lower.contains("hd") -> Pair(Qualities.P720.value, "720p")
            lower.contains("480") || lower.contains("sd") -> Pair(Qualities.P480.value, "480p")
            lower.contains("360") -> Pair(Qualities.P360.value, "360p")
            else -> {
                val q = getQualityFromName(lower)
                if (q > 0) Pair(q, "${q}p") else Pair(Qualities.P720.value, "720p")
            }
        }
    }

    override suspend fun loadLinks(
        data: String,
        isCasting: Boolean,
        subtitleCallback: (SubtitleFile) -> Unit,
        callback: (ExtractorLink) -> Unit
    ): Boolean {
        val entry = app.get(data)
        if (entry.code != 200) return false
        val entryPage = entry.document
        val directServers = entryPage.select("ul.server-list-menu li[data-server]")
        val watchUrl = if (directServers.isNotEmpty()) entry.url else {
            entryPage.selectFirst("div.loop-episode a.current[href]")?.link(entry.url)
                ?: entryPage.selectFirst("a.watch_player[href]")?.link(entry.url)
                ?: if (isMovieDetail(entryPage)) {
                    entryPage.select("div.loop-episode a[href]").firstNotNullOfOrNull { it.link(entry.url) }
                } else null
        } ?: return false

        val watch = if (watchUrl == entry.url) entry else app.get(watchUrl)
        if (watch.code != 200) return false
        val resolvedServerPageUrl = watch.url
        val servers = watch.document.select("ul.server-list-menu li[data-server]")
        val emittedUrls = Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>())

        val deduplicatedCallback: (ExtractorLink) -> Unit = { link ->
            val cleanUrl = link.url.trim()
            if (emittedUrls.add(cleanUrl)) {
                callback(link)
            }
        }

        coroutineScope {
            servers.map { server ->
                async {
                    val serverUrl = resolveHttp(resolvedServerPageUrl, server.attr("data-server")) ?: return@async
                    try {
                        loadExtractor(serverUrl, resolvedServerPageUrl, subtitleCallback, deduplicatedCallback)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        Log.w(name, "Hosted extractor failed.")
                    }
                    try {
                        val uri = serverUrl.toHttpUrlOrNull() ?: return@async
                        val domain = uri.newBuilder().encodedPath("/").query(null).fragment(null).build().toString()
                        val serverName = uri.host.removePrefix("www.").substringBefore(".")

                        val serverResponse = app.get(
                            serverUrl,
                            headers = mapOf(
                                "Referer" to resolvedServerPageUrl,
                                "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                            )
                        )

                        if (serverResponse.code == 200) {
                            val content = extractLogic(serverResponse.text)
                            val videoLinks = findVideoLinks(content)

                            for (videoLink in videoLinks) {
                                val finalVideoUrl = resolveHttp(serverResponse.url, videoLink) ?: continue
                                if (emittedUrls.contains(finalVideoUrl.trim())) continue

                                val mediaPath = finalVideoUrl.toHttpUrlOrNull()?.encodedPath.orEmpty().lowercase()
                                val isHls = mediaPath.endsWith(".m3u8") || mediaPath.endsWith(".txt")
                                val verifyHeaders = mapOf(
                                    "Referer" to domain,
                                    "Origin" to domain.removeSuffix("/"),
                                    "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
                                )

                                val check = app.get(
                                    url = finalVideoUrl,
                                    headers = verifyHeaders,
                                    timeout = 10
                                )

                                if (check.code == 200) {
                                    if (isHls) {
                                        val m3u8Links = runCatching {
                                            M3u8Helper.generateM3u8(
                                                source = name,
                                                streamUrl = finalVideoUrl,
                                                referer = domain,
                                                headers = verifyHeaders,
                                                name = serverName
                                            )
                                        }.getOrNull()

                                        if (!m3u8Links.isNullOrEmpty()) {
                                            m3u8Links.forEach { hlsLink ->
                                                deduplicatedCallback(hlsLink)
                                            }
                                        } else {
                                            val (qualityVal, qualityName) = parseQualityFromUrl(finalVideoUrl)
                                            deduplicatedCallback(
                                                newExtractorLink(
                                                    source = name,
                                                    name = "$serverName $qualityName".trim(),
                                                    url = finalVideoUrl,
                                                    type = ExtractorLinkType.M3U8
                                                ) {
                                                    this.referer = domain
                                                    this.quality = qualityVal
                                                    this.headers = verifyHeaders
                                                }
                                            )
                                        }
                                    } else {
                                        val (qualityVal, qualityName) = parseQualityFromUrl(finalVideoUrl)
                                        deduplicatedCallback(
                                            newExtractorLink(
                                                source = name,
                                                name = "$serverName [$qualityName]",
                                                url = finalVideoUrl,
                                                type = ExtractorLinkType.VIDEO
                                            ) {
                                                this.referer = domain
                                                this.quality = qualityVal
                                                this.headers = verifyHeaders
                                            }
                                        )
                                    }
                                    break
                                }
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        Log.e(name, "Could not fetch media source.")
                    }
                }
            }.awaitAll()
        }

        return emittedUrls.isNotEmpty()
    }
}
