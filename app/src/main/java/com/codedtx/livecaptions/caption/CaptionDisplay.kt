package com.codedtx.livecaptions.caption

enum class CaptionDisplay(val label: String) {
    BILINGUAL("双语"),
    CHINESE("仅中文"),
    ORIGINAL("仅原文"),
    OFF("关闭字幕");

    val showsOriginal get() = this == BILINGUAL || this == ORIGINAL
    val showsChinese get() = this == BILINGUAL || this == CHINESE
}
