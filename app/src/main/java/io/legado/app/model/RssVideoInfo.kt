package io.legado.app.model

import io.legado.app.utils.NetworkUtils
import org.json.JSONArray
import org.json.JSONObject

data class RssVideoSource(
    val name: String = "",
    var url: String = ""
)

data class RssVideoEpisode(
    val title: String = "",
    val sources: List<RssVideoSource> = emptyList()
)

/**
 * RSS 视频源通过 ruleContent 返回的结构化信息。
 *
 * 兼容旧源：ruleContent 直接返回一个 URL 时不会走到这里。
 * JSON 中 url/playUrl/hlsUrl 是当前播放地址，episodes 是可选集列表，
 * 每个 episode 里的 sources 是同一集的不同播放线路。
 */
data class RssVideoInfo(
    val title: String = "",
    val cover: String = "",
    val intro: String = "",
    val episodes: List<RssVideoEpisode> = emptyList(),
    var currentIndex: Int = 0,
    var currentSourceIndex: Int = 0,
    val directUrl: String = ""
) {
    fun currentEpisode(): RssVideoEpisode? = episodes.getOrNull(currentIndex)

    fun currentSource(): RssVideoSource? =
        currentEpisode()?.sources?.getOrNull(currentSourceIndex)

    fun currentUrl(): String? {
        return currentSource()?.url?.takeIf { it.isNotBlank() }
            ?: directUrl.takeIf { it.isNotBlank() }
    }

    fun hasMultipleSources(): Boolean = (currentEpisode()?.sources?.size ?: 0) > 1

    fun selectEpisode(index: Int): Boolean {
        if (index !in episodes.indices) return false
        currentIndex = index
        currentSourceIndex = 0
        return true
    }

    fun selectSource(index: Int): Boolean {
        val sources = currentEpisode()?.sources ?: return false
        if (index !in sources.indices) return false
        currentSourceIndex = index
        return true
    }

    companion object {
        fun parse(raw: String, baseUrl: String? = null): RssVideoInfo? {
            val text = raw.trim()
            if (!text.startsWith("{")) return null
            val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null

            val title = stringOf(obj, "title", "name", "videoTitle").orEmpty()
            val cover = stringOf(obj, "cover", "coverUrl", "image", "pic").orEmpty()
            val intro = stringOf(obj, "intro", "description", "desc", "introHtml").orEmpty()
            val directUrl = absolute(
                stringOf(obj, "url", "playUrl", "videoUrl", "hlsUrl", "src"),
                baseUrl
            )

            val episodes = mutableListOf<RssVideoEpisode>()
            val episodeArray = findArray(obj, "episodes", "chapters", "videos")
            if (episodeArray != null) {
                for (i in 0 until episodeArray.length()) {
                    val episodeObj = episodeArray.optJSONObject(i) ?: continue
                    val episodeTitle = stringOf(episodeObj, "title", "name")
                        ?.takeIf { it.isNotBlank() } ?: "第${i + 1}集"
                    val sources = parseSources(episodeObj, baseUrl).toMutableList()
                    if (sources.isEmpty()) {
                        absolute(
                            stringOf(episodeObj, "url", "playUrl", "videoUrl", "hlsUrl", "src"),
                            baseUrl
                        )?.let { url ->
                            if (url.isNotBlank()) sources.add(RssVideoSource("默认", url))
                        }
                    }
                    if (sources.isNotEmpty()) {
                        episodes.add(RssVideoEpisode(episodeTitle, sources))
                    }
                }
            }

            if (episodes.isEmpty()) {
                val topSources = parseSources(obj, baseUrl)
                if (topSources.isNotEmpty()) {
                    episodes.add(RssVideoEpisode(title.ifBlank { "默认" }, topSources))
                }
            }

            if (episodes.isEmpty() && directUrl.isNullOrBlank()) return null

            var currentIndex = intOf(obj, "currentIndex", "index", "episodeIndex", "currentEpisode") ?: 0
            var sourceIndex = intOf(obj, "sourceIndex", "lineIndex", "currentSource") ?: 0

            if (episodes.isNotEmpty()) {
                currentIndex = currentIndex.coerceIn(0, episodes.lastIndex)
                val episode = episodes[currentIndex]
                val sources = episode.sources.toMutableList()
                if (!directUrl.isNullOrBlank()) {
                    val found = sources.indexOfFirst { it.url == directUrl }
                    if (found >= 0) {
                        sourceIndex = found
                    } else {
                        sources.add(0, RssVideoSource("当前", directUrl))
                        sourceIndex = 0
                        episodes[currentIndex] = episode.copy(sources = sources)
                    }
                }
                if (episodes[currentIndex].sources.isNotEmpty()) {
                    sourceIndex = sourceIndex.coerceIn(0, episodes[currentIndex].sources.lastIndex)
                }
            } else {
                sourceIndex = 0
            }

            return RssVideoInfo(
                title = title,
                cover = cover,
                intro = intro,
                episodes = episodes,
                currentIndex = currentIndex,
                currentSourceIndex = sourceIndex,
                directUrl = directUrl.orEmpty()
            )
        }

        private fun parseSources(obj: JSONObject, baseUrl: String?): List<RssVideoSource> {
            for (key in listOf("sources", "urls", "lines", "playSources")) {
                if (!obj.has(key) || obj.isNull(key)) continue
                val value = obj.opt(key)
                when (value) {
                    is JSONArray -> return parseSourceArray(value, baseUrl)
                    is JSONObject -> return parseSourceObject(value, baseUrl)
                }
            }
            return emptyList()
        }

        private fun parseSourceArray(array: JSONArray, baseUrl: String?): List<RssVideoSource> {
            val result = mutableListOf<RssVideoSource>()
            for (i in 0 until array.length()) {
                when (val value = array.opt(i)) {
                    is JSONObject -> {
                        val name = stringOf(value, "name", "title", "label")
                            ?.takeIf { it.isNotBlank() } ?: "线路${i + 1}"
                        val url = absolute(
                            stringOf(value, "url", "src", "link", "playUrl"),
                            baseUrl
                        )
                        if (!url.isNullOrBlank()) result.add(RssVideoSource(name, url))
                    }
                    is String -> {
                        val url = absolute(value, baseUrl)
                        if (!url.isNullOrBlank()) {
                            result.add(RssVideoSource("线路${i + 1}", url))
                        }
                    }
                }
            }
            return result
        }

        private fun parseSourceObject(obj: JSONObject, baseUrl: String?): List<RssVideoSource> {
            val result = mutableListOf<RssVideoSource>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.opt(key)
                val url = when (value) {
                    is String -> absolute(value, baseUrl)
                    is JSONObject -> absolute(
                        stringOf(value, "url", "src", "link", "playUrl"),
                        baseUrl
                    )
                    else -> null
                }
                if (!url.isNullOrBlank()) {
                    result.add(RssVideoSource(key.ifBlank { "线路${result.size + 1}" }, url))
                }
            }
            return result
        }

        private fun stringOf(obj: JSONObject, vararg keys: String): String? {
            for (key in keys) {
                if (!obj.has(key) || obj.isNull(key)) continue
                val value = obj.opt(key)
                if (value is String && value.isNotBlank()) return value.trim()
                if (value is Number) return value.toString()
            }
            return null
        }

        private fun intOf(obj: JSONObject, vararg keys: String): Int? {
            for (key in keys) {
                if (!obj.has(key) || obj.isNull(key)) continue
                val value = obj.opt(key)
                if (value is Number) return value.toInt()
                if (value is String) return value.trim().toIntOrNull()
            }
            return null
        }

        private fun findArray(obj: JSONObject, vararg keys: String): JSONArray? {
            for (key in keys) {
                if (!obj.has(key) || obj.isNull(key)) continue
                val value = obj.opt(key)
                if (value is JSONArray) return value
            }
            return null
        }

        private fun absolute(url: String?, baseUrl: String?): String? {
            return url?.takeIf { it.isNotBlank() }?.let {
                NetworkUtils.getAbsoluteURL(baseUrl, it)
            }
        }
    }
}
