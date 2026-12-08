package me.jxl.kiosk_satellite.house

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.webkit.WebView
import me.jxl.kiosk_satellite.remote.HidAction
import me.jxl.kiosk_satellite.remote.HidKeyMap
import me.jxl.kiosk_satellite.remote.HidRemoteSpec
import org.json.JSONObject

/**
 * Lounge remote: generic HID matcher + house key handling.
 * Voice key fires VOICE_WAKE (via [TurnSilenceController]); transport keys go to HA
 * while the Hisense is on; with TV off the d-pad walks the View Assist ring.
 */
class HouseRemoteController(
    private val appContext: Context,
    private val config: HouseConfig,
    private val ha: HisenseHaClient,
    private val turns: TurnSilenceController,
) {
    companion object {
        private const val TAG = "HouseRemote"
        @Volatile private var instance: HouseRemoteController? = null
        fun get(): HouseRemoteController? = instance
    }

    private val matcher = HidRemoteSpec(
        vendorId = config.remoteVendorId,
        productId = config.remoteProductId,
        names = listOf(config.remoteName),
    )
    private val keys = HidKeyMap()
    private val ringViews = config.ring.map { ViewAssistRing.View(it.path, it.title) }
    @Volatile private var currentPath: String = config.dashboardRoot + "/clock"
    private var activity: Activity? = null

    private val endedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action?.endsWith("VS_ENDED") == true) {
                turns.onVoiceEnded()
            }
        }
    }

    init {
        instance = this
        ha.start()
        val filter = IntentFilter("me.jxl.kiosk_satellite.event.VS_ENDED")
        if (Build.VERSION.SDK_INT >= 33) {
            appContext.registerReceiver(endedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(endedReceiver, filter)
        }
        Log.i(TAG, "house remote armed (wakeOff=${config.wakeOff})")
    }

    fun attachActivity(activity: Activity) {
        this.activity = activity
    }

    fun detachActivity(activity: Activity) {
        if (this.activity === activity) this.activity = null
    }

    fun notePath(path: String) {
        currentPath = path
    }

    /** @return true if the key was consumed. */
    fun onKey(event: KeyEvent): Boolean {
        if (!matcher.matches(event) && event.keyCode != KeyEvent.KEYCODE_SEARCH) {
            // Still accept SEARCH from the lounge remote name/vendor; ignore other devices for transport.
            if (event.keyCode != KeyEvent.KEYCODE_SEARCH) return false
        }
        val fromRemote = matcher.matches(event) || event.keyCode == KeyEvent.KEYCODE_SEARCH
        if (!fromRemote) return false

        if (event.keyCode == KeyEvent.KEYCODE_SEARCH) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                turns.requestTurn("ble-voice-key")
            }
            return true
        }
        if (event.action != KeyEvent.ACTION_DOWN) return true

        val action = keys.actionFor(event)
        val repeat = event.repeatCount > 0
        val tvOn = ha.isTvOn()

        when (action) {
            HidAction.VOICE -> {
                if (!repeat) turns.requestTurn("ble-voice-key")
                return true
            }
            HidAction.VOLUME_UP, HidAction.VOLUME_DOWN -> {
                if (!tvOn) return false
                if (!repeat) ha.postVolume(if (action == HidAction.VOLUME_UP) "up" else "down")
                return true
            }
            HidAction.MUTE -> {
                if (!tvOn) return false
                if (!repeat) ha.postKey(JSONObject().put("type", "mute"))
                return true
            }
            HidAction.CHANNEL_UP, HidAction.CHANNEL_DOWN -> {
                if (!tvOn) return false
                if (!repeat) {
                    ha.postKey(
                        JSONObject().put("type", "channel")
                            .put("direction", if (action == HidAction.CHANNEL_UP) "up" else "down"),
                    )
                }
                return true
            }
            HidAction.DPAD_UP, HidAction.DPAD_DOWN, HidAction.DPAD_LEFT, HidAction.DPAD_RIGHT -> {
                if (tvOn) {
                    if (!repeat) {
                        val dir = when (action) {
                            HidAction.DPAD_UP -> "up"
                            HidAction.DPAD_DOWN -> "down"
                            HidAction.DPAD_LEFT -> "left"
                            else -> "right"
                        }
                        ha.postKey(JSONObject().put("type", "dpad").put("direction", dir))
                    }
                    return true
                }
                if (!repeat) {
                    val step = if (action == HidAction.DPAD_RIGHT || action == HidAction.DPAD_DOWN) 1 else -1
                    stepRing(step)
                }
                return true
            }
            HidAction.OK -> {
                if (tvOn) {
                    if (!repeat) ha.postKey(JSONObject().put("type", "ok"))
                    return true
                }
                // Music view: stub — Music Assistant / Exo toggle lands later.
                return true
            }
            HidAction.BACK -> {
                if (tvOn) {
                    if (!repeat) ha.postKey(JSONObject().put("type", "prev_channel"))
                    return true
                }
                return false
            }
            HidAction.POWER -> {
                if (!repeat) ha.postKey(JSONObject().put("type", "tv_mode"))
                return true
            }
            HidAction.BOOKMARK -> {
                if (!repeat) ha.postKey(JSONObject().put("type", "bookmark"))
                return true
            }
            HidAction.UNKNOWN -> {
                if (!repeat) ha.postKey(JSONObject().put("type", "unknown_key").put("code", event.keyCode))
                return true
            }
        }
    }

    private fun stepRing(step: Int) {
        val index = ViewAssistRing.indexFor(currentPath, config.dashboardRoot, ringViews)
        if (index < 0) return
        val next = ViewAssistRing.step(index, step, ringViews)
        if (next < 0) return
        val target = ringViews[next]
        val path = ViewAssistRing.parentPath(currentPath).ifEmpty { config.dashboardRoot } + "/" + target.path
        Log.i(TAG, "ring ${ringViews[index].title} -> ${target.title} ($path)")
        routeInDashboard(path)
        currentPath = path.substringBefore('?')
    }

    /**
     * Push the path inside the already-loaded dashboard. Never cold-load the camera route.
     */
    private fun routeInDashboard(path: String) {
        val act = activity ?: return
        act.runOnUiThread {
            val web = findWebView(act.window.decorView)
            if (web == null) {
                Log.w(TAG, "no WebView for ring route")
                return@runOnUiThread
            }
            val script = """
                (function() {
                  try {
                    var target = '$path';
                    if (location.pathname + location.search === target) return 'same';
                    history.pushState({}, '', target);
                    window.dispatchEvent(new CustomEvent('location-changed'));
                    window.dispatchEvent(new PopStateEvent('popstate'));
                    return 'routed';
                  } catch (e) { return 'fail'; }
                })()
            """.trimIndent()
            web.evaluateJavascript(script, null)
        }
    }

    private fun findWebView(view: android.view.View): WebView? {
        if (view is WebView) return view
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) {
                findWebView(view.getChildAt(i))?.let { return it }
            }
        }
        return null
    }
}
