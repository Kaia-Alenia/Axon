package com.arium.axon.ui

import android.content.Context

/**
 * All Axon settings live in one SharedPreferences file ("axon_prefs").
 * New settings from issues #22/#24 go here so every screen reads the
 * same keys: mouse speed, auto-connect (+ last connection), and the
 * terminal keyboard send mode.
 */
object AxonPrefs {
    const val PREFS_NAME = "axon_prefs"

    const val KEY_MOUSE_SPEED = "mouse_speed"
    const val KEY_AUTO_CONNECT = "auto_connect"
    const val KEY_LAST_MODE = "last_mode"
    const val KEY_LAST_BT_MAC = "last_bt_mac"
    const val KEY_KEYBOARD_SEND_MODE = "keyboard_send_mode"
    const val KEY_LAST_IP = "last_ip"
    const val KEY_LAST_TOKEN = "last_token"
    const val KEY_DARK_MODE = "dark_mode"

    const val MODE_WIFI = "wifi"
    const val MODE_USB = "usb"
    const val MODE_BLUETOOTH = "bluetooth"

    const val SEND_IMMEDIATE = "immediate"
    const val SEND_ON_ENTER = "on_enter"

    /** Default mouse speed: the old hard-coded 2.2 in TouchpadScreen. */
    const val DEFAULT_MOUSE_SPEED = 2.2f
    const val MIN_MOUSE_SPEED = 0.5f
    const val MAX_MOUSE_SPEED = 4.0f

    fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun mouseSpeed(context: Context): Float =
        prefs(context).getFloat(KEY_MOUSE_SPEED, DEFAULT_MOUSE_SPEED)
            .coerceIn(MIN_MOUSE_SPEED, MAX_MOUSE_SPEED)

    fun setMouseSpeed(context: Context, value: Float) {
        prefs(context).edit()
            .putFloat(KEY_MOUSE_SPEED, value.coerceIn(MIN_MOUSE_SPEED, MAX_MOUSE_SPEED))
            .apply()
    }

    fun autoConnect(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_CONNECT, false)

    fun setAutoConnect(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_CONNECT, value).apply()
    }

    /**
     * Dark mode (issue #20): off by default, so the app stays light
     * unless the user turns it on in Settings. The touchpad, terminal
     * and settings screens keep their dark navy look when it is on.
     */
    fun darkMode(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DARK_MODE, false)

    fun setDarkMode(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_DARK_MODE, value).apply()
    }

    fun lastMode(context: Context): String? =
        prefs(context).getString(KEY_LAST_MODE, null)

    fun saveLastMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_LAST_MODE, mode).apply()
    }

    fun lastBtMac(context: Context): String? =
        prefs(context).getString(KEY_LAST_BT_MAC, null)

    fun saveLastBtMac(context: Context, mac: String) {
        prefs(context).edit().putString(KEY_LAST_BT_MAC, mac).apply()
    }

    fun keyboardSendMode(context: Context): String =
        prefs(context).getString(KEY_KEYBOARD_SEND_MODE, SEND_IMMEDIATE)
            ?: SEND_IMMEDIATE

    fun setKeyboardSendMode(context: Context, mode: String) {
        prefs(context).edit().putString(KEY_KEYBOARD_SEND_MODE, mode).apply()
    }

    fun lastIp(context: Context): String? =
        prefs(context).getString(KEY_LAST_IP, null)

    fun lastToken(context: Context): String? =
        prefs(context).getString(KEY_LAST_TOKEN, null)

    fun saveWifiCredentials(context: Context, ip: String, token: String) {
        prefs(context).edit()
            .putString(KEY_LAST_IP, ip)
            .putString(KEY_LAST_TOKEN, token)
            .apply()
    }
}
