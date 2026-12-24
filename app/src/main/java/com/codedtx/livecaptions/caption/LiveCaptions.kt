package com.codedtx.livecaptions.caption

class LiveCaptions {
    private val rows = mutableListOf<Cue>()
    private val ready = mutableListOf<Cue>()
    private var consumed = -1L
    private var pending: Cue? = null
    val lastEnd get() = rows.lastOrNull()?.end ?: 0L

    fun append(time: Long, text: String) {
        Tracks.appendVtt(rows, time, text)
        val tail = rows.lastOrNull() ?: return
        // Only the newest row can still be extended by the next segment.
        val quiet = time - tail.end >= 550
        val batch = mutableListOf<Cue>()
        pending?.let { batch.add(it) }
        for ((i, row) in rows.withIndex()) {
            if (row.start <= consumed || (!quiet && row.start == tail.start)) continue
            val next = rows.getOrNull(i + 1)
            batch.add(if (next != null && next.start > row.start) row.copy(end = minOf(next.start, row.end)) else row)
        }
        if (batch.isEmpty()) return
        consumed = maxOf(consumed, batch.last().start)
        val grouped = Tracks.join(batch)
        pending = grouped.lastOrNull()?.takeIf {
            !quiet && (!sentenceEnd(it.text) || tail.start - it.start < 1200) && !tail.text.startsWith(">>") &&
                tail.start - it.end < 550 && tail.start - it.start < 6000
        }
        ready.addAll(if (pending == null) grouped else grouped.dropLast(1))
        // Keep one preceding row so roll-up at the next boundary can be recognized.
        val firstNew = rows.indexOfFirst { it.start > consumed }
        if (firstNew > 1) rows.subList(0, firstNew - 1).clear()
    }

    fun snapshot(now: Long): List<Cue> {
        ready.removeAll { it.end < now - 120000 }
        return ready.toList()
    }
}
