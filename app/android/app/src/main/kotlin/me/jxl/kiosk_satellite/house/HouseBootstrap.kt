package me.jxl.kiosk_satellite.house

import android.content.Context
import android.util.Log

/** Boots lounge house features when private config is present. */
object HouseBootstrap {
    private const val TAG = "HouseBootstrap"
    @Volatile private var remote: HouseRemoteController? = null
    @Volatile private var turns: TurnSilenceController? = null
    @Volatile private var ha: HisenseHaClient? = null
    @Volatile var config: HouseConfig? = null
        private set

    fun start(context: Context) {
        if (remote != null) return
        val cfg = HouseConfig.load(context) ?: return
        config = cfg
        val client = HisenseHaClient(cfg)
        ha = client
        val silence = TurnSilenceController(context.applicationContext, cfg, client)
        turns = silence
        remote = HouseRemoteController(context.applicationContext, cfg, client, silence)
        VoiceStartWatcher(context.applicationContext, cfg, silence).start()
        Log.i(TAG, "house features started")
    }

    fun remote(): HouseRemoteController? = remote
    fun turns(): TurnSilenceController? = turns
}
