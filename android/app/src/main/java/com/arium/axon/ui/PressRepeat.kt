package com.arium.axon.ui

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Long-press with repeat (issue #22): fires [onPress] immediately on
 * finger down, then repeats it every [repeatIntervalMs] after
 * [initialDelayMs] until the finger lifts. Used for Backspace and the
 * arrow keys, so holding them deletes / moves repeatedly instead of
 * needing one tap per character or per step.
 */
fun Modifier.repeatPress(
    scope: CoroutineScope,
    initialDelayMs: Long = 400L,
    repeatIntervalMs: Long = 120L,
    onPress: () -> Unit
): Modifier = pointerInput(Unit) {
    detectTapGestures(
        onPress = {
            onPress()
            val job = scope.launch {
                delay(initialDelayMs)
                while (true) {
                    onPress()
                    delay(repeatIntervalMs)
                }
            }
            tryAwaitRelease()
            job.cancel()
        }
    )
}
