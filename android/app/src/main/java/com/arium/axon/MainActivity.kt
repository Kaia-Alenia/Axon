package com.arium.axon
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import java.util.Locale
import com.arium.axon.network.AppUpdater
import com.arium.axon.network.BluetoothClient
import com.arium.axon.network.InputClient
import com.arium.axon.network.WebSocketClient
import com.arium.axon.theme.AxonTheme
import com.arium.axon.ui.AxonPrefs
import com.arium.axon.ui.ConnectScreen
import com.arium.axon.ui.MainScreen
import com.arium.axon.ui.QrScannerScreen
import com.arium.axon.ui.StartScreen
enum class AppScreen {
    Start,
    Connect,
    Scan,
    Control
}

/** Normalises a stored / system language tag to "es", "en" or "zh". */
private fun normalizeLanguageCode(raw: String?): String {
    val tag = (raw ?: "").trim().lowercase()
    return when {
        tag.startsWith("zh") -> "zh"
        tag.startsWith("en") -> "en"
        tag.startsWith("es") -> "es"
        else -> "es"
    }
}

/**
 * Locale for a language code. Chinese must be Locale.SIMPLIFIED_CHINESE
 * (zh-Hans-CN), not a bare Locale("zh"): a bare "zh" locale did not match
 * the values-zh resources reliably, and the old ES<->EN-only toggle could
 * never return to Chinese at all (issue #11).
 */
private fun localeForLanguage(code: String): Locale = when (normalizeLanguageCode(code)) {
    "zh" -> Locale.SIMPLIFIED_CHINESE
    "en" -> Locale.ENGLISH
    else -> Locale("es")
}

class MainActivity : ComponentActivity(), WebSocketClient.WebSocketConnectionListener, BluetoothClient.ConnectionListener {
    private var webSocketClient: WebSocketClient? = null
    private var bluetoothClient: BluetoothClient? = null
    private var activeClient: InputClient? = null
    private var currentScreen by mutableStateOf(AppScreen.Start)
    private var connectionError by mutableStateOf("")
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences("axon_prefs", MODE_PRIVATE)
        val stored = prefs.getString("language", null)
        val lang = normalizeLanguageCode(stored ?: Locale.getDefault().toLanguageTag())
        val locale = localeForLanguage(lang)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        val context = newBase.createConfigurationContext(config)
        super.attachBaseContext(context)
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webSocketClient = WebSocketClient(this)
        bluetoothClient = BluetoothClient(this)
        // Issue #22: auto-connect. If the user enabled it and a previous
        // connection is saved, reconnect right away without showing the
        // Start screen. On failure the listener sends the user to the
        // Connect screen with the error, as with a manual connection.
        if (AxonPrefs.autoConnect(this)) {
            when (AxonPrefs.lastMode(this)) {
                AxonPrefs.MODE_WIFI -> {
                    val ip = AxonPrefs.lastIp(this)
                    if (!ip.isNullOrBlank()) {
                        val token = AxonPrefs.lastToken(this)
                        val host = if (ip.contains(":")) ip else "$ip:6969"
                        val tokenParam = if (!token.isNullOrBlank()) "?token=$token" else ""
                        currentScreen = AppScreen.Connect
                        activeClient = webSocketClient
                        webSocketClient?.connect("ws://$host/ws$tokenParam")
                    }
                }
                AxonPrefs.MODE_USB -> {
                    currentScreen = AppScreen.Connect
                    activeClient = webSocketClient
                    webSocketClient?.connect("ws://127.0.0.1:6969/ws")
                }
                AxonPrefs.MODE_BLUETOOTH -> {
                    val mac = AxonPrefs.lastBtMac(this)
                    if (!mac.isNullOrBlank()) {
                        currentScreen = AppScreen.Connect
                        activeClient = bluetoothClient
                        bluetoothClient?.connect(mac)
                    }
                }
            }
        }
        enableEdgeToEdge()
        setContent {
            val prefs = remember { getSharedPreferences("axon_prefs", MODE_PRIVATE) }
            // One updater for the whole launch: its cached check result is
            // what keeps the automatic check to once per launch even if the
            // user leaves the Start screen and comes back.
            val appUpdater = remember { AppUpdater(applicationContext) }
            var currentLanguage by remember {
                mutableStateOf(normalizeLanguageCode(prefs.getString("language", null)))
            }
            // Issue #20: dark mode from Settings (axon_prefs, off by
            // default). Held here so toggling it re-themes the whole
            // app at once, including the control screens below.
            var darkMode by remember { mutableStateOf(AxonPrefs.darkMode(this)) }
            AxonTheme(darkTheme = darkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Crossfade(targetState = currentScreen, label = "screenTransition") { screen ->
                        when (screen) {
                            AppScreen.Start -> {
                                StartScreen(
                                    onStart = {
                                        currentScreen = AppScreen.Connect
                                    },
                                    currentLanguage = currentLanguage,
                                    onSelectLanguage = { selected ->
                                        // Any of ES / EN / ZH can be selected
                                        // directly, so Chinese can always be
                                        // reached again (#11).
                                        val newLang = normalizeLanguageCode(selected)
                                        currentLanguage = newLang
                                        prefs.edit().putString("language", newLang).apply()
                                        recreate()
                                    },
                                    updater = appUpdater
                                )
                            }
                            AppScreen.Connect -> {
                                ConnectScreen(
                                    onConnect = { url ->
                                        connectionError = ""
                                        activeClient = webSocketClient
                                        webSocketClient?.connect(url)
                                    },
                                    onConnectBluetooth = { mac ->
                                        connectionError = ""
                                        activeClient = bluetoothClient
                                        bluetoothClient?.connect(mac)
                                    },
                                    onScanQr = {
                                        currentScreen = AppScreen.Scan
                                    },
                                    onBack = {
                                        currentScreen = AppScreen.Start
                                    },
                                    errorMessage = connectionError
                                )
                            }
                            AppScreen.Scan -> {
                                QrScannerScreen(
                                    onQrDetected = { url ->
                                        currentScreen = AppScreen.Connect
                                        connectionError = ""
                                        // Save the scanned PC as the last
                                        // connection (#22), so auto-connect
                                        // can reuse it next launch.
                                        try {
                                            val uri = java.net.URI(url)
                                            val host = uri.host
                                            if (host != null) {
                                                val hostWithPort =
                                                    if (uri.port != -1) "$host:${uri.port}" else host
                                                val token = uri.rawQuery
                                                    ?.split("&")
                                                    ?.firstOrNull { it.startsWith("token=") }
                                                    ?.substringAfter("=")
                                                    ?: ""
                                                AxonPrefs.saveWifiCredentials(
                                                    applicationContext, hostWithPort, token
                                                )
                                                AxonPrefs.saveLastMode(
                                                    applicationContext, AxonPrefs.MODE_WIFI
                                                )
                                            }
                                        } catch (_: Exception) {
                                        }
                                        val wsUrl = try {
                                            val uri = java.net.URI(url)
                                            val query = if (uri.rawQuery != null) "?${uri.rawQuery}" else ""
                                            "ws://${uri.host}:${uri.port}/ws$query"
                                        } catch (e: Exception) {
                                            url.replace("http://", "ws://").replace("/?", "/ws?").replace("http://", "ws://")
                                        }
                                        activeClient = webSocketClient
                                        webSocketClient?.connect(wsUrl)
                                    },
                                    onBack = {
                                        currentScreen = AppScreen.Connect
                                    }
                                )
                            }
                            AppScreen.Control -> {
                                activeClient?.let { client ->
                                    MainScreen(
                                        client = client,
                                        onDisconnect = {
                                            client.disconnect()
                                            currentScreen = AppScreen.Start
                                        },
                                        darkMode = darkMode,
                                        onDarkModeChange = { darkMode = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    override fun onConnected() {
        runOnUiThread {
            currentScreen = AppScreen.Control
            connectionError = ""
        }
    }
    override fun onDisconnected() {
        runOnUiThread {
            currentScreen = AppScreen.Connect
        }
    }
    override fun onError(message: String) {
        runOnUiThread {
            currentScreen = AppScreen.Connect
            connectionError = message
        }
    }
    override fun onDestroy() {
        super.onDestroy()
        // Issue #21: only disconnect when the Activity is really closing.
        // A rotation used to destroy the Activity (and drop Bluetooth);
        // with configChanges in the manifest it is not recreated on
        // rotation any more, and this guard covers any other destroy
        // that is not a real finish.
        if (isFinishing) {
            webSocketClient?.disconnect()
            bluetoothClient?.disconnect()
        }
    }
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (currentScreen == AppScreen.Control) {
            when (event.keyCode) {
                android.view.KeyEvent.KEYCODE_VOLUME_UP -> {
                    if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                        android.util.Log.d("AxonKeys", "Volume UP pressed! Sending volumeup to activeClient")
                        activeClient?.sendKey("volumeup")
                    }
                    return true
                }
                android.view.KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    if (event.action == android.view.KeyEvent.ACTION_DOWN) {
                        android.util.Log.d("AxonKeys", "Volume DOWN pressed! Sending volumedown to activeClient")
                        activeClient?.sendKey("volumedown")
                    }
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
