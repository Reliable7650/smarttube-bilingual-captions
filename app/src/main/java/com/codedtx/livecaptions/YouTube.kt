package com.codedtx.livecaptions

import android.util.Log
import com.codedtx.livecaptions.caption.LiveCaptions
import com.codedtx.livecaptions.caption.Track
import com.codedtx.livecaptions.caption.Tracks
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object YouTube {
    private fun read(url: String, body: String? = null): String {
        val target = URL(url)
        require(target.protocol == "https" && (target.host == "www.youtube.com" || target.host.endsWith(".googlevideo.com")))
        val connection = target.openConnection() as HttpURLConnection
        try {
            connection.useCaches = false
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 4000
            connection.readTimeout = 5000
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray()) }
            }
            check(connection.responseCode == 200)
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    fun load(id: String, publish: (Track) -> Unit): Boolean {
        val request = JSONObject("""{"context":{"client":{"clientName":"ANDROID","clientVersion":"20.10.38"}}}""")
            .put("videoId", id)
        val data = JSONObject(read("https://www.youtube.com/youtubei/v1/player", request.toString()))
        val video = data.getJSONObject("videoDetails")
        check(video.getString("videoId") == id)
        val tracks = data.optJSONObject("captions")?.optJSONObject("playerCaptionsTracklistRenderer")
        if (video.optBoolean("isLive")) {
            val master = data.optJSONObject("streamingData")?.optString("hlsManifestUrl").orEmpty()
            if (master.isNotEmpty()) {
                try {
                    val subtitles = Tracks.subtitleList(read(master), master)
                    if (subtitles != null && live(subtitles.first, subtitles.second, publish)) return true
                } catch (_: InterruptedException) {
                    return false
                } catch (e: Exception) {
                    Log.w("SmartCaptions", "Live captions unavailable: ${e.javaClass.simpleName}")
                }
            }
        }
        if (tracks == null) return false
        for (entry in Tracks.candidates(tracks)) {
            if (Thread.currentThread().isInterrupted) return false
            val original = entry.getString("baseUrl")
            val url = if ("&fmt=" in original) original.replace(Regex("&fmt=[^&]*"), "&fmt=json3") else "$original&fmt=json3"
            val auto = Tracks.automatic(entry)
            try {
                val cues = Tracks.video(JSONObject(read(url)).getJSONArray("events"), auto)
                if (cues.isEmpty()) continue
                val language = entry.getString("languageCode").substringBefore('-')
                publish(Track(language, if (auto) "YouTube 自动字幕" else "YouTube 原生字幕", cues))
                return true
            } catch (e: Exception) {
                Log.w("SmartCaptions", "Subtitle track unavailable: ${e.javaClass.simpleName}")
            }
        }
        return false
    }

    private fun live(language: String, playlist: String, publish: (Track) -> Unit): Boolean {
        val captions = LiveCaptions()
        var last = -1L
        var failures = 0
        var lastChange = System.currentTimeMillis()
        while (!Thread.currentThread().isInterrupted) {
            try {
                val parts = Tracks.playlist(read(playlist), playlist)
                if (parts.isEmpty()) return false
                val before = last
                for (part in parts) {
                    if (Thread.currentThread().isInterrupted) return false
                    if (part.sequence <= last) continue
                    val text = read(part.url)
                    if (text.startsWith("WEBVTT")) captions.append(part.time, text)
                    last = part.sequence
                }
                val now = System.currentTimeMillis()
                if (last != before) {
                    lastChange = now
                    val cues = captions.snapshot(now)
                    if (cues.isNotEmpty()) publish(Track(language, "YouTube 直播字幕", cues, live = true))
                }
                if (now - lastChange > 16000 || now - captions.lastEnd > 45000) return false
                failures = 0
            } catch (e: Exception) {
                if (++failures >= 3) throw e
            }
            Thread.sleep(3000)
        }
        return false
    }
}
