package com.codedtx.livecaptions.caption

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class TracksTest {
    @Test fun preferEnglishAndKeepAutomaticAsBackup() {
        val renderer = JSONObject("""{"captionTracks":[
            {"languageCode":"en","kind":"asr","baseUrl":"auto"},
            {"languageCode":"en","baseUrl":"machine?tlang=en"},
            {"languageCode":"en-GB","baseUrl":"original"},
            {"languageCode":"en","baseUrl":"dub?variant=timing-optimized"},
            {"languageCode":"ja","baseUrl":"alternate"}
        ]}""")
        assertEquals(listOf("original", "auto"), Tracks.candidates(renderer).map { it.getString("baseUrl") })
    }

    @Test fun absentCaptionsAndAutomaticLanguages() {
        assertTrue(Tracks.candidates(JSONObject()).isEmpty())
        for (code in listOf("en", "ja", "ko")) {
            val item = JSONObject("""{"languageCode":"$code","vssId":"a.$code","baseUrl":"url"}""")
            assertTrue(Tracks.automatic(Tracks.candidates(JSONObject().put("captionTracks", JSONArray().put(item))).single()))
        }
    }

    @Test fun respectsNativeTimesAndBlankEvents() {
        val raw = JSONArray("""[{"tStartMs":0},{"tStartMs":400,"dDurationMs":1000,"segs":[{"utf8":"The first\nline."}]},
            {"tStartMs":800,"segs":[{"utf8":"\n"}]},{"tStartMs":2010,"dDurationMs":3800,"segs":[{"utf8":"Next."}]}]""")
        assertEquals(listOf(Cue(400, 1400, "The first line."), Cue(2010, 5810, "Next.")), Tracks.video(raw, false))
    }

    @Test fun groupsShortAutomaticFragmentsAndClipsOverlap() {
        val raw = JSONArray("""[{"tStartMs":40,"dDurationMs":4800,"segs":[{"utf8":"Who"},{"utf8":" is"}]},
            {"tStartMs":1200,"dDurationMs":3600,"segs":[{"utf8":"there?"}]},
            {"tStartMs":2500,"dDurationMs":2200,"segs":[{"utf8":"Nobody."}]}]""")
        assertEquals(listOf(Cue(40, 2500, "Who is there?"), Cue(2500, 4700, "Nobody.")), Tracks.video(raw,true))
    }

    @Test fun simultaneousRowsAndEmbeddedSoundLabel() {
        val rows = JSONArray("""[{"tStartMs":100,"segs":[{"utf8":"First."}]},
            {"tStartMs":100,"segs":[{"utf8":"Second."}]}]""")
        assertEquals("First. Second.", Tracks.video(rows, false).single().text)
        val jp = JSONArray("""[{"tStartMs":0,"segs":[{"utf8":"神奈川[音楽]県"}]}]""")
        assertEquals("神奈川県", Tracks.video(jp, true).single().text)
    }

    @Test fun splitRollingRowAtSentenceBoundary() {
        val grouped = Tracks.join(listOf(Cue(0, 1500, "SHE LIVES IN THE U.S. WITH"),
            Cue(1500, 3000, "A NEWBORN. HER HOME"),
            Cue(3000, 4500, "IS NEAR THE BEACH.")))
        assertEquals(listOf("SHE LIVES IN THE U.S. WITH A NEWBORN.", "HER HOME IS NEAR THE BEACH."), grouped.map { it.text })
        assertEquals(grouped.first().end, grouped.last().start)
    }

    @Test fun skipDubWhenSourceHasAutomaticCaptions() {
        val renderer = JSONObject("""{"audioTracks":[{"audioTrackId":"ko.4"}],"captionTracks":[
            {"languageCode":"en","kind":"asr","baseUrl":"dub"},
            {"languageCode":"ko","kind":"asr","baseUrl":"source"}
        ]}""")
        assertEquals("source", Tracks.candidates(renderer).single().getString("baseUrl"))
    }

    @Test fun liveMasterAndTiming() {
        val master = """#EXTM3U
#EXT-X-MEDIA:TYPE=AUDIO,LANGUAGE="en",URI="audio"
#EXT-X-MEDIA:URI="cc.m3u8",TYPE=SUBTITLES,LANGUAGE="en-US",NAME="en"
"""
        val base = "https://example.org/a/master.m3u8"
        assertEquals("en" to "https://example.org/a/cc.m3u8", Tracks.subtitleList(master, base))
        val segments = Tracks.playlist("""#EXTM3U
#EXT-X-MEDIA-SEQUENCE:75
#EXT-X-PROGRAM-DATE-TIME:2026-01-01T00:00:00.000+00:00
#EXTINF:5.005,
sub.vtt
#EXTINF:5.005,
next.vtt
""", base)
        assertEquals(76L, segments[1].sequence)
        assertEquals(5005L, segments[1].time - segments[0].time)
        assertEquals("https://example.org/a/next.vtt", segments[1].url)
    }

    @Test fun liveRollupSpansSegments() {
        val lines = mutableListOf<Cue>()
        Tracks.appendVtt(lines, 10000, """WEBVTT

00:00:00.000 --> 00:00:01.500
&gt;&gt; LET'S
BE<00:00:01.200><c>GIN.</c>

00:00:01.500 --> 00:00:02.000
BEGIN.
TOD
""")
        Tracks.appendVtt(lines, 12000, """WEBVTT

00:00:00.000 --> 00:00:01.300
BEGIN.
TODAY.
""")
        assertEquals(listOf("LET'S BEGIN.", "TODAY."), Tracks.join(lines).map { it.text })
    }

    @Test fun liveTimeContinuesPastStaleDurationAndFreezesOnPause() {
        val clock = PlaybackClock()
        clock.update(1000, 100000, 85000, 100000, 1f)
        val initial = clock.liveTime
        clock.update(16000, 115000, 100000, 100000, 1f)
        clock.update(20000, 119000, 100000, 100000, 0f)
        clock.update(25000, 124000, 119000, 100000, 1f)
        assertEquals(initial + 19000, clock.liveTime)
        clock.update(27000, 126000, 100000, 100000, 1f)
        assertEquals(initial + 21000, clock.liveTime)
    }

    @Test fun rollingUpdatesNeverPublishThePartialLine() {
        val live = LiveCaptions()
        fun push(start: Long, row: String) {
            live.append(start, "WEBVTT\n\n00:00:00.000 --> 00:00:01.000\n$row\n")
        }
        push(0, "How are you?")
        push(1000, "How are you? Today")
        push(2000, "How are you? Today it is raining.")
        assertTrue(live.snapshot(3000).isEmpty())
        push(3000, ">> Take your umbrella.")
        val first = live.snapshot(4000)
        assertEquals("How are you? Today it is raining.", first.joinToString(" ") { it.text })
        push(4000, ">> Take your umbrella.")
        assertEquals(first, live.snapshot(5000))
        push(5000, ">> Thanks.")
        assertEquals(first + Cue(3000, 5000, "Take your umbrella."), live.snapshot(6000))
        assertTrue(live.snapshot(130000).isEmpty())
    }

    @Test fun aSentenceAcrossSeveralRowsIsReleasedOnce() {
        val live = LiveCaptions()
        live.append(1000, "WEBVTT\n\n00:00:00.000 --> 00:00:01.800\nTHE STORM WILL\n")
        live.append(2800, "WEBVTT\n\n00:00:00.000 --> 00:00:01.800\nREACH THE COAST\n")
        assertTrue(live.snapshot(4600).isEmpty())
        live.append(4600, "WEBVTT\n\n00:00:00.000 --> 00:00:02.000\nTONIGHT.\n")
        live.append(6600, "WEBVTT\n\n00:00:00.000 --> 00:00:01.000\n>> THANK YOU.\n")
        assertEquals(listOf(Cue(1000, 6600, "THE STORM WILL REACH THE COAST TONIGHT.")), live.snapshot(7600))
    }

    @Test fun repeatedPrefixInVideoAndIntentionalRepetitionAfterGap() {
        val events = JSONArray("""[{"tStartMs":100,"dDurationMs":1400,"segs":[{"utf8":"How are you?"}]},
            {"tStartMs":1500,"dDurationMs":2000,"segs":[{"utf8":"How are you? Today"}]},
            {"tStartMs":2400,"dDurationMs":2100,"segs":[{"utf8":"How are you? Today it is raining."}]},
            {"tStartMs":7100,"dDurationMs":2000,"segs":[{"utf8":"How are you?"}]}]""")
        assertEquals(listOf("How are you?", "Today it is raining.", "How are you?"),
            Tracks.video(events, true).map { it.text })
    }

    @Test fun normalPunctuationAndReadingTime() {
        val phrases = Tracks.join(listOf(Cue(0, 6500, "Dr. Lee arrived. Is it raining? No, it is sunny.")))
        assertEquals(listOf("Dr. Lee arrived.", "Is it raining?", "No, it is sunny."), phrases.map { it.text })
        assertEquals(1330L, readingTime("好吗？"))
        assertEquals(2000L, readingTime("字".repeat(18)))
        assertEquals(7000L, readingTime("字".repeat(100)))
    }

    @Test fun longNewsSentenceCarriesTheUnfinishedClausePastTheComma() {
        val rows = Tracks.join(listOf(
            Cue(0, 5300, "The new report lists several changes for families, including help for their"),
            Cue(5300, 8500, "children during the school holidays.")
        ))
        assertEquals(listOf("The new report lists several changes for families,",
            "including help for their children during the school holidays."), rows.map { it.text })
        assertEquals(rows.first().end, rows.last().start)
    }

    @Test fun liveCatchUpUsesTimeActuallySeenAndRespectsSeek() {
        val line = Cue(1000, 3095, "A brief report.")
        assertTrue(line.keepOnScreen(3180, 792))
        assertTrue(line.keepOnScreen(3700, 1312))
        assertFalse(line.keepOnScreen(3720, 1330))
        assertFalse(line.keepOnScreen(13180, 792))
        assertFalse(line.keepOnScreen(500, 792))
    }
}
