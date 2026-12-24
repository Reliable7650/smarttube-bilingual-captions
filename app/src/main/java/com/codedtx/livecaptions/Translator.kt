package com.codedtx.livecaptions

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object Translator {
    fun translate(english: String, context: String = "", language: String = "en", next: String? = null): String {
        val source = when (language) {
            "ja" -> "日语"
            "ko" -> "韩语"
            else -> "英语"
        }
        val prompt = buildString {
            append("请将以下${source}字幕翻译成简体中文，并且严格遵循所有约束要求。\n\n【源文】\n")
            append(english)
            if (next == null) {
                append("\n\n【约束要求】\n1. 这是自动听写的节目字幕，可能有同音误听。结合语境理解比喻和指代，译文简明、自然，不要编造内容。")
            } else {
                append("\n\n【约束要求】\n1. 这是可能跨行断句的节目字幕，结合前后文理解语义和指代。只翻译源文，不补写上下句，译文简短自然。")
                if (next.isNotBlank()) append("\n后文「$next」仅用于理解语境，不要输出后文译文。")
            }
            if (context.isNotBlank()) append("\n2. 前文「$context」仅用于理解语境，不要输出前文译文。")
            append("\n\n只输出译文，不要有任何额外说明。")
        }
        val body = JSONObject()
            .put("model", "Index-Nailong-9B")
            .put("messages", JSONArray().put(JSONObject().put("role", "user").put("content", prompt)))
            .put("temperature", 0)
            .put("max_tokens", 96)
            .put("stream", false)
            .put("chat_template_kwargs", JSONObject().put("enable_thinking", false))
            .toString().toByteArray()
        val connection = URL("https://index-translate.bilibili.com/v1/chat/completions").openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 2000
            connection.readTimeout = 3500
            connection.instanceFollowRedirects = false
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json")
            connection.setRequestProperty("User-Agent", "Index-Translate-Client/1.0")
            connection.setFixedLengthStreamingMode(body.size)
            connection.outputStream.use { it.write(body) }
            if (connection.responseCode != 200) throw IOException("HTTP ${connection.responseCode}")
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            val choice = JSONObject(response).getJSONArray("choices").getJSONObject(0)
            val zh = choice.getJSONObject("message").getString("content")
                .substringAfterLast("</think>").trim().replace(Regex("\\s+"), " ")
            if (choice.optString("finish_reason") == "length" || zh.none { it in '一'..'鿿' }) {
                throw IOException("Incomplete translation")
            }
            return zh
        } finally {
            connection.disconnect()
        }
    }
}
