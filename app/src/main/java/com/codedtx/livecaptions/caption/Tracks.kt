package com.codedtx.livecaptions.caption

import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.time.OffsetDateTime

data class Cue(val start: Long, val end: Long, val text: String)
data class Track(val language: String, val source: String, val cues: List<Cue>, val live: Boolean = false)
data class StreamPart(val sequence: Long, val time: Long, val url: String)

private const val MIN_READ_MS = 1330L
fun readingTime(chinese: String) = (chinese.length * 1000L / 9).coerceIn(MIN_READ_MS, 7000L)

// A live player can catch up faster than real time. Do not hold through a seek.
fun Cue.keepOnScreen(position: Long, visibleFor: Long) =
    visibleFor < MIN_READ_MS && position >= start && position < end + 700

private val ending = Regex("""[.?!。！？]["'”）)]?$""")
private val abbreviation = Regex("""(?:^|\s)(?:[a-z](?:\.[a-z])*|mr|mrs|ms|dr|prof|st|jr|sr|vs)\.$""", RegexOption.IGNORE_CASE)
fun sentenceEnd(text: String) = ending.containsMatchIn(text) && !abbreviation.containsMatchIn(text)

object Tracks {
    private val spaces = Regex("\\s+")
    private val translated = Regex("[?&]tlang=")
    private val tag = Regex("<[^>]*>")
    private val stamp = Regex("""(\d+):(\d\d):(\d\d)\.(\d\d\d)""")
    private val uri = Regex("""URI="([^"]+)"""")
    private val language = Regex("""LANGUAGE="([^"]+)"""")
    private val boundary = Regex("""[.?!]["'”)]?\s+|[。！？][”）]?\s*""")
    private val music = Regex("""\[(?:音楽|음악|music)]""", RegexOption.IGNORE_CASE)

    fun automatic(t: JSONObject) = t.optString("kind") == "asr" || t.optString("vssId").startsWith("a.")

    fun candidates(renderer: JSONObject): List<JSONObject> {
        val tracks = renderer.optJSONArray("captionTracks") ?: return emptyList()
        val all = (0 until tracks.length()).map { tracks.getJSONObject(it) }
        val original = renderer.optJSONArray("audioTracks")
            ?.optJSONObject(renderer.optInt("defaultAudioTrackIndex", 0))
            ?.optString("audioTrackId").orEmpty().substringBefore('.').substringBefore('-')
        val speech = all.firstOrNull { automatic(it) }?.optString("languageCode")?.substringBefore('-')
        val other = original.ifEmpty { speech.orEmpty() }
        val originalAuto = original.isNotEmpty() && all.any {
            automatic(it) && it.optString("languageCode").substringBefore('-') == original
        }
        return all.filter { t ->
            val url = t.optString("baseUrl")
            val lang = t.optString("languageCode").substringBefore('-')
            val supported = lang == "en" || (lang in listOf("ja", "ko") &&
                (lang == other || (other.isEmpty() && all.size == 1)))
            supported && url.isNotEmpty() && !translated.containsMatchIn(url) &&
                !url.contains("variant=timing-optimized") && !(originalAuto && automatic(t) && original != lang)
        }.sortedBy { (if (it.optString("languageCode").substringBefore('-') == "en") 0 else 2) +
            (if (automatic(it)) 1 else 0) }
    }

    fun video(events: JSONArray, auto: Boolean): List<Cue> {
        val lines = mutableListOf<Cue>()
        for (i in 0 until events.length()) {
            val event = events.getJSONObject(i)
            val parts = event.optJSONArray("segs") ?: continue
            val raw = buildString {
                for (j in 0 until parts.length()) append(parts.getJSONObject(j).optString("utf8"))
            }
            val text = (if (auto) raw.replace(music, "") else raw).replace(spaces, " ").trim()
            if (text.isEmpty() || !event.has("tStartMs")) continue
            val start = event.getLong("tStartMs")
            val end = start + event.optLong("dDurationMs", 3000).coerceAtLeast(1)
            lines.add(Cue(start, end, text))
        }
        val clipped = mutableListOf<Cue>()
        for (line in lines.sortedBy { it.start }) {
            val prev = clipped.lastOrNull()
            if (prev != null && line.start <= prev.end && line.text.startsWith(prev.text, ignoreCase = true) &&
                (prev.start == line.start || (prev.text.length >= 3 && line.text.length > prev.text.length))) {
                clipped[clipped.lastIndex] = prev.copy(end = maxOf(prev.end, line.end), text = line.text)
            } else if (prev != null && prev.start == line.start) {
                val text = if (prev.text.startsWith(line.text)) prev.text else prev.text + " " + line.text
                clipped[clipped.lastIndex] = prev.copy(end = maxOf(prev.end, line.end), text = text)
            } else {
                if (prev != null && prev.end > line.start) clipped[clipped.lastIndex] = prev.copy(end = line.start)
                clipped.add(line)
            }
        }
        return join(clipped, splitRows = auto)
    }

    // Rolling captions repeat the previous row while the next row is being written.
    fun appendVtt(lines: MutableList<Cue>, segmentStart: Long, vtt: String) {
        fun at(value: String): Long {
            val (hours, minutes, seconds, ms) = stamp.find(value)!!.destructured
            return segmentStart + ((hours.toLong() * 60 + minutes.toLong()) * 60 + seconds.toLong()) * 1000 + ms.toLong()
        }
        for (block in vtt.replace("\r", "").split("\n\n")) {
            val rows = block.lines()
            val i = rows.indexOfFirst { " --> " in it }
            if (i < 0) continue
            val start = at(rows[i].substringBefore(" --> "))
            val end = at(rows[i].substringAfter(" --> "))
            for (row in rows.drop(i + 1)) {
                val text = row.replace(tag, "").replace("&gt;", ">").replace("&lt;", "<")
                    .replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
                    .replace(spaces, " ").trim()
                if (text.isEmpty()) continue
                val last = lines.lastOrNull()
                if (last != null && last.end + 350 >= start) {
                    if (text.startsWith(last.text, ignoreCase = true)) {
                        lines[lines.lastIndex] = last.copy(end = maxOf(last.end, end), text = text)
                        continue
                    }
                    if (lines.getOrNull(lines.lastIndex - 1)?.text == text) continue
                    if (start < last.end && last.text.startsWith(text, ignoreCase = true)) continue
                }
                lines.add(Cue(start, end, text))
            }
        }
    }

    fun join(lines: List<Cue>, splitRows: Boolean = true): List<Cue> {
        val result = mutableListOf<Cue>()
        fun add(line: Cue) {
            val text = line.text.removePrefix(">>").trim()
            if (text.isEmpty()) return
            val prev = result.lastOrNull()
            val short = prev != null && (line.start - prev.start < 1200 ||
                (line.end - line.start < 1100 && sentenceEnd(text)))
            val continues = prev != null && !sentenceEnd(prev.text) &&
                !prev.text.endsWith(':') && !prev.text.endsWith(';') &&
                !(prev.text.endsWith(',') && prev.end - prev.start >= 3000)
            val together = prev != null && !line.text.startsWith(">>") && line.start - prev.end < 550
            val fits = prev != null && prev.text.length + text.length < (if (short) 112 else 100) &&
                line.end - prev.start <= 7000
            if (prev != null && (line.start <= prev.start || (together && (continues || short) && fits))) {
                result[result.lastIndex] = Cue(prev.start, maxOf(prev.end, line.end), prev.text + " " + text)
            } else {
                // If the next row does not fit, carry the clause after the comma with it.
                if (prev != null && together && continues && !fits) {
                    val split = prev.text.lastIndexOf(", ") + 1
                    if (split > 0) {
                        val cut = prev.start + (prev.end - prev.start) * split / prev.text.length
                        val rest = prev.text.substring(split).trim() + " " + text
                        if (cut - prev.start >= 1330 && line.end - cut in 1330..7000 && rest.length <= 100) {
                            result[result.lastIndex] = Cue(prev.start, cut, prev.text.take(split))
                            result.add(Cue(cut, line.end, rest))
                            return
                        }
                    }
                }
                if (prev != null && prev.end > line.start) result[result.lastIndex] = prev.copy(end = line.start)
                result.add(line.copy(text = text))
            }
        }
        // A rolling row may contain the end of one sentence and the start of the next.
        for ((i, line) in lines.withIndex()) {
            val end = minOf(line.end, lines.getOrNull(i + 1)?.start ?: line.end)
            if (end <= line.start || !splitRows) {
                add(line)
                continue
            }
            var offset = 0
            var start = line.start
            for (match in boundary.findAll(line.text)) {
                val split = match.range.last + 1
                if (split == line.text.length) break
                val phrase = line.text.substring(offset, split).trim()
                if (!sentenceEnd(phrase)) continue
                val cut = line.start + (end - line.start) * split / line.text.length
                if (cut <= start || cut >= end) continue
                add(Cue(start, cut, phrase))
                offset = split
                start = cut
            }
            add(Cue(start, end, line.text.drop(offset)))
        }
        return result
    }

    fun subtitleList(master: String, base: String): Pair<String, String>? {
        val options = master.lineSequence().filter { it.startsWith("#EXT-X-MEDIA:") && "TYPE=SUBTITLES" in it }
            .mapNotNull { line ->
                val lang = language.find(line)?.groupValues?.get(1)?.substringBefore('-') ?: return@mapNotNull null
                val path = uri.find(line)?.groupValues?.get(1) ?: return@mapNotNull null
                if (lang !in listOf("en", "ja", "ko")) null else lang to URI(base).resolve(path).toString()
            }.toList()
        return options.firstOrNull { it.first == "en" } ?: options.singleOrNull()
    }

    fun playlist(body: String, base: String): List<StreamPart> {
        var next = -1L
        var start = -1L
        var duration = 0L
        val parts = mutableListOf<StreamPart>()
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:") -> next = line.substringAfter(':').toLong()
                line.startsWith("#EXT-X-PROGRAM-DATE-TIME:") -> start = OffsetDateTime.parse(line.substringAfter(':')).toInstant().toEpochMilli()
                line.startsWith("#EXTINF:") -> duration = (line.substringAfter(':').substringBefore(',').toDouble() * 1000).toLong()
                line.isNotEmpty() && !line.startsWith("#") && start > 0 && next >= 0 -> {
                    parts.add(StreamPart(next++, start, URI(base).resolve(line).toString()))
                    start += duration
                }
            }
        }
        return parts
    }
}
