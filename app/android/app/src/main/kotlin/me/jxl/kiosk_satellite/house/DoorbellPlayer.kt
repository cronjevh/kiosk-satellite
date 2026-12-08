package me.jxl.kiosk_satellite.house

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.util.Log

/**
 * Plays a doorbell / play-media URL on STREAM_MUSIC after clearing a stream mute.
 * A Live session should call [restoreMusicStream] when it finishes.
 */
object DoorbellPlayer {
    private const val TAG = "DoorbellPlayer"
    private var player: MediaPlayer? = null
    private var savedVolume: Int? = null
    private var savedMuted: Boolean? = null

    fun playUrl(context: Context, url: String, volumeFraction: Float = 1f) {
        Handler(Looper.getMainLooper()).post {
            try {
                ensureMusicAudible(context)
                player?.release()
                val p = MediaPlayer()
                player = p
                p.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                )
                p.setDataSource(url)
                p.setOnPreparedListener {
                    it.setVolume(volumeFraction.coerceIn(0f, 1f), volumeFraction.coerceIn(0f, 1f))
                    it.start()
                    Log.i(TAG, "doorbell playing")
                }
                p.setOnCompletionListener {
                    it.release()
                    if (player === it) player = null
                }
                p.setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (player === mp) player = null
                    true
                }
                p.prepareAsync()
            } catch (e: Exception) {
                Log.w(TAG, "doorbell play failed: $e")
            }
        }
    }

    fun ensureMusicAudible(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            Log.i(TAG, "unmuted STREAM_MUSIC before play")
        }
    }

    /** Cap STREAM_MUSIC for a Live session; pair with [restoreMusicStream]. */
    fun capMusicForLive(context: Context, target: Int) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (savedVolume == null) {
            savedVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            savedMuted = audio.isStreamMute(AudioManager.STREAM_MUSIC)
        }
        ensureMusicAudible(context)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target.coerceIn(0, max), 0)
    }

    fun restoreMusicStream(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val restore = savedVolume ?: return
        if (savedMuted == false && audio.isStreamMute(AudioManager.STREAM_MUSIC)) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
        }
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
        savedVolume = null
        savedMuted = null
        Log.i(TAG, "restored STREAM_MUSIC")
    }
}
