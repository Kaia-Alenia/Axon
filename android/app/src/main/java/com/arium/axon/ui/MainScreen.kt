package com.arium.axon.ui
import android.app.Activity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.arium.axon.network.InputClient
enum class ControlMode { Mouse, Keyboard }
@Composable
fun MainScreen(
    client: InputClient,
    onDisconnect: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    // Issue #20.3: no bottom tab bar any more. Mouse is the default
    // screen; switching to the keyboard is a button in the header
    // (next to settings / disconnect), not a tab.
    var mode by remember { mutableStateOf(ControlMode.Mouse) }
    var showSettings by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? Activity
    // Issue #20.2: real fullscreen in touchpad mode — hide the status
    // and navigation bars (immersive mode, swipe from the edge brings
    // them back briefly). Restored when leaving fullscreen or when this
    // screen goes away.
    DisposableEffect(fullscreen) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            activity?.window?.let { w ->
                WindowCompat.getInsetsController(w, w.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            showSettings -> SettingsScreen(
                onBack = { showSettings = false },
                darkMode = darkMode,
                onDarkModeChange = onDarkModeChange
            )
            else -> AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    fadeIn(animationSpec = tween(220)) togetherWith fadeOut(animationSpec = tween(180))
                },
                modifier = Modifier.fillMaxSize(),
                label = "mode_switch"
            ) { targetMode ->
                when (targetMode) {
                    ControlMode.Mouse -> TouchpadScreen(
                        client = client,
                        onDisconnect = onDisconnect,
                        onSwitchToKeyboard = { mode = ControlMode.Keyboard },
                        onOpenSettings = { showSettings = true },
                        onFullscreenChange = { fullscreen = it },
                        darkMode = darkMode
                    )
                    ControlMode.Keyboard -> TerminalKeyboardScreen(
                        client = client,
                        onDisconnect = onDisconnect,
                        onSwitchToMouse = { mode = ControlMode.Mouse },
                        onOpenSettings = { showSettings = true },
                        darkMode = darkMode
                    )
                }
            }
        }
    }
}
