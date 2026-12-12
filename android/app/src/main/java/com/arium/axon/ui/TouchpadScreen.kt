package com.arium.axon.ui
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arium.axon.network.UdpClient
import com.arium.axon.network.InputClient
import com.arium.axon.R
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
private val BgGradStart  = Color(0xFF0F172A)
private val BgGradEnd    = Color(0xFF020617)
private val BlueAccent   = Color(0xFF3B82F6)
private val VioletAccent = Color(0xFF8B5CF6)
private val TextPrimary  = Color(0xFFF9FAFB)
private val TextSecond   = Color(0xFF94A3B8)
private val BorderColor  = Color(0xFF334155)
private val RedAccent    = Color(0xFFEF4444)
private data class MediaAction(val labelResId: Int, val key: String, val isHighlight: Boolean = false)
private val quickMediaActions = listOf(
    MediaAction(R.string.media_vol_down, "volumedown"),
    MediaAction(R.string.media_vol_up, "volumeup"),
    MediaAction(R.string.media_mute, "volumemute"),
    MediaAction(R.string.media_prev, "Up", true),
    MediaAction(R.string.media_next, "Down", true),
    MediaAction(R.string.media_play_pause, "space"),
)
// "More" panel (#24): F1-F12 and rarely used keys, kept out of the main
// rows so the touchpad screen stays clean. Brightness is NOT here: the
// server protocol has no brightness command to send (see SettingsScreen).
private val moreFunctionKeys = listOf(
    "F1", "F2", "F3", "F4", "F5", "F6",
    "F7", "F8", "F9", "F10", "F11", "F12",
)
private val moreSpecialKeys = listOf(
    "ESC" to "Escape",
    "TAB" to "Tab",
    "HOME" to "Home",
    "END" to "End",
    "PgUp" to "Prior",
    "PgDn" to "Next",
)
@Composable
fun TouchpadScreen(
    client: InputClient,
    onDisconnect: () -> Unit,
    onSwitchToKeyboard: () -> Unit,
    onOpenSettings: () -> Unit,
    onFullscreenChange: (Boolean) -> Unit,
    darkMode: Boolean
) {
    val context = LocalContext.current
    val serverIp = client.getServerIp()
    val isLocalConnection = serverIp == "127.0.0.1" || serverIp == "localhost"
    val isBluetooth = client is com.arium.axon.network.BluetoothClient
    val useUdp = !isLocalConnection && !isBluetooth && serverIp.isNotEmpty()
    val udpClient = remember(serverIp, useUdp) {
        if (useUdp) UdpClient(serverIp) else null
    }
    DisposableEffect(udpClient) {
        onDispose { udpClient?.close() }
    }
    val accDx = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val accDy = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val lastSendTime = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    val throttleMs = if (isLocalConnection) 12L else 16L
    val lastScrollTime = remember { java.util.concurrent.atomic.AtomicLong(0L) }
    // Issues #19/#20.6: two-finger scroll rework. One scroll step (one
    // wheel click on the PC) per 6 px of finger travel, paced at most one
    // step per 10 ms; the leftover pixels carry over to the next step
    // instead of being dropped, so short swipes scroll a little and long
    // swipes scroll smoothly instead of jumping in bursts.
    val scrollThrottleMs = 10L
    val scrollStepPx = 6f
    val sendMove = { dx: Double, dy: Double ->
        if (!useUdp || udpClient == null) client.sendMove(dx, dy) else udpClient.sendMove(dx, dy)
    }
    val sendScroll = { dy: Double ->
        if (!useUdp || udpClient == null) client.sendScroll(dy) else udpClient.sendScroll(dy)
    }
    val dragChannel = remember {
        Channel<Unit>(
            capacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
    }
    LaunchedEffect(dragChannel) {
        for (signal in dragChannel) {
            val dx = java.lang.Double.longBitsToDouble(accDx.getAndSet(0L))
            val dy = java.lang.Double.longBitsToDouble(accDy.getAndSet(0L))
            if (dx != 0.0 || dy != 0.0) {
                sendMove(dx, dy)
            }
            kotlinx.coroutines.delay(16)
        }
    }
    val focusRequester = remember { FocusRequester() }
    // Issue #11: hideable scroll strip and a fullscreen touchpad mode
    // (whole screen is the touchpad, no other buttons).
    var showScrollStrip by remember { mutableStateOf(true) }
    var fullscreenTouchpad by remember { mutableStateOf(false) }
    var showMorePanel by remember { mutableStateOf(false) }
    // Issue #20.2: MainScreen hides the system bars while this is true,
    // so fullscreen is really fullscreen (immersive mode).
    LaunchedEffect(fullscreenTouchpad) {
        onFullscreenChange(fullscreenTouchpad)
    }
    var textState by remember { mutableStateOf(TextFieldValue("  ", TextRange(2))) }
    // Issue #20: the diff baseline for the hidden text field. While a
    // CJK IME is composing, textState holds the composing text but
    // committedText stays at the last committed buffer, so the diff
    // below never mistakes half-typed pinyin for typed text.
    var committedText by remember { mutableStateOf("  ") }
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
    val coroutineScope = rememberCoroutineScope()
    var touchPos by remember { mutableStateOf<Offset?>(null) }
    // Scroll-strip accumulator: hoisted out of the conditional scroll-strip
    // block — remember() must not be called conditionally in Compose.
    val scrollStripAcc = remember { java.util.concurrent.atomic.AtomicReference(0f) }
    val tapScale = remember { Animatable(0f) }
    var tapPos by remember { mutableStateOf<Offset?>(null) }
    var scrollOffset by remember { mutableStateOf(0f) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(bgStart, bgEnd)
                )
            )
            // Issue #20: with edge-to-edge enabled the content used to
            // draw under the status bar, so the header (and the
            // keyboard-switch button in it) sat half-covered and could
            // not be tapped. The header now always starts below the
            // status bar; in fullscreen the bars are hidden, so the
            // insets are zero and this adds nothing. ConnectScreen
            // already did this; the control screens did not.
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!fullscreenTouchpad) {
                // Issues #20.3 + #24: shared header — [keyboard] [settings]
                // [⋮ menu with Disconnect]. No bottom tab bar any more.
                ControlHeader(
                    title = stringResource(id = R.string.touchpad_title),
                    subtitle = serverIp,
                    switchLabelResId = R.string.switch_to_keyboard,
                    onSwitchMode = onSwitchToKeyboard,
                    onOpenSettings = onOpenSettings,
                    onDisconnect = onDisconnect,
                    darkMode = darkMode
                )
                Spacer(modifier = Modifier.height(10.dp))
                // Issue #20: volume/media row FIRST, at the top, fully
                // visible with no horizontal scroll — every action gets
                // an equal share of the width instead of scrolling off
                // the edge. Labels may wrap to two lines on narrow
                // phones; all six stay on screen.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickMediaActions.forEach { action ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (action.isHighlight) RedAccent.copy(alpha = 0.12f)
                                    else cardBg(0.05f)
                                )
                                .border(
                                    1.dp,
                                    if (action.isHighlight) RedAccent.copy(alpha = 0.35f)
                                    else BorderColor,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable { client.sendKey(action.key) }
                                .padding(horizontal = 4.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(id = action.labelResId),
                                // Issue #20: pale red reads on dark, strong
                                // red on light; the highlight text must stay
                                // readable in both modes.
                                color = if (action.isHighlight) {
                                    if (darkMode) Color(0xFFFCA5A5) else RedAccent
                                } else textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                // Touchpad options (#11b) in their own row, also fully
                // visible: scroll-strip toggle, fullscreen, More.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg(0.05f))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .clickable { showScrollStrip = !showScrollStrip }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(
                                id = if (showScrollStrip) R.string.hide_scroll_strip_short
                                else R.string.show_scroll_strip_short
                            ),
                            color = textSecond,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg(0.05f))
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .clickable { fullscreenTouchpad = true }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.fullscreen_touchpad_short),
                            color = textSecond,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (showMorePanel) BlueAccent.copy(alpha = 0.12f)
                                else cardBg(0.05f)
                            )
                            .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                            .clickable { showMorePanel = !showMorePanel }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(id = R.string.more_action),
                            color = textSecond,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            if (showMorePanel) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg(0.04f))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moreFunctionKeys.forEach { label ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BlueAccent.copy(alpha = 0.08f))
                                    .border(1.dp, BlueAccent.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                    .clickable { client.sendKey(label) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = BlueAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        moreSpecialKeys.forEach { (label, key) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(cardBg(0.05f))
                                    .border(1.dp, BorderColor, RoundedCornerShape(10.dp))
                                    .clickable { client.sendKey(key) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = textSecond,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            // Issue #20.1: click row directly above the touchpad —
            // swiping down off the touchpad lands on the click buttons.
            // The volume/media row moved to the top (#20).
            Row(modifier = Modifier.fillMaxWidth().height(72.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg(0.05f))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    client.sendMouseDown("left")
                                    tryAwaitRelease()
                                    client.sendMouseUp("left")
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.left_click),
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg(0.05f))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    client.sendMouseDown("right")
                                    tryAwaitRelease()
                                    client.sendMouseUp("right")
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.right_click),
                        color = textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                // Dedicated Backspace key (#11c): always sends a real
                // Backspace event to the PC, so it deletes pre-existing
                // text instead of only text typed on the phone.
                // Issue #22: holding it repeats (long-press to delete).
                Box(
                    modifier = Modifier
                        .weight(0.6f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg(0.05f))
                        .border(1.dp, BorderColor, RoundedCornerShape(16.dp))
                        .repeatPress(coroutineScope) { client.sendKey("BackSpace") },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "⌫",
                        color = textPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            }
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg(0.04f))
                        .border(1.dp, BorderColor, RoundedCornerShape(24.dp))
                        .pointerInput(isLocalConnection) {
                            var lastTapTime = 0L
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTime = System.currentTimeMillis()
                                val isDoubleTap = (downTime - lastTapTime) < 300
                                var isDraggingClick = false
                                touchPos = down.position
                                accDx.set(0L)
                                accDy.set(0L)
                                var dragPointerId = down.id
                                val startTime = System.currentTimeMillis()
                                var isDrag = false
                                var totalDist = 0f
                                var lastTwoFingerCenterY: Float? = null
                                var twoFingerScrollAcc = 0f
                                // Issue #9/#11a: two-finger gesture state.
                                var twoFingerTapCandidate = false
                                var twoFingerMaxMove = 0f
                                var twoFingerUsed = false
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val anyPressed = event.changes.any { it.pressed }
                                    if (!anyPressed) {
                                        touchPos = null
                                        val dx = java.lang.Double.longBitsToDouble(accDx.getAndSet(0L))
                                        val dy = java.lang.Double.longBitsToDouble(accDy.getAndSet(0L))
                                        if (dx != 0.0 || dy != 0.0) sendMove(dx, dy)
                                        if (isDraggingClick) {
                                            client.sendMouseUp("left")
                                        } else {
                                            val duration = System.currentTimeMillis() - startTime
                                            if (twoFingerTapCandidate && twoFingerMaxMove < 15f && duration < 300) {
                                                // Two-finger tap = right-click (#11a).
                                                client.sendClick("right")
                                                lastTapTime = System.currentTimeMillis()
                                            } else if (!isDrag && !twoFingerUsed && duration < 200 && totalDist < 15f) {
                                                client.sendClick("left")
                                                lastTapTime = System.currentTimeMillis()
                                                tapPos = down.position
                                                coroutineScope.launch {
                                                    tapScale.snapTo(0f)
                                                    tapScale.animateTo(
                                                        1f,
                                                        tween(280, easing = FastOutSlowInEasing)
                                                    )
                                                    tapPos = null
                                                }
                                            }
                                        }
                                        break
                                    }
                                    val pressedChanges = event.changes.filter { it.pressed }
                                    if (pressedChanges.size == 2) {
                                        twoFingerUsed = true
                                        val p1 = pressedChanges[0].position
                                        val p2 = pressedChanges[1].position
                                        val currentCenterY = (p1.y + p2.y) / 2f
                                        val lastCenterY = lastTwoFingerCenterY
                                        if (lastCenterY != null) {
                                            val deltaY = currentCenterY - lastCenterY
                                            twoFingerMaxMove = max(twoFingerMaxMove, abs(deltaY))
                                            // Issues #19/#20.6: pinch zoom is
                                            // gone, so there is no gesture
                                            // classification any more. Any
                                            // two-finger vertical movement
                                            // scrolls, from the first pixel:
                                            // the old code waited for a
                                            // 12 px classify-then-accumulate
                                            // gate, which dropped short
                                            // swipes entirely, and a real
                                            // pinch could steal a scroll.
                                            // While two fingers are down the
                                            // mouse does not move (the
                                            // one-finger branch below only
                                            // runs with a single finger), so
                                            // a second finger sliding scrolls
                                            // without shaking the cursor.
                                            twoFingerScrollAcc += deltaY
                                            if (abs(twoFingerScrollAcc) >= scrollStepPx) {
                                                val now = System.currentTimeMillis()
                                                val last = lastScrollTime.get()
                                                if (now - last >= scrollThrottleMs) {
                                                    if (lastScrollTime.compareAndSet(last, now)) {
                                                        val dir = if (twoFingerScrollAcc > 0) 1.0 else -1.0
                                                        sendScroll(dir)
                                                        // Keep the leftover
                                                        // pixels: dropping
                                                        // them made long
                                                        // swipes jump.
                                                        twoFingerScrollAcc -= dir.toFloat() * scrollStepPx
                                                    }
                                                }
                                            }
                                            lastTwoFingerCenterY = currentCenterY
                                        } else {
                                            lastTwoFingerCenterY = currentCenterY
                                            twoFingerScrollAcc = 0f
                                            twoFingerTapCandidate = true
                                            twoFingerMaxMove = 0f
                                        }
                                        event.changes.forEach { it.consume() }
                                    } else {
                                        lastTwoFingerCenterY = null
                                        twoFingerScrollAcc = 0f
                                    }
                                    val change = event.changes.firstOrNull { it.id == dragPointerId && it.pressed }
                                        ?: event.changes.firstOrNull { it.pressed }
                                    if (change != null) {
                                        dragPointerId = change.id
                                        touchPos = change.position
                                        val dragAmount = change.position - change.previousPosition
                                        change.consume()
                                        if (pressedChanges.size == 1) {
                                            val dist = kotlin.math.sqrt(dragAmount.x * dragAmount.x + dragAmount.y * dragAmount.y)
                                            totalDist += dist
                                            if (totalDist > 8f) {
                                                isDrag = true
                                                if (isDoubleTap && !isDraggingClick) {
                                                    isDraggingClick = true
                                                    client.sendMouseDown("left")
                                                }
                                            }
                                            // Issue #24: mouse speed from
                                            // Settings (axon_prefs) instead
                                            // of the old fixed 2.2.
                                            val sensitivity = AxonPrefs.mouseSpeed(context).toDouble()
                                            val prevDx = java.lang.Double.longBitsToDouble(accDx.get())
                                            val prevDy = java.lang.Double.longBitsToDouble(accDy.get())
                                            val newDx = prevDx + dragAmount.x.toDouble() * sensitivity
                                            val newDy = prevDy + dragAmount.y.toDouble() * sensitivity
                                            accDx.set(java.lang.Double.doubleToRawLongBits(newDx))
                                            accDy.set(java.lang.Double.doubleToRawLongBits(newDy))
                                            dragChannel.trySend(Unit)
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        touchPos?.let { pos ->
                            drawCircle(
                                color = BlueAccent.copy(alpha = 0.15f),
                                radius = 48.dp.toPx(),
                                center = pos
                            )
                            drawCircle(
                                color = BlueAccent.copy(alpha = 0.6f),
                                radius = 5.dp.toPx(),
                                center = pos
                            )
                        }
                        tapPos?.let { pos ->
                            drawCircle(
                                color = BlueAccent.copy(alpha = 0.3f * (1f - tapScale.value)),
                                radius = 38.dp.toPx() * tapScale.value,
                                center = pos,
                                style = Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "⬡",
                            color = textSecond.copy(alpha = 0.15f),
                            fontSize = 32.sp
                        )
                        Text(
                            text = stringResource(id = R.string.two_finger_hint),
                            color = textSecond.copy(alpha = 0.5f),
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }
                if (showScrollStrip && !fullscreenTouchpad) {
                Spacer(modifier = Modifier.width(12.dp))
                val scrollAcc = scrollStripAcc
                Box(
                    modifier = Modifier
                        .width(62.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardBg(0.04f))
                        .border(1.dp, BorderColor, RoundedCornerShape(24.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                scrollAcc.set(0f)
                                var scrollPointerId = down.id
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val anyPressed = event.changes.any { it.pressed }
                                    if (!anyPressed) break
                                    val change = event.changes.firstOrNull { it.id == scrollPointerId && it.pressed }
                                        ?: event.changes.firstOrNull { it.pressed }
                                    if (change != null) {
                                        scrollPointerId = change.id
                                        val dragAmount = change.position - change.previousPosition
                                        change.consume()
                                        scrollOffset += dragAmount.y
                                        val acc = scrollAcc.get() + dragAmount.y
                                        scrollAcc.set(acc)
                                        if (abs(acc) > 18f) {
                                            val now = System.currentTimeMillis()
                                            val last = lastScrollTime.get()
                                            if (now - last >= scrollThrottleMs) {
                                                if (lastScrollTime.compareAndSet(last, now)) {
                                                    sendScroll(if (acc > 0) 1.0 else -1.0)
                                                    scrollAcc.set(0f)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val step = 22.dp.toPx()
                        val offsetMod = scrollOffset % step
                        var currentY = offsetMod
                        while (currentY < size.height + step) {
                            drawLine(
                                color = BorderColor.copy(alpha = 0.3f),
                                start = Offset(12.dp.toPx(), currentY),
                                end = Offset(size.width - 12.dp.toPx(), currentY),
                                strokeWidth = 1f
                            )
                            currentY += step
                        }
                    }
                    Text(
                        text = stringResource(id = R.string.scroll_label),
                        color = textSecond.copy(alpha = 0.4f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        modifier = Modifier.rotate(90f)
                    )
                }
                }
            }
        }
        if (fullscreenTouchpad) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xCC0F172A))
                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                    .clickable { fullscreenTouchpad = false }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.exit_fullscreen),
                    color = textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        TextField(
            value = textState,
            onValueChange = { newValue ->
                // Issue #20: a CJK IME composes (pinyin -> character)
                // before committing it. While composing, only keep the
                // composing text locally and send nothing, so half-typed
                // pinyin never reaches the PC. The diff baseline is the
                // last committed buffer, not the composing text.
                if (newValue.composition != null) {
                    textState = newValue
                    return@TextField
                }
                val newText = newValue.text
                val oldText = committedText
                textState = TextFieldValue(" ", TextRange(1))
                committedText = " "
                when {
                    newText.length < oldText.length -> client.sendKey("BackSpace")
                    newText.length > oldText.length -> {
                        val added = if (newText.startsWith(oldText)) newText.substring(oldText.length) else newText
                        added.forEach { ch ->
                            when {
                                ch == '\n' -> client.sendKey("Return")
                                ch == ' '  -> client.sendKey("space")
                                else       -> client.sendType(ch.toString())
                            }
                        }
                    }
                }
            },
            modifier = Modifier
                .width(1.dp)
                .height(1.dp)
                .alpha(0f)
                .focusRequester(focusRequester)
                // Issue #11c: the phone delete key used to be swallowed
                // by the IME whenever the local buffer was empty, so it
                // only deleted text typed on the phone. Intercept it here
                // and always send a real Backspace event to the PC, which
                // deletes whatever text is under the PC cursor.
                .onKeyEvent { event ->
                    if (event.key == Key.Backspace && event.type == KeyEventType.KeyDown) {
                        client.sendKey("BackSpace")
                        true
                    } else {
                        false
                    }
                },
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Default,
                autoCorrectEnabled = false,
                // Issue #20: Password forced CJK IMEs to switch to
                // English (a password field cannot take Chinese input),
                // so the keyboard kept flipping the user out of Chinese
                // and he had to switch it back by hand. Plain text
                // keeps the user's current input language/subtype; the
                // composition guard in onValueChange above keeps
                // half-typed pinyin off the PC.
                keyboardType = KeyboardType.Text
            ),
            keyboardActions = KeyboardActions(onAny = {
                client.sendKey("Return")
                textState = TextFieldValue(" ", TextRange(1))
                committedText = " "
            })
        )
    }
}
