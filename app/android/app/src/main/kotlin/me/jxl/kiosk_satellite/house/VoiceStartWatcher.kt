package me.jxl.kiosk_satellite.house

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.net.URI
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Watches input_button.vaca_voice_start over the HA websocket and starts a turn.
 * Token is read from [HouseConfig]; never logged.
 */
class VoiceStartWatcher(
    private val context: Context,
    private val config: HouseConfig,
    private val turns: TurnSilenceController,
) {
    companion object {
        private const val TAG = "VoiceStartWatcher"
    }

    private val running = AtomicBoolean(false)

    fun start() {
        if (config.haToken.isBlank()) {
            Log.w(TAG, "no token; voice start watcher idle")
            return
        }
        if (!running.compareAndSet(false, true)) return
        Thread({
            var backoff = 5_000L
            while (running.get()) {
                try {
                    listenOnce()
                    backoff = 5_000L
                } catch (e: Exception) {
                    Log.w(TAG, "voice channel failed: $e")
                }
                try {
                    Thread.sleep(backoff)
                } catch (_: InterruptedException) {
                    return@Thread
                }
                backoff = (backoff * 2).coerceAtMost(60_000L)
            }
        }, "VoiceStartWatcher").apply { isDaemon = true }.start()
    }

    private fun listenOnce() {
        // Minimal websocket via Java HttpURLConnection is awkward; use okhttp if present.
        // Stub: poll the entity state timestamp every few seconds as a fallback.
        var last = ""
        while (running.get()) {
            val url = java.net.URL("${config.haBaseUrl}/api/states/${config.voiceStartEntity}")
            val conn = (url.openConnection() as java.net.HttpURLConnection).apply {
                connectTimeout = 3000
                readTimeout = 3000
                setRequestProperty("Authorization", "Bearer ${config.haToken}")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().readText()
                    val o = JSONObject(body)
                    val changed = o.optString("last_changed", "")
                    if (last.isNotEmpty() && changed.isNotEmpty() && changed != last) {
                        Log.i(TAG, "voice start button pressed")
                        turns.requestTurn("ha-button")
                    }
                    if (changed.isNotEmpty()) last = changed
                }
            } finally {
                conn.disconnect()
            }
            Thread.sleep(1_000L)
        }
    }
}
