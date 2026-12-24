package com.codedtx.livecaptions

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ComponentName
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadata
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import com.codedtx.livecaptions.audio.Pcm
import com.codedtx.livecaptions.audio.PlaybackCapture
import com.codedtx.livecaptions.caption.CaptionDisplay
import com.codedtx.livecaptions.caption.CaptionView
import com.codedtx.livecaptions.caption.Cue
import com.codedtx.livecaptions.caption.PlaybackClock
import com.codedtx.livecaptions.caption.Track
import com.codedtx.livecaptions.caption.keepOnScreen
import com.codedtx.livecaptions.caption.readingTime
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

class CaptionService : Service() {
    companion object {
        const val EXTRA_DISPLAY = "display"
        const val EXTRA_PLAYER = "player"
        var playerPackage = SMARTTUBE
            private set
        @Volatile var displayMode = CaptionDisplay.OFF
            private set
        val running get() = displayMode != CaptionDisplay.OFF
        var ccMenuVisible = false
        var settingsVisible = false
            set(visible) {
                field = visible
                if (!visible) settingsClosedAt = SystemClock.elapsedRealtime()
            }
        private var settingsClosedAt = 0L
        var mode = ""
            private set
    }

    private val main = Handler(Looper.getMainLooper())
    private val speechWorker = Executors.newSingleThreadExecutor()
    private val translations = Executors.newSingleThreadExecutor()
    private var projection: MediaProjection? = null
    private var audio: PlaybackCapture? = null
    private var overlay: FrameLayout? = null
    private lateinit var view: CaptionView
    private var current: Video? = null
    private var player: MediaController? = null
    private var checkedAt = 0L
    private var missingSince = 0L
    private var unavailable = false

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent, flags: Int, startId: Int): Int {
        val requested = intent.getStringExtra(EXTRA_DISPLAY)?.let(CaptionDisplay::valueOf) ?: CaptionDisplay.BILINGUAL
        if (running) {
            displayMode = requested
            view.displayMode = requested
            return START_NOT_STICKY
        }
        val grant = intent.getParcelableExtra<Intent>("grant")
            ?: run { stopSelf(); return START_NOT_STICKY }
        playerPackage = intent.getStringExtra(EXTRA_PLAYER) ?: SMARTTUBE
        startForeground(1, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        val capture = getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK, grant)
            ?: run { stopSelf(); return START_NOT_STICKY }
        capture.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() = stopSelf()
        }, main)
        projection = capture
        // Sony Android 10 requires the playback channel to start during the foreground grant.
        try {
            val uid = packageManager.getApplicationInfo(playerPackage, 0).uid
            audio = PlaybackCapture.open(capture, uid)
            audio!!.start()
        } catch (e: Exception) {
            audio?.release()
            audio = null
            Log.w("SmartCaptions", "Playback unavailable: ${e.javaClass.simpleName}")
        }
        view = CaptionView(this)
        view.displayMode = requested
        val root = FrameLayout(this)
        root.addView(view, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL
        ))
        getSystemService(WindowManager::class.java).addView(root, view.params)
        overlay = root
        displayMode = requested
        tick()
        return START_NOT_STICKY
    }

    private fun tick() {
        if (!running || projection == null) return
        val now = SystemClock.elapsedRealtime()
        if (now - checkedAt >= 800 || checkedAt == 0L) {
            checkedAt = now
            player = try {
                getSystemService(MediaSessionManager::class.java)
                    .getActiveSessions(ComponentName(this, PlaybackAccess::class.java))
                    .firstOrNull { it.packageName == playerPackage }
            } catch (_: SecurityException) { null }
        }
        val metadata = player?.metadata
        val id = metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)
        val state = player?.playbackState
        val settingsTransition = settingsVisible || (settingsClosedAt != 0L && now - settingsClosedAt < 4000L)
        val waitingForPlayer = settingsTransition && (state == null || id.isNullOrBlank())
        overlay?.visibility = if (settingsVisible || waitingForPlayer || ccMenuVisible) View.GONE else View.VISIBLE
        // SmartTube may briefly clear its media session while the settings window takes focus.
        if (waitingForPlayer) {
            main.postDelayed(::tick, 120)
            return
        }
        if (state == null || (id.isNullOrBlank() && state.state != PlaybackState.STATE_PLAYING)) {
            missingSince = 0
            if (current != null) change(null)
        } else if (id.isNullOrBlank()) {
            if (missingSince == 0L) missingSince = now
            if (current?.id?.isNotEmpty() == true) change(null)
            if (now - missingSince >= 4000 && current == null) change("")
        } else {
            missingSince = 0
            if (current?.id != id) change(id)
            val speed = if (state.state == PlaybackState.STATE_PLAYING) state.playbackSpeed else 0f
            val position = state.position + ((now - state.lastPositionUpdateTime).coerceAtLeast(0L) * speed).toLong()
            current?.update(now, position, metadata.getLong(MediaMetadata.METADATA_KEY_DURATION), speed, state.state)
        }
        main.postDelayed(::tick, 120)
    }

    private fun change(id: String?) {
        if (id == null) ccMenuVisible = false
        current?.close()
        view.clear()
        mode = "等待 SmartTube 播放"
        current = id?.let { Video(it) }
        current?.start()
    }

    private inner class Video(val id: String) {
        private val clock = PlaybackClock()
        private var reader: Thread? = null
        private var track: Track? = null
        private var displayed: Cue? = null
        private var displayedAt = 0L
        private val cache = LinkedHashMap<Cue, String>()
        private var busy = false
        @Volatile var closed = false
            private set
        private var translation: Thread? = null
        private val pending = ArrayBlockingQueue<String>(2)

        fun start() {
            if (id.isEmpty()) return local()
            mode = "正在查找 YouTube 字幕"
            reader = thread(name = "YouTube captions") {
                try {
                    if (YouTube.load(id) { value ->
                        main.post {
                            if (!closed) {
                                if (translation != null) return@post
                                if (track?.source != value.source) {
                                    val language = when (value.language) { "ja" -> "日语"; "ko" -> "韩语"; else -> "英语" }
                                    mode = "${value.source} · $language"
                                    Log.i("SmartCaptions", mode)
                                }
                                track = value
                            }
                        }
                    }) return@thread
                } catch (e: Exception) {
                    if (!closed) Log.w("SmartCaptions", "Caption lookup: ${e.javaClass.simpleName}")
                }
                main.post { if (!closed && translation == null) local() }
            }
        }

        fun update(now: Long, position: Long, duration: Long, speed: Float, state: Int) {
            clock.update(now, System.currentTimeMillis(), position, duration, speed)
            val active = track ?: return
            val time = if (active.live) clock.liveTime else position
            if (active.live && time == 0L) return
            val cues = active.cues
            if (active.live && speed > 0f && time < cues.first().start - 10000L &&
                System.currentTimeMillis() - time > 30000L) {
                reader?.interrupt()
                local()
                return
            }
            val found = cues.binarySearchBy(time) { it.start }
            val previous = if (found >= 0) found else -found - 2
            val held = displayed?.takeIf { speed > 0 && it.keepOnScreen(time, now - displayedAt) }
            val playing = held ?: cues.getOrNull(previous)?.takeIf {
                val text = if (displayMode.showsChinese) cache[it].orEmpty() else ""
                val until = maxOf(it.end, it.start + readingTime(text))
                time < minOf(until, it.start + 7000) && (speed > 0 || state == PlaybackState.STATE_PAUSED ||
                    (state == PlaybackState.STATE_BUFFERING && it == displayed))
            }
            if (playing != displayed) {
                if (displayed != null) view.clear()
                displayed = null
                val chinese = cache[playing]
                if (playing != null && (chinese != null || !displayMode.showsChinese)) {
                    present(playing.text, chinese, true)
                    displayedAt = SystemClock.elapsedRealtime()
                    displayed = playing
                }
            }
            if (busy || !displayMode.showsChinese) return
            val first = if (previous >= 0 && (cues[previous].end > time || cues[previous] == playing)) previous else previous + 1
            val horizon = if (speed > 0f) time + (7000 * speed).toLong() else time
            val index = (first until cues.size).firstOrNull { cues[it].start > horizon || cues[it] !in cache } ?: return
            val line = cues[index]
            if (line.start > horizon) return
            val history = cues.subList(maxOf(0, index - 2), index).joinToString(" ") { it.text }
            val next = cues.getOrNull(index + 1)?.text.orEmpty()
            busy = true
            translations.execute {
                val zh = if (!closed && displayMode.showsChinese) translate(line.text, history, active.language, next) else null
                main.post {
                    if (!closed) {
                        busy = false
                        if (zh != null) {
                            if (cache.size >= 100) cache.remove(cache.keys.first())
                            cache[line] = zh
                            if (line == displayed) present(line.text, zh, true)
                        }
                    }
                }
            }
        }

        private fun local() {
            track = null
            displayed = null
            view.clear()
            mode = "电视本地听写 · 英语"
            Log.i("SmartCaptions", mode)
            val capture = audio
            if (capture == null) {
                mode = "暂无字幕，需重新开启节目声音权限"
                Toast.makeText(this@CaptionService, mode, Toast.LENGTH_LONG).show()
                return
            }
            translation = thread(name = "Local captions") {
                val history = ArrayDeque<String>()
                var previousAt = 0L
                var nextAt = 0L
                try {
                    while (!closed) {
                        val en = pending.take()
                        val now = SystemClock.elapsedRealtime()
                        if (now - previousAt > 12000) history.clear()
                        previousAt = now
                        val zh = if (displayMode.showsChinese) translate(en, history.joinToString(" ")) else null
                        history.addLast(en)
                        if (history.size > 2) history.removeFirst()
                        val wait = nextAt - SystemClock.elapsedRealtime()
                        if (wait > 0) Thread.sleep(wait)
                        nextAt = SystemClock.elapsedRealtime() + readingTime(zh.orEmpty()).coerceAtMost(3000)
                        main.post { if (!closed) present(en, zh, false) }
                    }
                } catch (_: InterruptedException) {
                    // The video changed while waiting for speech.
                }
            }
            speechWorker.execute {
                if (closed) return@execute
                try {
                    Speech(assets).use { speech ->
                        if (closed) return@execute
                        val blocks = ArrayBlockingQueue<ShortArray>(10)
                        thread(name = "SmartTube audio") {
                            try {
                                capture.discardBuffered()
                                while (!closed) {
                                    val buffer = ShortArray(2560)
                                    val count = capture.read(buffer)
                                    check(count > 0)
                                    val block = if (count == buffer.size) buffer else buffer.copyOf(count)
                                    if (!blocks.offer(block)) {
                                        blocks.poll()
                                        blocks.offer(block)
                                    }
                                }
                            } catch (e: Exception) {
                                fail("无法读取 SmartTube 的声音", e)
                            }
                        }
                        Log.i("SmartCaptions", "Local recognizer ready")
                        var silence = 0
                        while (!closed) {
                            val buffer = blocks.poll(1, TimeUnit.SECONDS) ?: continue
                            if (Pcm.rms(buffer, buffer.size) < 15) {
                                silence += buffer.size
                                if (silence > 40000) continue
                            } else silence = 0
                            val phrase = speech.accept(buffer, buffer.size) ?: continue
                            if (!pending.offer(phrase)) {
                                pending.poll()
                                pending.offer(phrase)
                            }
                        }
                    }
                } catch (e: Exception) {
                    fail("无法识别 SmartTube 的声音", e)
                }
            }
        }

        private fun fail(reason: String, error: Exception) {
            main.post {
                if (!closed) {
                    Log.e("SmartCaptions", reason, error)
                    Toast.makeText(this@CaptionService, reason, Toast.LENGTH_LONG).show()
                    stopSelf()
                }
            }
        }

        fun close() {
            closed = true
            reader?.interrupt()
            translation?.interrupt()
        }
    }

    private fun translate(text: String, history: String, language: String = "en", next: String? = null) = try {
        Translator.translate(text, history, language, next)
    } catch (e: Exception) {
        Log.w("SmartCaptions", "Translation failed: ${e.javaClass.simpleName}")
        ""
    }

    private fun present(source: String, chinese: String?, timed: Boolean) {
        if (displayMode.showsChinese && chinese != null) {
            if (chinese.isEmpty() && !unavailable) {
                Toast.makeText(this, "中文翻译暂时不可用，正在自动重试", Toast.LENGTH_SHORT).show()
            }
            unavailable = chinese.isEmpty()
        }
        view.show(source, chinese.orEmpty(), timed)
    }

    private fun notification(): Notification {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("captions", "双语字幕", NotificationManager.IMPORTANCE_LOW)
        )
        return Notification.Builder(this, "captions")
            .setSmallIcon(R.drawable.ic_captions)
            .setContentTitle("SmartTube 字幕已开启")
            .setContentText("打开双语字幕可切换显示方式")
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        displayMode = CaptionDisplay.OFF
        ccMenuVisible = false
        current?.close()
        main.removeCallbacksAndMessages(null)
        speechWorker.shutdownNow()
        translations.shutdownNow()
        audio?.release()
        audio = null
        projection?.stop()
        projection = null
        overlay?.let { getSystemService(WindowManager::class.java).removeView(it) }
        super.onDestroy()
    }
}
