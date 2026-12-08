package me.jxl.kiosk_satellite.house

import android.os.SystemClock
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** HA polling + webhook posts for lounge TV transport and turn mute. */
class HisenseHaClient(private val config: HouseConfig) {
    companion object {
        private const val TAG = "HisenseHa"
        private const val POLL_MS = 5_000L
    }

    private val tvOn = AtomicBoolean(false)
    private val silenceArmed = AtomicBoolean(false)
    private val tvMuted = AtomicReference<Boolean?>(null)
    @Volatile private var running = false

    fun isTvOn(): Boolean = tvOn.get()
    fun isSilenceArmed(): Boolean = silenceArmed.get()
    fun isTvMuted(): Boolean? = tvMuted.get()

    fun start() {
        if (running) return
        if (config.haToken.isBlank()) {
            Log.w(TAG, "no HA token; house HA client idle")
            return
        }
        running = true
        Thread({
            while (running) {
                try {
                    pollPower()
                    pollMute()
                    pollSilenceSwitch()
                } catch (e: Exception) {
                    Log.w(TAG, "poll failed: $e")
                }
                try {
                    Thread.sleep(POLL_MS)
                } catch (_: InterruptedException) {
                    return@Thread
                }
            }
        }, "HisenseHaClient").apply { isDaemon = true }.start()
    }

    fun stop() {
        running = false
    }

    fun postVolume(direction: String) = postWebhook(config.volumeWebhookId, JSONObject().put("direction", direction))
    fun postKey(payload: JSONObject) = postWebhook(config.keyWebhookId, payload)
    fun postTurnMute() = postWebhook(config.turnWebhookId, JSONObject().put("type", "mute"))
    fun postTurnUnmute(): Boolean = postWebhookAwait(config.turnWebhookId, JSONObject().put("type", "unmute"))

    fun readMutedNow(): Boolean? = readState(config.tvMutedEntity)?.let {
        when (it) {
            "on" -> true
            "off" -> false
            else -> null
        }
    }

    private fun pollPower() {
        val state = readState(config.tvPowerEntity) ?: return
        tvOn.set(state == "on")
    }

    private fun pollMute() {
        tvMuted.set(readMutedNow())
    }

    private fun pollSilenceSwitch() {
        val state = readState(config.silenceSwitchEntity)
        silenceArmed.set(state == "on")
    }

    private fun readState(entity: String): String? {
        if (config.haToken.isBlank()) return null
        val url = URL("${config.haBaseUrl}/api/states/$entity")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 3000
            readTimeout = 3000
            setRequestProperty("Authorization", "Bearer ${config.haToken}")
        }
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().readText()
            JSONObject(body).optString("state", "")
        } finally {
            conn.disconnect()
        }
    }

    private fun postWebhook(id: String, payload: JSONObject) {
        if (id.isBlank() || config.haBaseUrl.isBlank()) return
        Thread({
            try {
                postWebhookAwait(id, payload)
            } catch (_: Exception) {
            }
        }, "HisenseWebhook").apply { isDaemon = true }.start()
    }

    private fun postWebhookAwait(id: String, payload: JSONObject): Boolean {
        if (id.isBlank()) return false
        val url = URL("${config.haBaseUrl}/api/webhook/$id")
        val body = payload.toString().toByteArray()
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 3000
            readTimeout = 3000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setFixedLengthStreamingMode(body.size)
        }
        return try {
            conn.outputStream.use { it.write(body) }
            conn.responseCode in 200..299
        } catch (_: Exception) {
            false
        } finally {
            conn.disconnect()
        }
    }
}
