package com.starnote.quicksearch

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class StarNoteAccessibilityService : AccessibilityService() {
    companion object {
        const val TARGET_PACKAGE = "com.onyx.galaxy.global.note"
        @Volatile var instance: StarNoteAccessibilityService? = null
    }

    private val handler = Handler(Looper.getMainLooper())
    private var wm: WindowManager? = null
    private var button: TextView? = null
    private var params: WindowManager.LayoutParams? = null
    private var visible = false
    private var busy = false
    private var downX = 0f
    private var downY = 0f
    private var originX = 0
    private var originY = 0
    private var moved = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED or
                AccessibilityEvent.TYPE_VIEW_FOCUSED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
            flags = flags or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            notificationTimeout = 80
        }
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        refresh()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString()
        if (pkg == TARGET_PACKAGE) visible = true
        else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && pkg != packageName) {
            visible = hasStarNoteWindow()
        }
        if (visible) showButton() else hideButton()
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        hideButton()
        if (instance === this) instance = null
        super.onDestroy()
    }

    private fun refresh() {
        visible = hasStarNoteWindow()
        if (visible) showButton()
    }

    private fun hasStarNoteWindow(): Boolean {
        if (rootInActiveWindow?.packageName?.toString() == TARGET_PACKAGE) return true
        return try { windows.any { it.root?.packageName?.toString() == TARGET_PACKAGE } }
            catch (_: Exception) { false }
    }

    private fun showButton() {
        if (button != null || wm == null) return
        val d = resources.displayMetrics.density
        val v = TextView(this).apply {
            text = "⌕  Search"; textSize = 14f; setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding((15*d).toInt(), (11*d).toInt(), (15*d).toInt(), (11*d).toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE; cornerRadius = 28*d
                setColor(Color.rgb(36,102,180)); setStroke((1*d).toInt(), Color.WHITE)
            }
            elevation = 10*d
        }
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.RIGHT or Gravity.CENTER_VERTICAL; x = (12*d).toInt() }
        v.setOnTouchListener { view, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX=e.rawX; downY=e.rawY; originX=lp.x; originY=lp.y; moved=false; true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx=(e.rawX-downX).toInt(); val dy=(e.rawY-downY).toInt()
                    if (abs(dx)>6 || abs(dy)>6) moved=true
                    if (moved) {
                        lp.x=(originX-dx).coerceAtLeast(0); lp.y=originY+dy
                        try { wm?.updateViewLayout(view, lp) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP -> { if (!moved) view.performClick(); true }
                else -> true
            }
        }
        v.setOnClickListener { beginSearch() }
        try { wm?.addView(v, lp); button=v; params=lp } catch (_: Exception) { button=null }
    }

    private fun hideButton() {
        val old=button ?: return
        try { wm?.removeView(old) } catch (_: Exception) {}
        button=null; params=null
    }

    private fun setButtonText(s:String) { button?.text=s }
    private fun toast(s:String) { Toast.makeText(this,s,Toast.LENGTH_LONG).show() }

    private fun beginSearch() {
        if (busy) return
        busy=true; setButtonText("Reading…")
        val root=starNoteRoot()
        val selected=extractSelection(root)
        if (!selected.isNullOrBlank()) { runSearch(selected); return }
        val copy=findNodes(root).firstOrNull {
            it.isVisibleToUser && it.isClickable && label(it).trim()=="copy"
        }
        if (copy==null || !copy.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            fail("Select text first. StarNote's Copy control is not exposed to Accessibility on this screen.")
            return
        }
        handler.postDelayed({
            try {
                startActivity(Intent(this,ClipboardReaderActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS))
            } catch (_:Exception) { fail("Could not open the temporary clipboard reader.") }
        },220)
    }

    fun onClipboardCaptured(text:String?) {
        if (text.isNullOrBlank()) { fail("No copied text was available."); return }
        runSearch(text.trim())
    }

    private fun runSearch(query:String) {
        val q=query.take(500)
        setButtonText("Opening…")
        handler.postDelayed({
            val root=starNoteRoot()
            if (root==null) { fail("StarNote window is not available."); return@postDelayed }
            val already=findSearchField(root)
            if (already!=null) { fillSearch(already,q); return@postDelayed }
            val overview=findOverview(root)
            if (overview==null || !overview.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                fail("StarNote Note Overview control is not exposed to Accessibility. No blind taps were sent.")
                return@postDelayed
            }
            setButtonText("Searching…")
            handler.postDelayed({
                val panel=starNoteRoot()
                if (panel==null) { fail("The notebook overview did not open."); return@postDelayed }
                findSearchAction(panel)?.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                handler.postDelayed({
                    val field=starNoteRoot()?.let { findSearchField(it) }
                    if (field==null) fail("The Search field is not exposed to Accessibility.")
                    else fillSearch(field,q)
                },380)
            },520)
        },420)
    }

    private fun fillSearch(field:AccessibilityNodeInfo,q:String) {
        val args=Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,q)
        }
        val ok=field.performAction(AccessibilityNodeInfo.ACTION_FOCUS) &&
            field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args)
        if (!ok) { fail("Found the search field, but Android refused to set its text."); return }
        handler.postDelayed({
            starNoteRoot()?.let { findSearchAction(it)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
            busy=false; setButtonText("⌕  Search"); toast("Search text entered in StarNote.")
        },250)
    }

    private fun starNoteRoot():AccessibilityNodeInfo? {
        val active=rootInActiveWindow
        if (active?.packageName?.toString()==TARGET_PACKAGE) return active
        return try { windows.firstOrNull { it.root?.packageName?.toString()==TARGET_PACKAGE }?.root }
            catch (_:Exception) { null }
    }

    private fun findNodes(root:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> {
        if (root==null) return emptyList()
        val out=mutableListOf<AccessibilityNodeInfo>()
        val stack=ArrayDeque<AccessibilityNodeInfo>(); stack.add(root)
        while (stack.isNotEmpty() && out.size<1000) {
            val n=stack.removeLast(); out.add(n)
            for (i in 0 until n.childCount) n.getChild(i)?.let(stack::add)
        }
        return out
    }

    private fun extractSelection(root:AccessibilityNodeInfo?):String? {
        for (n in findNodes(root)) {
            val t=n.text?.toString() ?: continue
            val a=try { n.textSelectionStart } catch (_:Exception) { -1 }
            val b=try { n.textSelectionEnd } catch (_:Exception) { -1 }
            if (a>=0 && b>a && b<=t.length) return t.substring(a,b)
        }
        return null
    }

    private fun label(n:AccessibilityNodeInfo):String =
        listOfNotNull(n.text?.toString(),n.contentDescription?.toString(),
            n.hintText?.toString(),n.viewIdResourceName).joinToString(" ").lowercase()

    private fun findOverview(root:AccessibilityNodeInfo):AccessibilityNodeInfo? {
        val terms=listOf("note overview","document overview","overview","outline","table of contents","contents")
        return findNodes(root).firstOrNull { n ->
            n.isVisibleToUser && n.isClickable && terms.any { label(n).contains(it) }
        }
    }

    private fun findSearchField(root:AccessibilityNodeInfo):AccessibilityNodeInfo? {
        val nodes=findNodes(root).filter { it.isVisibleToUser }
        return nodes.firstOrNull { n ->
            (n.isEditable || n.className?.toString()?.contains("EditText",true)==true) &&
                listOfNotNull(n.hintText?.toString(),n.text?.toString(),n.contentDescription?.toString())
                    .any { it.contains("search",true) || it.contains("find",true) }
        } ?: nodes.firstOrNull {
            it.isEditable || it.className?.toString()?.contains("EditText",true)==true
        }
    }

    private fun findSearchAction(root:AccessibilityNodeInfo):AccessibilityNodeInfo? =
        findNodes(root).firstOrNull { n ->
            n.isVisibleToUser && n.isClickable && (label(n).trim()=="search" || label(n).trim()=="find")
        }

    private fun fail(message:String) {
        busy=false; setButtonText("⌕  Search"); toast(message)
    }
}
