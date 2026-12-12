package com.arium.axon.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arium.axon.R

private val TextPrimary = Color(0xFFF9FAFB)
private val BlueAccent = Color(0xFF3B82F6)
private val BorderColor = Color(0xFF334155)
private val RedAccent = Color(0xFFEF4444)

/**
 * Shared control header (issues #20.3 + #24, decided layout):
 * [switch mouse/keyboard] [settings] [⋮ overflow menu with Disconnect].
 * Disconnect moved into the overflow menu so the settings button can
 * take its old place in the header.
 */
@Composable
fun ControlHeader(
    title: String,
    subtitle: String?,
    switchLabelResId: Int,
    onSwitchMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onDisconnect: () -> Unit,
    darkMode: Boolean
) {
    // Issue #20: dark mode. Light is the default; dark keeps the
    // original navy look. TextPrimary below is the dark palette.
    val textPrimary = if (darkMode) TextPrimary else Color(0xFF0F172A)
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = textPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    color = BlueAccent,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        HeaderButton(label = stringResource(id = switchLabelResId), onClick = onSwitchMode, darkMode = darkMode)
        Spacer(modifier = Modifier.width(8.dp))
        HeaderButton(label = "⚙", onClick = onOpenSettings, darkMode = darkMode)
        Spacer(modifier = Modifier.width(8.dp))
        Box {
            HeaderButton(label = "⋮", onClick = { menuExpanded = true }, darkMode = darkMode)
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(id = R.string.disconnect_action),
                            color = RedAccent
                        )
                    },
                    onClick = {
                        menuExpanded = false
                        onDisconnect()
                    }
                )
            }
        }
    }
}

@Composable
private fun HeaderButton(label: String, onClick: () -> Unit, darkMode: Boolean) {
    // Issue #20: dark mode — same palette as ControlHeader above.
    val textPrimary = if (darkMode) TextPrimary else Color(0xFF0F172A)
    val cardBg: (Float) -> Color = { alpha ->
        if (darkMode) Color.White.copy(alpha = alpha)
        else Color.Black.copy(alpha = alpha)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg(0.05f))
            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
    }
}
