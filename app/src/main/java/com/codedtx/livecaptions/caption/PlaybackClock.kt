package com.codedtx.livecaptions.caption

import kotlin.math.abs

class PlaybackClock {
    private var lastTime = -1L
    private var lastPosition = -1L
    private var lastSpeed = 0f
    var liveTime = 0L
        private set

    // SmartTube's media session can clamp the reported position to a stale live duration.
    fun update(now: Long, wallTime: Long, position: Long, duration: Long, speed: Float) {
        val advance = ((now - lastTime) * lastSpeed).toLong()
        if (liveTime == 0L && speed > 0) {
            val behind = (duration - position).takeIf { it in 1000..120000 } ?: 15000L
            liveTime = wallTime - behind - 4500
        } else if (liveTime != 0L) {
            val seek = position - lastPosition - advance
            liveTime += advance
            if (abs(seek) > 2000 && position < duration && lastPosition < duration) {
                liveTime = minOf(liveTime + seek, wallTime - 4500)
            }
        }
        lastTime = now
        lastPosition = position
        lastSpeed = speed
    }
}
