package com.newcityrp.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.media.MediaPlayer

/** Musique d'accueil : démarre à l'ouverture de l'application, en boucle. */
object MusicPlayer {
    private var mp: MediaPlayer? = null
    /** vrai quand on a appuyé sur Play : la musique continue pendant l'écran de bienvenue */
    var keepForPlay = false
    /** volume de la musique (0.0 à 1.0), réglable dans les paramètres */
    var level = 1f

    fun changeLevel(v: Float) {
        level = v
        try { mp?.setVolume(v, v) } catch (e: Exception) { }
    }

    fun start(ctx: Context) {
        if (mp != null) return
        level = ctx.getSharedPreferences("nc", Context.MODE_PRIVATE).getInt("volume", 100) / 100f
        try {
            mp = MediaPlayer.create(ctx.applicationContext, R.raw.new_city)?.apply {
                isLooping = true
                setVolume(level, level)
                start()
            }
        } catch (e: Exception) { }
    }

    fun fadeOut(ms: Long) {
        try {
            ValueAnimator.ofFloat(level, 0f).apply {
                duration = ms
                addUpdateListener { try { mp?.setVolume(it.animatedValue as Float, it.animatedValue as Float) } catch (e: Exception) { } }
                start()
            }
        } catch (e: Exception) { }
    }

    fun stop() {
        try { mp?.stop(); mp?.release() } catch (e: Exception) { }
        mp = null
        keepForPlay = false
    }
}
