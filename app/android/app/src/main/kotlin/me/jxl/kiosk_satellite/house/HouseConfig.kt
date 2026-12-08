package me.jxl.kiosk_satellite.house

import android.content.Context
import android.util.Log
import org.json.JSONObject
import java.io.File

/**
 * Lounge house constants. Loaded at runtime from a private JSON file that is
 * never committed upstream. Secrets (token, webhook ids) stay out of the APK
 * when the file is placed on-device or injected at build into a gitignored path.
 */
data class HouseConfig(
    val haBaseUrl: String,
    val haToken: String,
    val tvPowerEntity: String,
    val tvMutedEntity: String,
    val silenceSwitchEntity: String,
    val voiceStartEntity: String,
    val volumeWebhookId: String,
    val keyWebhookId: String,
    val turnWebhookId: String,
    val audioWebhookId: String,
    val remoteVendorId: Int,
    val remoteProductId: Int,
    val remoteName: String,
    val dashboardRoot: String,
    val ring: List<RingView>,
    val usableMarginDb: Double,
    val silenceTimeoutMs: Long,
    val wakeOff: Boolean,
) {
    data class RingView(val path: String, val title: String)

    companion object {
        private const val TAG = "HouseConfig"
        private const val ASSET = "house/house.json"

        fun load(context: Context): HouseConfig? {
            val candidates = listOf(
                File("/data/local/tmp/kiosk-satellite-house.json"),
                File(context.filesDir, "house.json"),
                File("/sdcard/kiosk-satellite-house.json"),
            )
            for (f in candidates) {
                if (f.isFile) {
                    return try {
                        parse(f.readText(), resolveToken = { envToken() })
                    } catch (e: Exception) {
                        Log.w(TAG, "failed to parse ${f.path}: $e")
                        null
                    }
                }
            }
            return try {
                context.assets.open(ASSET).bufferedReader().use { parse(it.readText(), resolveToken = { envToken() }) }
            } catch (_: Exception) {
                Log.i(TAG, "no house.json; house features idle")
                null
            }
        }

        private fun envToken(): String {
            // Never log. Prefer a runtime file over baking the token into the APK.
            val fromEnv = System.getenv("HOMEASSISTANT_TOKEN")?.trim().orEmpty()
            if (fromEnv.isNotEmpty()) return fromEnv
            val files = listOf(
                File("/data/local/tmp/ha_token"),
                File("/sdcard/ha_token"),
            )
            for (f in files) {
                if (f.isFile) {
                    val t = f.readText().trim()
                    if (t.isNotEmpty()) return t
                }
            }
            return ""
        }

        fun parse(text: String, resolveToken: () -> String = { "" }): HouseConfig {
            val o = JSONObject(text)
            val entities = o.optJSONObject("entities") ?: JSONObject()
            val webhooks = o.optJSONObject("webhooks") ?: JSONObject()
            val remote = o.optJSONObject("remote") ?: JSONObject()
            val va = o.optJSONObject("view_assist") ?: JSONObject()
            val silence = o.optJSONObject("silence") ?: JSONObject()
            val assist = o.optJSONObject("assist") ?: JSONObject()
            val ringJson = va.optJSONArray("ring")
            val ring = mutableListOf<RingView>()
            if (ringJson != null) {
                for (i in 0 until ringJson.length()) {
                    val v = ringJson.getJSONObject(i)
                    ring += RingView(v.getString("path"), v.optString("title", v.getString("path")))
                }
            }
            val tokenInFile = o.optString("ha_token", "")
            return HouseConfig(
                haBaseUrl = o.optString("ha_base_url", "http://192.168.0.117:8123").trimEnd('/'),
                haToken = tokenInFile.ifBlank { resolveToken() },
                tvPowerEntity = entities.optString("tv_power", "binary_sensor.hisense_tv_power"),
                tvMutedEntity = entities.optString("tv_muted", "binary_sensor.hisense_tv_muted"),
                silenceSwitchEntity = entities.optString("silence_switch", "input_boolean.vaca_tv_silence_on_turn"),
                voiceStartEntity = entities.optString("voice_start", "input_button.vaca_voice_start"),
                volumeWebhookId = webhooks.optString("volume", ""),
                keyWebhookId = webhooks.optString("key", ""),
                turnWebhookId = webhooks.optString("turn", ""),
                audioWebhookId = webhooks.optString("audio", ""),
                remoteVendorId = remote.optString("vendor_id", "0x1d5a").removePrefix("0x").toInt(16),
                remoteProductId = remote.optString("product_id", "0xc580").removePrefix("0x").toInt(16),
                remoteName = remote.optString("name", "TV BLE Remote"),
                dashboardRoot = va.optString("dashboard_root", "/view-assist"),
                ring = ring.ifEmpty {
                    listOf(
                        RingView("clock", "Clock"),
                        RingView("music", "Music"),
                        RingView("camera?camera=camera.144_bhz_co_za&timeout=60", "Camera"),
                    )
                },
                usableMarginDb = silence.optDouble("usable_margin_db", 10.0),
                silenceTimeoutMs = silence.optLong("timeout_ms", 10_000L),
                wakeOff = assist.optBoolean("wake_off", true),
            )
        }
    }
}
