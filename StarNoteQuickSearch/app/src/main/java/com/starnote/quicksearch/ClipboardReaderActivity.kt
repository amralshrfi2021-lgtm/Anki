package com.starnote.quicksearch

import android.app.Activity
import android.content.ClipboardManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView

class ClipboardReaderActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Searching…"; textSize = 14f; setPadding(28, 18, 28, 18)
        })
    }

    override fun onResume() {
        super.onResume()
        Handler(Looper.getMainLooper()).postDelayed({
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            val clip = cm.primaryClip
            val text = if (clip != null && clip.itemCount > 0)
                clip.getItemAt(0).coerceToText(this)?.toString() else null
            StarNoteAccessibilityService.instance?.onClipboardCaptured(text)
            finish()
        }, 180)
    }
}
