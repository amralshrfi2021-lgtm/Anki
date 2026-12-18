package com.starnote.quicksearch

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            setBackgroundColor(0xFFF6F8FA.toInt())
        }
        root.addView(TextView(this).apply {
            text = "StarNote Quick Search"; textSize = 25f
            setTextColor(0xFF203040.toInt())
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Floating search for selected text in the open StarNote notebook."
            textSize = 15f; setTextColor(0xFF4A5968.toInt())
            setPadding(0, pad / 2, 0, pad)
        })
        val status = TextView(this).apply {
            textSize = 14f; setTextColor(0xFF263746.toInt())
            setPadding(0, pad / 2, 0, pad)
        }
        root.addView(status)
        root.addView(Button(this).apply {
            text = "Enable accessibility service"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        root.addView(Button(this).apply {
            text = "Open StarNote"
            setOnClickListener {
                packageManager.getLaunchIntentForPackage(StarNoteAccessibilityService.TARGET_PACKAGE)?.let(::startActivity)
            }
        }, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        root.addView(TextView(this).apply {
            text = "Use: enable this service in Android Accessibility settings, open StarNote, select text, then tap the floating Search button. The button is separate from StarNote's selection menu. It first tries to read a selected range; if unavailable, it tries the visible Copy action, reads the clipboard in a brief foreground activity, then attempts to open Note Overview and fill its search field.\n\nNo text is sent over the internet. No network permission is included."
            textSize = 14f; setTextColor(0xFF263746.toInt()); setPadding(0, pad, 0, 0)
        })
        setContentView(ScrollView(this).apply { addView(root) })
        status.text = if (isAccessibilityEnabled(this)) "Status: accessibility service enabled"
            else "Status: accessibility service not enabled"
    }

    private fun isAccessibilityEnabled(context: Context): Boolean {
        val expected = ComponentName(context, StarNoteAccessibilityService::class.java).flattenToString()
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }
}
