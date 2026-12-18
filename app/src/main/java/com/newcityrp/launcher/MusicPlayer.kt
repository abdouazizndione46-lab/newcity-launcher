package com.newcityrp.launcher

import android.animation.ValueAnimator
import android.content.Context
import android.media.MediaPlayer

/** Musique d'accueil : démarre à l'ouverture de l'application, en boucle. */
object MusicPlayer {
    private var mp: MediaPlayer? = null
    /** vrai quand on a appuyé sur Play : la musique continue pendant l'écran de bienvenue */
    var keepForPlay = false

    fun start(ctx: Context) {
        if (mp != null) return
        try {
            mp = MediaPlayer.create(ctx.applicationContext, R.raw.new_city)?.apply {
                isLooping = true
                setVolume(1f, 1f)
                start()
            }
        } catch (e: Exception) { }
    }

    fun fadeOut(ms: Long) {
        try {
            ValueAnimator.ofFloat(1f, 0f).apply {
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
