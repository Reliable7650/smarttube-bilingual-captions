package com.codedtx.livecaptions.caption

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView

class CaptionView(context: Context) : TextView(context) {
    private val screen = resources.displayMetrics
    private val unit = screen.heightPixels / 1080f
    private val hide = Runnable { clear() }
    private var source = ""
    private var translation = ""
    var displayMode = CaptionDisplay.BILINGUAL
        set(value) {
            field = value
            render()
        }
    val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        y = (screen.heightPixels * 0.218f).toInt()
    }

    init {
        visibility = View.GONE
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        gravity = Gravity.CENTER
        includeFontPadding = false
        maxWidth = (screen.widthPixels * 0.93f).toInt()
        setTextColor(Color.WHITE)
        val h = (24 * unit).toInt()
        val v = (10 * unit).toInt()
        setPadding(h, v, h, v)
        background = GradientDrawable().apply {
            setColor(0xB0080B0E.toInt())
            cornerRadius = 11 * unit
        }
        setShadowLayer(4 * unit, 0f, 2 * unit, Color.BLACK)
    }

    fun clear() {
        removeCallbacks(hide)
        source = ""
        translation = ""
        visibility = View.GONE
    }

    fun show(original: String, chinese: String, timed: Boolean = false) {
        source = original
        translation = chinese
        render()
        removeCallbacks(hide)
        if (!timed) postDelayed(hide, (chinese.length * 170L).coerceIn(3500L, 6500L))
    }

    private fun render() {
        val original = if (displayMode.showsOriginal) source else ""
        val chinese = if (displayMode.showsChinese) translation else ""
        if (original.isEmpty() && chinese.isEmpty()) {
            visibility = View.GONE
            return
        }
        val cue = SpannableStringBuilder(original)
        fun size(line: String, px: Float): AbsoluteSizeSpan {
            val fit = paint.textSize * (screen.widthPixels * 0.88f) / paint.measureText(line)
            return AbsoluteSizeSpan(minOf(px * unit, fit).coerceAtLeast(34f * unit).toInt())
        }
        if (original.isNotEmpty()) cue.setSpan(size(original, 45f), 0, original.length, SPAN_EXCLUSIVE_EXCLUSIVE)
        if (chinese.isNotEmpty()) {
            if (cue.isNotEmpty()) cue.append('\n')
            val start = cue.length
            cue.append(chinese)
            cue.setSpan(size(chinese, 53f), start, cue.length, SPAN_EXCLUSIVE_EXCLUSIVE)
            cue.setSpan(ForegroundColorSpan(0xFFFFE391.toInt()), start, cue.length, SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        text = cue
        visibility = View.VISIBLE
    }
}
