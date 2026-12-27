package dev.omega24.scree.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import dev.omega24.scree.follow
import dev.omega24.scree.lean
import dev.omega24.scree.slotAt
import kotlin.math.abs

private enum class Touch { Drag, Up }

private val Pitch = 14.dp
private val Reach = 84.dp
private val Lean = 44.dp

/**
 * The strip on the right edge. A drag runs through [letters], a tap on one goes there, a double tap locks. A hold
 * opens the home menu above the letters; on them it picks the letter.
 * All of the strip takes touches. The letters rest at its lower end, come to a finger outside them and lean away from
 * it. That is a function of the finger position, so nothing is animated.
 */
@Composable
fun Strip(
    letters: List<Char>,
    onLetter: (Char?) -> Unit, // null when the finger goes up
    onDoubleTap: () -> Unit,
    onHold: (Float) -> Unit, // with the finger's place in the window
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    val small = labelStyle(scale = 0.7f)
    val large = labelStyle(scale = 2.8f)
    val haptics = LocalHapticFeedback.current
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var finger by remember { mutableStateOf<Float?>(null) }
    var top by remember { mutableFloatStateOf(0f) }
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
                    val height = size.height.toFloat()
                    val band = minOf(Pitch.toPx() * letters.size, height)
                    val onLetters = letters.isNotEmpty() && down.position.y > height - band
                    val touch = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { dragOrUp(down.position) }
                    when {
                        touch == Touch.Up -> {
                            val again = withTimeoutOrNull(viewConfiguration.doubleTapTimeoutMillis) { awaitFirstDown() }
                            if (again != null) {
                                again.consume()
                                onDoubleTapNow()
                                untilUp {}
                            } else if (onLetters) {
                                onLetterNow(letters[slotAt(down.position.y - height + band, band, letters.size)])
                                onLetterNow(null)
                            }
                        }

                        onLetters || (touch == Touch.Drag && letters.isNotEmpty()) -> {
                            var last = -1
                            top = height - band
                            val pick = { y: Float ->
                                finger = y.coerceIn(0f, height)
                                top = follow(top, y, band, height - band)
                                val slot = slotAt(y - top, band, letters.size)
                                if (slot != last) {
                                    last = slot
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onLetterNow(letters[slot])
                                }
                            }
                            try {
                                pick(currentEvent.changes.first().position.y)
                                untilUp(pick)
                            } finally {
                                finger = null
                                onLetterNow(null)
                            }
                        }

                        touch == null -> {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onHoldNow((place[0]?.positionInRoot()?.y ?: 0f) + down.position.y)
                            untilUp {}
                        }
                    }
                }
            }
    ) {
        if (letters.isEmpty()) return@Canvas
        val y = finger
        val band = minOf(Pitch.toPx() * letters.size, size.height)
        val start = if (y == null) size.height - band else top
        val slot = band / letters.size
        val edge = size.width - 20.dp.toPx()
        letters.forEachIndexed { i, letter ->
            val middle = start + slot * (i + 0.5f)
            val lean = if (y == null) 0f else lean(middle - y, Reach.toPx())
            drawMiddle(
                measurer.measure(letter.toString(), small),
                Offset(edge - Lean.toPx() * lean, middle),
                1f + 0.3f * lean,
                lerp(Grey, White, lean)
            )
        }
        if (y != null) {
            val letter = letters[slotAt(y - start, band, letters.size)]
            drawMiddle(
                measurer.measure(letter.toString(), large),
                Offset(edge - Lean.toPx() - 48.dp.toPx(), y),
                1f,
                White
            )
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
