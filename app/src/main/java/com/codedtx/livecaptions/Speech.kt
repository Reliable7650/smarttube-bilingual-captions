package com.codedtx.livecaptions

import android.content.res.AssetManager
import com.codedtx.livecaptions.caption.Phrases
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig

class Speech(assets: AssetManager) : AutoCloseable {
    private val recognizer = OnlineRecognizer(assets, OnlineRecognizerConfig(
        modelConfig = OnlineModelConfig(
            transducer = OnlineTransducerModelConfig(
                "asr/encoder.onnx",
                "asr/decoder.onnx",
                "asr/joiner.onnx"
            ),
            tokens = "asr/tokens.txt",
            modelType = "zipformer2",
            numThreads = 2
        ),
        blankPenalty = 1.05f,
        endpointConfig = EndpointConfig(
            rule2 = EndpointRule(true, 0.95f, 0f),
            // After 20 seconds still wait for a pause before resetting mid-broadcast.
            rule3 = EndpointRule(true, 0.45f, 20f)
        )
    ))
    private val stream = recognizer.createStream()
    private val phrases = Phrases()

    init {
        // A brief quiet lead-in avoids dropping the first words on a cold start.
        accept(ShortArray(16000), 16000)
    }

    fun accept(audio: ShortArray, count: Int): String? {
        stream.acceptWaveform(FloatArray(count) { audio[it] / 32768f }, 16000)
        if (!recognizer.isReady(stream)) return null
        do {
            recognizer.decode(stream)
        } while (recognizer.isReady(stream))
        val end = recognizer.isEndpoint(stream)
        val text = recognizer.getResult(stream).text.trim()
        if (end) recognizer.reset(stream)
        return phrases.update(text, end)
    }

    override fun close() {
        stream.release()
        recognizer.release()
    }
}
