package com.arium.axon.ui
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arium.axon.network.InputClient
import com.arium.axon.R
private data class SpecialKey(val label: String, val key: String)
private val functionKeyRow = listOf(
    SpecialKey("F1", "F1"),
    SpecialKey("F2", "F2"),
    SpecialKey("F3", "F3"),
    SpecialKey("F4", "F4"),
    SpecialKey("F5", "F5"),
    SpecialKey("F6", "F6"),
    SpecialKey("F7", "F7"),
    SpecialKey("F8", "F8"),
    SpecialKey("F9", "F9"),
    SpecialKey("F10", "F10"),
    SpecialKey("F11", "F11"),
    SpecialKey("F12", "F12"),
)
private val specialKeyRow = listOf(
    // Dedicated Backspace key (#11c): always sends a real Backspace
    // event to the PC, so it deletes pre-existing PC text, not only
    // text typed on the phone.
    SpecialKey("⌫", "BackSpace"),
    SpecialKey("ESC", "Escape"),
    SpecialKey("TAB", "Tab"),
    SpecialKey("CTRL", "__mod_ctrl"),
    SpecialKey("ALT", "__mod_alt"),
    SpecialKey("HOME", "Home"),
    SpecialKey("END", "End"),
    SpecialKey("PgUp", "Prior"),
    SpecialKey("PgDn", "Next"),
)
private val quickActions = listOf(
    SpecialKey("↑", "Up"),
    SpecialKey("↓", "Down"),
    SpecialKey("←", "Left"),
    SpecialKey("→", "Right"),
)
private val BgGradStart  = Color(0xFF0F172A)
private val BgGradEnd    = Color(0xFF020617)
private val BlueAccent   = Color(0xFF3B82F6)
private val VioletAccent = Color(0xFF8B5CF6)
private val TextPrimary  = Color(0xFFF9FAFB)
private val TextSecond   = Color(0xFF94A3B8)
private val BorderColor  = Color(0xFF334155)
private val GreenAccent  = Color(0xFF10B981)
@Composable
fun TerminalKeyboardScreen(
    client: InputClient,
    onDisconnect: () -> Unit,
    onSwitchToMouse: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val pressScope = rememberCoroutineScope()
    // Issue #20.5: send mode from Settings (axon_prefs). "immediate"
    // sends every character as typed (old behaviour); "on_enter" only
    // fills a local draft and sends it all when Enter is pressed.
    val sendMode = AxonPrefs.keyboardSendMode(context)
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val history = remember { mutableStateListOf<String>() }
    var ctrlActive by remember { mutableStateOf(false) }
    var altActive by remember { mutableStateOf(false) }
    val historyListState = rememberLazyListState()
    var textState by remember { mutableStateOf("") }
    fun sendKey(key: String) {
        val logKey = when (key) {
            "__mod_ctrl" -> if (!ctrlActive) "[CTRL ON]" else "[CTRL OFF]"
            "__mod_alt"  -> if (!altActive)  "[ALT ON]"  else "[ALT OFF]"
            else -> "[$key]"
        }
        if (key != "__mod_ctrl" && key != "__mod_alt") history.add(logKey)
        when {
            key.startsWith("__combo_") -> {
                val parts = key.removePrefix("__combo_").split("_")
                if (parts.size == 2) client.sendKeyCombo(parts[0], parts[1])
            }
            key == "__mod_ctrl" -> { ctrlActive = !ctrlActive; altActive = false }
            key == "__mod_alt"  -> { altActive = !altActive; ctrlActive = false }
            ctrlActive -> { client.sendKeyCombo("ctrl", key.lowercase()); ctrlActive = false }
            altActive  -> { client.sendKeyCombo("alt", key.lowercase()); altActive = false }
            else -> client.sendKey(key)
        }
    }
    BasicTextField(
        value = textState,
        onValueChange = { newText ->
            if (sendMode == AxonPrefs.SEND_ON_ENTER) {
                // Compose mode (#20.5): typing only fills the local
                // draft; nothing goes to the PC until Enter sends it all
                // and clears the draft.
                when {
                    newText.endsWith("\n") -> {
                        val added = if (newText.length > textState.length + 1) {
                            newText.substring(textState.length, newText.length - 1)
                        } else ""
                        val pending = textState + added
                        if (pending.isNotEmpty()) {
                            if (pending.length == 1 && (ctrlActive || altActive)) {
                                sendKey(pending)
                            } else {
                                client.sendType(pending)
                                history.add(pending)
                            }
                        } else if (textState.isNotEmpty()) {
                            history.add(textState)
                        }
                        sendKey("Return")
                        textState = ""
                    }
                    newText.length > textState.length -> {
                        val addedText = newText.substring(textState.length)
                        if (addedText.length == 1 && (ctrlActive || altActive)) {
                            // Ctrl/Alt shortcut, not draft text: send it
                            // now and keep the draft unchanged.
                            sendKey(addedText)
                        } else {
                            textState = newText
                        }
                    }
                    else -> {
                        // Shorter text: the phone delete key edits the
                        // local draft, it does not touch the PC yet.
                        textState = newText
                    }
                }
            } else if (newText.endsWith("\n")) {
                val added = if (newText.length > textState.length + 1) {
                    newText.substring(textState.length, newText.length - 1)
                } else ""
                if (added.isNotEmpty()) {
                    if (added.length == 1 && (ctrlActive || altActive)) {
                        sendKey(added)
                    } else {
                        client.sendType(added)
                        history.add(textState + added)
                    }
                } else if (textState.isNotEmpty()) {
                    history.add(textState)
                }
                sendKey("Return")
                textState = ""
            } else if (newText.length > textState.length) {
                val addedText = newText.substring(textState.length)
                if (addedText.length == 1 && (ctrlActive || altActive)) {
                    sendKey(addedText)
                } else {
                    client.sendType(addedText)
                    textState = newText
                }
            } else if (newText.length < textState.length) {
                sendKey("BackSpace")
                textState = newText
            }
        },
        modifier = Modifier
            .size(0.dp)
            .focusRequester(focusRequester)
            // Issue #11c: when the local buffer is empty the IME swallows
            // the delete key and onValueChange never fires, so nothing is
            // sent to the PC. Intercept Delete here and always send a real
            // Backspace event to the PC. In compose mode (#20.5) a
            // non-empty draft means the delete edits the draft instead,
            // so the event is left to the IME (onValueChange above).
            .onKeyEvent { event ->
                if (event.key == Key.Backspace && event.type == KeyEventType.KeyDown) {
                    if (sendMode == AxonPrefs.SEND_ON_ENTER && textState.isNotEmpty()) {
                        false
                    } else {
                        sendKey("BackSpace")
                        true
                    }
                } else {
                    false
                }
            },
        keyboardOptions = KeyboardOptions(
            imeAction = ImeAction.Default,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Password
        )
    )
    LaunchedEffect(Unit) {
        try { focusRequester.requestFocus(); keyboardController?.show() } catch (_: Exception) {}
    }
    LaunchedEffect(history.size) {
        if (history.isNotEmpty()) historyListState.animateScrollToItem(history.size - 1)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(BgGradStart, BgGradEnd)
                )
            )
            .padding(12.dp)
    ) {
        // Issues #20.3 + #24: shared header — [mouse] [settings]
        // [⋮ menu with Disconnect]. No bottom tab bar any more.
        ControlHeader(
            title = stringResource(id = R.string.terminal_title),
            subtitle = null,
            switchLabelResId = R.string.switch_to_mouse,
            onSwitchMode = onSwitchToMouse,
            onOpenSettings = onOpenSettings,
            onDisconnect = onDisconnect
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                .clickable {
                    focusManager.clearFocus()
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
                .padding(14.dp)
        ) {
            LazyColumn(state = historyListState, modifier = Modifier.fillMaxSize()) {
                item {
                    Text(
                        stringResource(id = R.string.terminal_bridge_msg, client.getServerIp()),
                        color = TextSecond.copy(alpha = 0.5f),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 16.sp
                    )
                }
                items(history) { log ->
                    Text(
                        text = log,
                        color = if (log.startsWith("key:") || log.startsWith("[")) TextSecond else GreenAccent,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        lineHeight = 18.sp
                    )
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("axon:~$ ", color = BlueAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        Text(textState, color = GreenAccent, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text("█", color = BlueAccent.copy(alpha = 0.7f), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        // Issue #20.4: the media row (volume/prev/next) is gone from the
        // keyboard screen — the arrows take its place.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            functionKeyRow.forEach { fk ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(BlueAccent.copy(alpha = 0.08f))
                        .border(1.dp, BlueAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .clickable { sendKey(fk.key) }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        fk.label,
                        color = BlueAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            specialKeyRow.forEach { sk ->
                val isModActive = (sk.key == "__mod_ctrl" && ctrlActive) || (sk.key == "__mod_alt" && altActive)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isModActive) {
                                Brush.horizontalGradient(colors = listOf(BlueAccent, VioletAccent))
                            } else {
                                Brush.horizontalGradient(colors = listOf(Color.White.copy(alpha = 0.05f), Color.White.copy(alpha = 0.05f)))
                            }
                        )
                        .border(1.dp, if (isModActive) Color.Transparent else BorderColor, RoundedCornerShape(10.dp))
                        // Issue #22: holding Backspace repeats.
                        .then(
                            if (sk.key == "BackSpace") Modifier.repeatPress(pressScope) { sendKey(sk.key) }
                            else Modifier.clickable { sendKey(sk.key) }
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        sk.label,
                        color = if (isModActive) Color.White else TextSecond,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickActions.forEach { qa ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(BlueAccent.copy(alpha = 0.1f))
                        .border(1.dp, BlueAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        // Issue #22: holding an arrow key repeats it, so
                        // holding ↑ moves the cursor line by line.
                        .repeatPress(pressScope) { sendKey(qa.key) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        qa.label,
                        color = BlueAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.04f))
                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                stringResource(id = R.string.tap_to_activate),
                color = TextSecond,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}
