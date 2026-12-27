package dev.omega24.scree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.omega24.scree.lean
import dev.omega24.scree.slotAt
import kotlin.math.abs

private enum class Touch { Drag, Up }

/**
 * The strip on the right edge. A drag runs through [letters], a double tap locks, a hold opens the home menu.
 * The letters lean away from the finger. The lean is a function of the finger position, so nothing is animated.
 */
@Composable
fun Strip(
    letters: List<Char>,
    showLetters: Boolean,
    onLetter: (Char?) -> Unit, // null when the finger goes up
    onDoubleTap: () -> Unit,
    onHold: (Float) -> Unit, // with the finger's place in the window
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val small = labelStyle(scale = 0.8f)
    val large = labelStyle(scale = 3.6f, light = true)
    val haptics = LocalHapticFeedback.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var finger by remember { mutableStateOf<Float?>(null) }
    val onLetterNow by rememberUpdatedState(onLetter)
    val onDoubleTapNow by rememberUpdatedState(onDoubleTap)
    val onHoldNow by rememberUpdatedState(onHold)

    Canvas(
        modifier
            .onGloballyPositioned { place[0] = it }
            .systemGestureExclusion()
            .semantics {
                contentDescription = "Letters"
                customActions = listOf(
                    CustomAccessibilityAction("Lock the screen") {
                        onDoubleTapNow()
                        true
                    },
                    CustomAccessibilityAction("Home menu") {
                        onHoldNow(0f)
                        true
                    }
                )
            }
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    when (withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { dragOrUp(down.position) }) {
                        null -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHoldNow((place[0]?.positionInRoot()?.y ?: 0f) + down.position.y)
                            untilUp {}
                        }

                        Touch.Up -> withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) {
                            awaitFirstDown()
                        }?.let {
                            it.consume()
                            onDoubleTapNow()
                            untilUp {}
                        }

                        Touch.Drag -> if (letters.isNotEmpty()) {
                            var last = -1
                            try {
                                untilUp { y ->
                                    finger = y.coerceIn(0f, size.height.toFloat())
                                    val slot = slotAt(y, size.height.toFloat(), letters.size)
                                    if (slot != last) {
                                        last = slot
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onLetterNow(letters[slot])
                                    }
                                }
                            } finally {
                                finger = null
                                onLetterNow(null)
                            }
                        }
                    }
                }
            }
    ) {
        val y = finger
        val edge = size.width - 24.dp.toPx()
        if (!showLetters && y == null) {
            drawLine(
                Line,
                Offset(size.width - 11.dp.toPx(), 0f),
                Offset(size.width - 11.dp.toPx(), size.height),
                2.dp.toPx()
            )
            return@Canvas
        }
        val slot = size.height / letters.size
        letters.forEachIndexed { i, letter ->
            val middle = slot * (i + 0.5f)
            val lean = if (y == null) 0f else lean(middle - y, 120.dp.toPx())
            drawMiddle(
                measurer.measure(letter.toString(), small),
                Offset(edge - 56.dp.toPx() * lean, middle),
                1f + 0.35f * lean,
                lerp(Grey, White, lean)
            )
        }
        if (y != null) {
            val letter = letters[slotAt(y, size.height, letters.size)]
            drawMiddle(measurer.measure(letter.toString(), large), Offset(edge - 124.dp.toPx(), y), 1f, White)
        }
    }
}

private fun DrawScope.drawMiddle(text: TextLayoutResult, at: Offset, zoom: Float, color: Color) =
    scale(zoom, at) { drawText(text, color, at - Offset(text.size.width / 2f, text.size.height / 2f)) }

private suspend fun AwaitPointerEventScope.dragOrUp(start: Offset): Touch {
    while (true) {
        val change = awaitPointerEvent().changes.first()
        change.consume()
        if (change.changedToUp() || !change.pressed) return Touch.Up
        if (abs(change.position.y - start.y) > viewConfiguration.touchSlop) return Touch.Drag
    }
}

private suspend fun AwaitPointerEventScope.untilUp(onMove: (Float) -> Unit) {
    while (true) {
        val change = awaitPointerEvent().changes.first()
        change.consume()
        if (!change.pressed) return
        onMove(change.position.y)
    }
}
