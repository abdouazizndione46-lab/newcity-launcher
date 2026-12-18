package com.newcityrp.launcher

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.ImageView

/** Le cadre New City s'affiche seulement sur l'écran d'accueil du SCH Launcher (DISCORD / WEBSITE). */
class SchWatcherService : AccessibilityService() {
    private var frame: View? = null
    private val schCache = HashMap<String, Boolean>()

    private fun isSch(pkg: String): Boolean = schCache.getOrPut(pkg) {
        try {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString().startsWith("SCH", true)
        } catch (e: Exception) { false }
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        val pkg = e?.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (isSch(pkg)) {
            val root = rootInActiveWindow ?: return
            if (root.packageName?.toString() != pkg) return
            val sb = StringBuilder()
            collect(root, sb, intArrayOf(0))
            val t = sb.toString().lowercase()
            val dialog = t.contains("special thanks") || t.contains("attention")
            val home = t.contains("discord") || t.contains("website")
            if (home && !dialog) showFrame() else hideFrame()
        } else if (pkg != "com.android.systemui" && !pkg.contains("inputmethod")) {
            hideFrame()
        }
    }

    private fun collect(n: AccessibilityNodeInfo?, sb: StringBuilder, count: IntArray) {
        if (n == null || count[0] > 400) return
        count[0]++
        n.text?.let { sb.append(it).append(' ') }
        n.contentDescription?.let { sb.append(it).append(' ') }
        for (i in 0 until n.childCount) collect(n.getChild(i), sb, count)
    }

    private fun showFrame() {
        if (frame != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val dm = resources.displayMetrics
        val box = FrameLayout(this)
        box.background = GradientDrawable().apply {
            cornerRadius = 28f * dm.density; setStroke((2 * dm.density).toInt(), Color.parseColor("#39FF14")); setColor(Color.BLACK)
        }
        box.clipToOutline = true
        box.addView(
            ImageView(this).apply { setImageResource(R.drawable.frame); scaleType = ImageView.ScaleType.CENTER_CROP },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
        val lp = WindowManager.LayoutParams(
            (dm.widthPixels * 0.78).toInt(), (dm.heightPixels * 0.50).toInt(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.CENTER
        try { wm.addView(box, lp); frame = box } catch (e: Exception) { }
    }

    private fun hideFrame() {
        frame?.let { try { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it) } catch (e: Exception) { } }
        frame = null
    }

    override fun onInterrupt() { hideFrame() }
    override fun onDestroy() { hideFrame(); super.onDestroy() }
}
