package com.codedtx.livecaptions

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class CaptionMenuVisibility : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (CaptionService.running && CaptionService.playerPackage == SMARTTUBE_CC) {
            CaptionService.ccMenuVisible = intent.getBooleanExtra("visible", false)
        }
    }
}
