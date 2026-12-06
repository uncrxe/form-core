package com.formcore.core.designsystem

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs

internal object HorizontalSwipeGuardMath {
    fun shouldAbortForVerticalDrag(
        totalDx: Float,
        totalDy: Float,
        touchSlop: Float,
    ): Boolean = abs(totalDy) > touchSlop && abs(totalDy) >= abs(totalDx)

    fun shouldLockHorizontalDrag(
        totalDx: Float,
        totalDy: Float,
        touchSlop: Float,
    ): Boolean = abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)

    fun consumeHorizontalPostScroll(available: Offset): Offset =
        if (available.x != 0f) Offset(x = available.x, y = 0f) else Offset.Zero

    fun consumeHorizontalPostFling(available: Velocity): Velocity =
        if (available.x != 0f) Velocity(x = available.x, y = 0f) else Velocity.Zero
}

private object HorizontalPostScrollConsumer : NestedScrollConnection {
    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset = HorizontalSwipeGuardMath.consumeHorizontalPostScroll(available)

    override suspend fun onPostFling(
        consumed: Velocity,
        available: Velocity,
    ): Velocity = HorizontalSwipeGuardMath.consumeHorizontalPostFling(available)
}

/**
 * Prevents horizontal swipes inside nested lists, carousels, calendars, and charts from
 * bubbling up to a parent HorizontalPager while keeping taps and vertical scrolling intact.
 */
fun Modifier.preventParentHorizontalSwipe(): Modifier = this
    .nestedScroll(HorizontalPostScrollConsumer)
    .pointerInput(Unit) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var totalX = 0f
            var totalY = 0f
            var lastPosition = down.position
            var lockedHorizontal = false

            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Main)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed || change.isConsumed) break

                val delta = change.position - lastPosition
                lastPosition = change.position
                totalX += delta.x
                totalY += delta.y

                if (!lockedHorizontal) {
                    if (HorizontalSwipeGuardMath.shouldAbortForVerticalDrag(totalX, totalY, touchSlop)) {
                        break
                    }
                    if (HorizontalSwipeGuardMath.shouldLockHorizontalDrag(totalX, totalY, touchSlop)) {
                        lockedHorizontal = true
                        change.consume()
                    }
                } else {
                    change.consume()
                }
            }
        }
    }
