package com.arium.axon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arium.axon.R

private val BgGradStart = Color(0xFF0F172A)
private val BgGradEnd = Color(0xFF020617)
private val BlueAccent = Color(0xFF3B82F6)
private val TextPrimary = Color(0xFFF9FAFB)
private val TextSecond = Color(0xFF94A3B8)
private val BorderColor = Color(0xFF334155)

/**
 * Settings screen (issue #24): mouse speed slider, auto-connect toggle
 * (issue #22) and terminal keyboard send mode (issue #20.5). Every
 * change is saved to axon_prefs immediately.
 *
 * Brightness is intentionally NOT here: no brightness command exists in
 * the server protocol (only move/click/mousedown/mouseup/scroll/type/
 * key/keycombo), so there is nothing for a brightness button to send.
 * That needs a server-side command first.
 */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var speed by remember { mutableStateOf(AxonPrefs.mouseSpeed(context)) }
    var autoConnect by remember { mutableStateOf(AxonPrefs.autoConnect(context)) }
    var sendMode by remember { mutableStateOf(AxonPrefs.keyboardSendMode(context)) }
    // Issue #20: dark mode. Light is the default; dark keeps the
    // original navy look. The file-private BgGradStart/BgGradEnd/
    // TextPrimary/TextSecond vals below are the dark palette; the
    // locals resolve to the active one.
    val bgStart = if (darkMode) BgGradStart else Color(0xFFFFFFFF)
    val bgEnd = if (darkMode) BgGradEnd else Color(0xFFF1F5F9)
    val textPrimary = if (darkMode) TextPrimary else Color(0xFF0F172A)
    val textSecond = if (darkMode) TextSecond else Color(0xFF475569)
    // Card backgrounds: faint white on dark, faint black on light.
    val cardBg: (Float) -> Color = { alpha ->
        if (darkMode) Color.White.copy(alpha = alpha)
        else Color.Black.copy(alpha = alpha)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgStart, bgEnd)
                )
            )
            // Issue #20: with edge-to-edge enabled the content used to
            // draw under the status bar. Same fix as the other screens.
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg(0.06f))
                    .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                    .clickable { onBack() },
                contentAlignment = Alignment.Center
            ) {
                Text(text = "‹", color = textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(id = R.string.settings_title),
                color = textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        // Mouse speed (#24): 0.5x (slow) to 4.0x (fast), 0.1 steps.
        Text(
            text = stringResource(id = R.string.settings_mouse_speed),
            color = textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Slider(
                value = speed,
                onValueChange = {
                    speed = it
                    AxonPrefs.setMouseSpeed(context, it)
                },
                valueRange = AxonPrefs.MIN_MOUSE_SPEED..AxonPrefs.MAX_MOUSE_SPEED,
                steps = 34,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = String.format("%.1f×", speed),
                color = BlueAccent,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            text = stringResource(id = R.string.settings_mouse_speed_hint),
            color = textSecond,
            fontSize = 12.sp,
            lineHeight = 16.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Auto-connect (#22): reopen the app already connected to the
        // last PC, using the last mode + IP/token or Bluetooth MAC.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.settings_auto_connect),
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.settings_auto_connect_hint),
                    color = textSecond,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = autoConnect,
                onCheckedChange = {
                    autoConnect = it
                    AxonPrefs.setAutoConnect(context, it)
                }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Issue #20: dark mode. Light is the default; the toggle
        // persists in axon_prefs and switches the whole app at once.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.settings_dark_mode),
                    color = textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(id = R.string.settings_dark_mode_hint),
                    color = textSecond,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = darkMode,
                onCheckedChange = {
                    AxonPrefs.setDarkMode(context, it)
                    onDarkModeChange(it)
                }
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Terminal keyboard send mode (#20.5).
        Text(
            text = stringResource(id = R.string.settings_keyboard_send_mode),
            color = textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        SendModeOption(
            selected = sendMode == AxonPrefs.SEND_IMMEDIATE,
            title = stringResource(id = R.string.settings_send_immediate),
            description = stringResource(id = R.string.settings_send_immediate_desc),
            onClick = {
                sendMode = AxonPrefs.SEND_IMMEDIATE
                AxonPrefs.setKeyboardSendMode(context, AxonPrefs.SEND_IMMEDIATE)
            }
       ,
            darkMode = darkMode
        )
        Spacer(modifier = Modifier.height(8.dp))
        SendModeOption(
            selected = sendMode == AxonPrefs.SEND_ON_ENTER,
            title = stringResource(id = R.string.settings_send_on_enter),
            description = stringResource(id = R.string.settings_send_on_enter_desc),
            onClick = {
                sendMode = AxonPrefs.SEND_ON_ENTER
                AxonPrefs.setKeyboardSendMode(context, AxonPrefs.SEND_ON_ENTER)
            }
       ,
            darkMode = darkMode
        )
    }
}

@Composable
private fun SendModeOption(
    selected: Boolean,
    title: String,
    description: String,
    onClick: () -> Unit,
    darkMode: Boolean
) {
    // Issue #20: same dark-mode palette as the parent screen.
    val textPrimary = if (darkMode) TextPrimary else Color(0xFF0F172A)
    val textSecond = if (darkMode) TextSecond else Color(0xFF475569)
    // Card backgrounds: faint white on dark, faint black on light.
    val cardBg: (Float) -> Color = { alpha ->
        if (darkMode) Color.White.copy(alpha = alpha)
        else Color.Black.copy(alpha = alpha)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (selected) BlueAccent.copy(alpha = 0.12f)
                else cardBg(0.05f)
            )
            .border(
                1.dp,
                if (selected) BlueAccent.copy(alpha = 0.5f) else BorderColor,
                RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Column {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = description,
                color = textSecond,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
    }
}
