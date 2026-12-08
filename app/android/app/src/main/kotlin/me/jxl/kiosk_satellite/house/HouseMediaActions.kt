package me.jxl.kiosk_satellite.house

import android.content.Context
import android.util.Log
import io.flutter.plugin.common.BinaryMessenger
import io.flutter.plugin.common.MethodChannel

/**
 * Dart/native bridge for house play-media (doorbell URL on STREAM_MUSIC).
 * Also exposes screen blank for settings / automations.
 */
class HouseMediaActions(private val context: Context, messenger: BinaryMessenger) {
    companion object {
        private const val CHANNEL = "kiosk_satellite/house"
        private const val TAG = "HouseMedia"
    }

    init {
        MethodChannel(messenger, CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "playMedia" -> {
                    val url = call.argument<String>("url")
                    if (url.isNullOrBlank()) {
                        result.error("bad_args", "url required", null)
                        return@setMethodCallHandler
                    }
                    val volume = (call.argument<Number>("volume")?.toFloat() ?: 100f) / 100f
                    DoorbellPlayer.playUrl(context, url, volume)
                    result.success(null)
                }
                "restoreMusicStream" -> {
                    DoorbellPlayer.restoreMusicStream(context)
                    result.success(null)
                }
                "screenBlank" -> result.success(ScreenBlank.lockNow(context))
                "houseEnabled" -> result.success(HouseBootstrap.config != null)
                else -> result.notImplemented()
            }
        }
        Log.i(TAG, "house media channel ready")
    }
}
