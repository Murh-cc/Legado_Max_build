package io.legado.app.model

import org.json.JSONArray
import org.json.JSONObject

data class AudioTrackInfo(
    val title: String = "",
    val url: String = "",
    val cover: String = ""
)

/**
 * 直链音频播放列表，供内置音频播放器复用。
 * 支持直接传入 tracks 数组，或 { title, cover, tracks: [...] }。
 */
data class AudioPlayInfo(
    val title: String = "",
    val cover: String = "",
    val tracks: List<AudioTrackInfo> = emptyList()
) {
    companion object {
        fun parse(raw: String): AudioPlayInfo? {
            val text = raw.trim()
            if (text.isEmpty()) return null
            val tracks = mutableListOf<AudioTrackInfo>()
            var title = ""
            var cover = ""
            if (text.startsWith("[")) {
                val array = runCatching { JSONArray(text) }.getOrNull() ?: return null
                parseTracks(array, tracks)
            } else if (text.startsWith("{")) {
                val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
                title = stringOf(obj, "title", "name", "album").orEmpty()
                cover = stringOf(obj, "cover", "coverUrl", "image", "pic").orEmpty()
                val array = findArray(obj, "tracks", "list", "songs", "audios")
                if (array != null) {
                    parseTracks(array, tracks)
                } else {
                    val single = parseTrack(obj)
                    if (single != null) tracks.add(single)
                }
            } else {
                return null
            }
            if (tracks.isEmpty()) return null
            return AudioPlayInfo(title, cover, tracks)
        }

        private fun parseTracks(array: JSONArray, result: MutableList<AudioTrackInfo>) {
            for (i in 0 until array.length()) {
                when (val value = array.opt(i)) {
                    is JSONObject -> parseTrack(value)?.let { result.add(it) }
                    is String -> if (value.isNotBlank()) {
                        result.add(AudioTrackInfo("第${i + 1}首", value.trim()))
                    }
                }
            }
        }

        private fun parseTrack(obj: JSONObject): AudioTrackInfo? {
            val url = stringOf(obj, "url", "src", "link", "playUrl")?.takeIf { it.isNotBlank() }
                ?: return null
            val title = stringOf(obj, "title", "name")?.takeIf { it.isNotBlank() } ?: "音频"
            val cover = stringOf(obj, "cover", "coverUrl", "image", "pic").orEmpty()
            return AudioTrackInfo(title, url, cover)
        }

        private fun findArray(obj: JSONObject, vararg keys: String): JSONArray? {
            for (key in keys) {
                if (!obj.has(key) || obj.isNull(key)) continue
                val value = obj.opt(key)
                if (value is JSONArray) return value
            }
            return null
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
    }
}
