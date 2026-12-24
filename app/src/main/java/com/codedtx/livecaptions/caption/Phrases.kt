package com.codedtx.livecaptions.caption

class Phrases {
    private var start = 0

    fun update(text: String, end: Boolean): String? {
        val words = text.split(' ').filter { it.isNotEmpty() }.drop(start)
        if (end) {
            start = 0
            return if (words.isEmpty()) null else tidy(words.joinToString(" "))
        }
        // The recognizer can still be adding syllables to the last word.
        val available = words.size - 1
        val cut = (1..available).firstOrNull { sentenceEnd(words[it - 1]) }
            ?: (7..available).lastOrNull { words[it - 1].last() in ",;:" }
            ?: (available - 1 downTo 8).firstOrNull {
                words[it].lowercase() in conjunctions && words[it + 1].lowercase() in subjects
            }
            ?: if (available >= 20) {
                (available downTo 12).firstOrNull { words[it].lowercase() in clauseStarts }
                    ?: (available downTo 12).firstOrNull { words[it - 1].lowercase() !in unfinished }
                    ?: available
            } else return null
        start += cut
        return tidy(words.take(cut).joinToString(" "))
    }

    private val conjunctions = setOf("and", "but", "because", "so", "while", "when", "which", "if")
    private val subjects = setOf("i", "we", "they", "you", "she", "he", "it", "there", "this", "that")
    private val clauseStarts = conjunctions + setOf("after", "before", "as", "where", "who", "to")
    private val unfinished = setOf("be", "will", "or", "a", "an", "the", "to", "of", "at", "and", "for", "with", "by", "in", "on", "from", "that", "is", "are")
}
