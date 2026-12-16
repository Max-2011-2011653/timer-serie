package it.timerserie

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.audiofx.LoudnessEnhancer

/**
 * Riproduce le clip vocali (res/raw).
 *
 * Per avere un volume alto sull'altoparlante del Galaxy Watch:
 *  1. usa il canale SVEGLIA (USAGE_ALARM) invece di "media", che sull'orologio e' basso;
 *  2. porta il volume del canale sveglia al massimo durante l'allenamento
 *     (il valore originale viene ripristinato allo stop);
 *  3. applica un amplificatore (LoudnessEnhancer) regolabile dalla voce "Potenza voce";
 *  4. le clip stesse sono gia' amplificate (vedi tools/boost_audio.sh).
 */
object Voice {
    private var mp: MediaPlayer? = null
    private var enhancer: LoudnessEnhancer? = null
    private var focus: AudioFocusRequest? = null
    private var busy = false
    private var pending: String? = null

    /** Amplificazione extra in dB (0..12), impostata dal motore. */
    var boostDb = 6

    private val attrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    /** Porta al massimo il volume del canale sveglia, ricordando il valore originale. */
    fun prepareVolume(ctx: Context) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java) ?: return
            val sp = ctx.getSharedPreferences("audio", Context.MODE_PRIVATE)
            if (!sp.contains("orig")) {
                sp.edit().putInt("orig", am.getStreamVolume(AudioManager.STREAM_ALARM)).apply()
            }
            am.setStreamVolume(
                AudioManager.STREAM_ALARM,
                am.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                0
            )
        } catch (e: Exception) {
        }
    }

    /** Ripristina il volume sveglia di prima dell'allenamento. */
    fun restoreVolume(ctx: Context) {
        try {
            val sp = ctx.getSharedPreferences("audio", Context.MODE_PRIVATE)
            if (!sp.contains("orig")) return
            val am = ctx.getSystemService(AudioManager::class.java) ?: return
            am.setStreamVolume(AudioManager.STREAM_ALARM, sp.getInt("orig", 0), 0)
            sp.edit().remove("orig").apply()
        } catch (e: Exception) {
        }
    }

    fun speak(ctx: Context, name: String, important: Boolean) {
        if (busy) {
            if (important) pending = name
            return
        }
        play(ctx, name)
    }

    private fun play(ctx: Context, name: String) {
        val id = ctx.resources.getIdentifier(name, "raw", ctx.packageName)
        if (id == 0) return
        busy = true
        var p: MediaPlayer? = null
        try {
            requestFocus(ctx)
            val player = MediaPlayer()
            p = player
            player.setAudioAttributes(attrs)
            ctx.resources.openRawResourceFd(id).use { fd ->
                player.setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
            }
            player.setVolume(1f, 1f)
            player.setOnCompletionListener { release(ctx) }
            player.setOnErrorListener { _, _, _ ->
                release(ctx)
                true
            }
            player.prepare()
            try {
                enhancer = LoudnessEnhancer(player.audioSessionId).apply {
                    setTargetGain(boostDb.coerceIn(0, 12) * 100)
                    enabled = true
                }
            } catch (e: Exception) {
                enhancer = null
            }
            mp = player
            player.start()
        } catch (e: Exception) {
            try {
                p?.release()
            } catch (_: Exception) {
            }
            mp = null
            busy = false
            abandonFocus(ctx)
        }
    }

    private fun release(ctx: Context) {
        try {
            enhancer?.release()
        } catch (e: Exception) {
        }
        enhancer = null
        try {
            mp?.release()
        } catch (e: Exception) {
        }
        mp = null
        busy = false
        abandonFocus(ctx)
        val n = pending
        pending = null
        if (n != null) play(ctx, n)
    }

    fun stop(ctx: Context) {
        pending = null
        try {
            enhancer?.release()
        } catch (e: Exception) {
        }
        enhancer = null
        try {
            mp?.release()
        } catch (e: Exception) {
        }
        mp = null
        busy = false
        abandonFocus(ctx)
    }

    private fun requestFocus(ctx: Context) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java) ?: return
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs)
                .build()
            focus = req
            am.requestAudioFocus(req)
        } catch (e: Exception) {
        }
    }

    private fun abandonFocus(ctx: Context) {
        try {
            val am = ctx.getSystemService(AudioManager::class.java) ?: return
            focus?.let { am.abandonAudioFocusRequest(it) }
        } catch (e: Exception) {
        }
        focus = null
    }
}
