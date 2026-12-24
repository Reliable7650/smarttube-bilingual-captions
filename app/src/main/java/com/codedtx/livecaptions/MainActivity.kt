package com.codedtx.livecaptions

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import com.codedtx.livecaptions.caption.CaptionDisplay

const val SMARTTUBE = "org.smarttube.stable"
const val SMARTTUBE_CC = "org.smarttube.captions"

open class MainActivity : Activity() {
    protected open val openedFromCc = false
    protected open val playerPackage get() = CaptionService.playerPackage

    private val displayButtons = mapOf(
        CaptionDisplay.BILINGUAL to R.id.showBilingual,
        CaptionDisplay.CHINESE to R.id.showChinese,
        CaptionDisplay.ORIGINAL to R.id.showOriginal,
        CaptionDisplay.OFF to R.id.showOff
    )
    private var pendingDisplay = CaptionDisplay.BILINGUAL
    private var ccChoice: CaptionDisplay? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        val choice = if (savedInstanceState != null) savedInstanceState.getString("ccChoice")
            else if (openedFromCc) intent.getStringExtra(CaptionService.EXTRA_DISPLAY) else null
        ccChoice = CaptionDisplay.entries.firstOrNull { it.name == choice }
        savedInstanceState?.getString(CaptionService.EXTRA_DISPLAY)?.let {
            pendingDisplay = CaptionDisplay.valueOf(it)
        }
        for ((display, id) in displayButtons) {
            val button = findViewById<Button>(id)
            button.text = display.label
            button.setOnClickListener { selectDisplay(display) }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CaptionService.EXTRA_DISPLAY, pendingDisplay.name)
        outState.putString("ccChoice", ccChoice?.name)
    }

    override fun onStart() {
        super.onStart()
        CaptionService.settingsVisible = true
    }

    override fun onStop() {
        CaptionService.settingsVisible = false
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        val choice = ccChoice
        if (choice == CaptionDisplay.OFF) {
            ccChoice = null
            selectDisplay(choice)
            return
        }
        val action = findViewById<Button>(R.id.action)
        val detail = findViewById<TextView>(R.id.detail)
        val choices = findViewById<View>(R.id.displayModes)
        action.visibility = View.VISIBLE
        choices.visibility = View.GONE
        val player = packageManager.getLeanbackLaunchIntentForPackage(playerPackage)
        when {
            player == null -> {
                detail.text = "请安装对应的 SmartTube。"
                action.text = "返回"
                action.setOnClickListener { finish() }
            }
            !Settings.canDrawOverlays(this) -> {
                detail.text = "在系统设置中为「双语字幕」开启「显示在其他应用上层」。\n按返回键回到这里。"
                action.text = "允许显示字幕"
                action.setOnClickListener {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                }
            }
            !getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(
                ComponentName(this, PlaybackAccess::class.java)
            ) -> {
                detail.text = "请为「双语字幕」打开通知使用权，随后按返回键。\n只查询 SmartTube 的视频编号和进度，不读取通知内容。"
                action.text = "允许跟随播放进度"
                action.setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
            }
            checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED -> {
                detail.text = "只有取不到字幕时，才用电视本地听写英语。\n双语字幕不会使用麦克风。"
                action.text = "允许读取节目声音"
                action.setOnClickListener { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
            }
            else -> {
                if (choice != null) {
                    ccChoice = null
                    findViewById<View>(android.R.id.content).visibility = View.INVISIBLE
                    selectDisplay(choice)
                    return
                }
                val current = CaptionService.displayMode
                val status = if (current == CaptionDisplay.OFF) "字幕已关闭" else "当前显示「${current.label}」"
                detail.text = "$status\n选择显示方式后返回 SmartTube。"
                action.visibility = View.GONE
                choices.visibility = View.VISIBLE
                val focus = if (current == CaptionDisplay.OFF) CaptionDisplay.BILINGUAL else current
                findViewById<Button>(displayButtons.getValue(focus)).requestFocus()
                return
            }
        }
        action.requestFocus()
    }

    private fun selectDisplay(display: CaptionDisplay) {
        val service = Intent(this, CaptionService::class.java)
            .putExtra(CaptionService.EXTRA_PLAYER, playerPackage)
        when {
            display == CaptionDisplay.OFF -> {
                if (CaptionService.playerPackage == playerPackage) stopService(service)
                returnToPlayer()
            }
            CaptionService.running && CaptionService.playerPackage == playerPackage -> {
                startService(service.putExtra(CaptionService.EXTRA_DISPLAY, display.name))
                returnToPlayer()
            }
            else -> {
                if (CaptionService.running) stopService(service)
                pendingDisplay = display
                val manager = getSystemService(MediaProjectionManager::class.java)
                startActivityForResult(manager.createScreenCaptureIntent(), 2)
            }
        }
    }

    @Deprecated("Android 10 activity result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2 && resultCode == RESULT_OK && data != null) {
            startForegroundService(Intent(this, CaptionService::class.java)
                .putExtra("grant", data)
                .putExtra(CaptionService.EXTRA_PLAYER, playerPackage)
                .putExtra(CaptionService.EXTRA_DISPLAY, pendingDisplay.name))
            returnToPlayer()
        } else if (requestCode == 2 && openedFromCc) {
            finish()
        }
    }

    private fun returnToPlayer() {
        if (!openedFromCc) {
            packageManager.getLeanbackLaunchIntentForPackage(playerPackage)?.let { startActivity(it) }
        }
        finish()
    }
}

class CaptionMenuActivity : MainActivity() {
    override val openedFromCc = true
    override val playerPackage = SMARTTUBE_CC
}
