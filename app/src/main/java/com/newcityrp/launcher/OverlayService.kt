package com.newcityrp.launcher

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Recouvre le SCH Launcher en plein écran pendant son chargement (5 s, écran bloqué, barre de chargement). */
class OverlayService : Service() {
    private var root: View? = null
    private val handler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        handler.removeCallbacksAndMessages(null)
        if (root == null) show()
        handler.postDelayed({ MusicPlayer.fadeOut(1000) }, 4000)
        handler.postDelayed({ stopSelf() }, 5000)
        return START_NOT_STICKY
    }

    private fun removeView(v: View?) {
        v ?: return
        try { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v) } catch (e: Exception) { }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun show() {
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val gold = Color.parseColor("#FFC400")
        val match = ViewGroup.LayoutParams.MATCH_PARENT

        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.BLACK)
        val img = ImageView(this).apply {
            setImageResource(R.drawable.bg2); scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(img, FrameLayout.LayoutParams(match, match))

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(90), dp(20), dp(70))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#D9000000"))
            )
        }
        val title = TextView(this).apply {
            text = "BIENVENUE SUR NEWCITY RP"
            setTextColor(gold); setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f); gravity = Gravity.CENTER
        }
        val body = TextView(this).apply {
            text = "Bienvenue à tous sur NewCity RP !\nToute l'équipe vous remercie d'être là.\n\n" +
                "On vous souhaite une très bonne RP, du respect, du fun et une belle aventure dans la ville !\n\n" +
                "N'oubliez pas de respecter les règles et de bien jouer votre rôle.\n\n" +
                "Bon jeu à tous !"
            setTextColor(Color.WHITE); setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f); gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(0, dp(12), 0, dp(12))
        }
        val sign = TextView(this).apply {
            text = "@Ziza_Ndione   @Marvel_Ald"
            setTextColor(gold); setTypeface(typeface, Typeface.BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f); gravity = Gravity.CENTER
        }
        col.addView(title); col.addView(body); col.addView(sign)
        frame.addView(col, FrameLayout.LayoutParams(match, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))
        frame.setOnTouchListener { _, _ -> true } // bloque tous les touchers pendant 5 s

        val bar = android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 1000
            progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(gold)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#66FFFFFF"))
        }
        val barLp = FrameLayout.LayoutParams(match, dp(8), Gravity.BOTTOM)
        barLp.setMargins(dp(28), 0, dp(28), dp(34))
        frame.addView(bar, barLp)
        android.animation.ObjectAnimator.ofInt(bar, "progress", 0, 1000).apply {
            duration = 5000
            interpolator = android.view.animation.LinearInterpolator()
            start()
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            match, match, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE
        )
        lp.gravity = Gravity.TOP or Gravity.START
        wm.addView(frame, lp)
        root = frame
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        MusicPlayer.stop()
        removeView(root)
        root = null
        super.onDestroy()
    }
}
