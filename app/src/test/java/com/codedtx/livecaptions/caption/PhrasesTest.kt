package com.codedtx.livecaptions.caption

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhrasesTest {
    private val p = Phrases()

    @Test fun silenceAndShortSentence() {
        assertNull(p.update("", false))
        assertNull(p.update("", true))
        assertEquals("Good morning.", p.update("good morning.", true))
    }

    @Test fun waitsForCompleteWords() {
        assertNull(p.update("we are back in wash", false))
        assertNull(p.update("we are back in washington", false))
        assertEquals("We are back in Washington.", p.update("we are back in Washington.", true))
    }

    @Test fun onlyTheUnseenPartOfGrowingSpeechIsTranslated() {
        assertNull(p.update("how  are you?", false))
        assertEquals("How are you?", p.update("how  are you? today", false))
        assertNull(p.update("how are you? today it", false))
        assertEquals("Today it is raining.", p.update("how are you? today it is raining.", true))
        assertNull(p.update("Dr. Lee", false))
        assertEquals("Dr. Lee spoke.", p.update("Dr. Lee spoke.", true))
    }

    @Test fun rollingNewsPreservesNextWord() {
        val first = "here are the headlines from the capital."
        assertEquals("Here are the headlines from the capital.", p.update("$first the", false))
        assertNull(p.update("$first the weather", false))
        assertEquals("The weather is improving.", p.update("$first the weather is improving.", true))
        assertEquals("Next.", p.update("next.", true))
    }

    @Test fun splitsAtCommaWithoutRepeatingTheFirstHalf() {
        val first = "sales at department stores were down by the same amount,"
        assertNull(p.update("sales at department stores were down", false))
        assertEquals("Sales at department stores were down by the same amount,", p.update("$first but", false))
        assertEquals("But demand was steady.", p.update("$first but demand was steady.", true))
    }

    @Test fun longSpeechWithoutPunctuation() {
        val first = "we know some people who do this in conversation"
        val next = "and it is very hard to listen to them"
        assertEquals("We know some people who do this in conversation", p.update("$first $next", false))
        assertEquals("And it is very hard to listen to them", p.update("$first $next", true))
    }

    @Test fun keepsAdjectivesWithTheNounInTheWeatherReport() {
        val intro = "right now in Good Morning America first look,"
        val subject = "a powerful and deadly storm system takes aim at the east"
        assertEquals("Right now in Good Morning America first look,", p.update("$intro $subject", false))
        assertNull(p.update("$intro $subject after unleashing blizzard conditions", false))
        assertEquals("A powerful and deadly storm system takes aim at the east.", p.update("$intro $subject.", true))
    }

    @Test fun keepsClosingVerbWithObject() {
        val part = "not a nice habit and we know perfectly well the person gossiping five minutes later will be"
        assertNull(p.update("$part gossiping", false))
        assertEquals("Not a nice habit and we know perfectly well the person gossiping five minutes later will be gossiping about us.",
            p.update("$part gossiping about us.", true))
    }
}
