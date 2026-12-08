package me.jxl.kiosk_satellite.remote

import android.view.KeyEvent

/** Actions a generic HID key map can emit. House code decides what each means. */
enum class HidAction {
    VOICE,
    VOLUME_UP,
    VOLUME_DOWN,
    MUTE,
    CHANNEL_UP,
    CHANNEL_DOWN,
    DPAD_UP,
    DPAD_DOWN,
    DPAD_LEFT,
    DPAD_RIGHT,
    OK,
    BACK,
    POWER,
    BOOKMARK,
    UNKNOWN,
}

/**
 * Maps Android key codes (and optional scan codes) to [HidAction].
 * Stock map covers common TV remotes; house code can extend it.
 */
class HidKeyMap(
    private val byCode: Map<Int, HidAction> = DEFAULT,
    private val byScan: Map<Int, HidAction> = SCAN_DEFAULT,
) {
    fun actionFor(event: KeyEvent): HidAction {
        byCode[event.keyCode]?.let { return it }
        if (event.keyCode == KeyEvent.KEYCODE_UNKNOWN) {
            byScan[event.scanCode]?.let { return it }
        }
        return HidAction.UNKNOWN
    }

    companion object {
        val DEFAULT: Map<Int, HidAction> = mapOf(
            KeyEvent.KEYCODE_SEARCH to HidAction.VOICE,
            KeyEvent.KEYCODE_VOLUME_UP to HidAction.VOLUME_UP,
            KeyEvent.KEYCODE_VOLUME_DOWN to HidAction.VOLUME_DOWN,
            KeyEvent.KEYCODE_VOLUME_MUTE to HidAction.MUTE,
            KeyEvent.KEYCODE_MUTE to HidAction.MUTE,
            KeyEvent.KEYCODE_CHANNEL_UP to HidAction.CHANNEL_UP,
            KeyEvent.KEYCODE_CHANNEL_DOWN to HidAction.CHANNEL_DOWN,
            KeyEvent.KEYCODE_DPAD_UP to HidAction.DPAD_UP,
            KeyEvent.KEYCODE_DPAD_DOWN to HidAction.DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT to HidAction.DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_RIGHT to HidAction.DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_CENTER to HidAction.OK,
            KeyEvent.KEYCODE_ENTER to HidAction.OK,
            KeyEvent.KEYCODE_BACK to HidAction.BACK,
            KeyEvent.KEYCODE_TV_POWER to HidAction.POWER,
            KeyEvent.KEYCODE_INSERT to HidAction.POWER,
            KeyEvent.KEYCODE_BOOKMARK to HidAction.BOOKMARK,
        )
        val SCAN_DEFAULT: Map<Int, HidAction> = mapOf(
            145 to HidAction.MUTE,
            427 to HidAction.POWER,
        )
    }
}
