package fi.jaakkonen.etuilija.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import fi.jaakkonen.etuilija.model.CardOrder
import fi.jaakkonen.etuilija.model.CardProvider
import kotlin.math.abs

// The NFC status is the first LazyColumn item.
private const val FIRST_CARD_INDEX = 1

internal class CardDrag(
    val provider: CardProvider,
    val originalOrder: List<CardProvider>,
    private val initialTop: Float,
    private val height: Int,
    private val initialFingerY: Float,
) {
    var order by mutableStateOf(originalOrder)
        private set
    var fingerY by mutableFloatStateOf(initialFingerY)
    private val top get() = initialTop + fingerY - initialFingerY
    val settle = Animatable(0f)

    fun updateOrder(list: LazyListState, onMove: () -> Unit) {
        val layout = list.layoutInfo
        val from = order.indexOf(provider) + FIRST_CARD_INDEX
        // Wait for the previous move to be reflected in the layout before evaluating another.
        if (layout.visibleItemsInfo.none { it.key == provider.name && it.index == from }) return
        val center = top + height / 2f
        val target = layout.visibleItemsInfo
            .filter { it.index in FIRST_CARD_INDEX until FIRST_CARD_INDEX + order.size && it.index != from }
            .filter {
                val midpoint = it.offset + layout.beforeContentPadding + it.size / 2f
                if (it.index < from) center < midpoint else center > midpoint
            }
            .maxByOrNull { abs(it.index - from) } ?: return
        // Preserve the viewport when the first visible item's key moves to another slot.
        if (list.firstVisibleItemIndex == from || list.firstVisibleItemIndex == target.index) {
            list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
        order = CardOrder.move(order, provider, target.index - from)
        onMove()
    }

    fun translation(list: LazyListState): Float {
        val layout = list.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull { it.key == provider.name } ?: return 0f
        return (top - item.offset - layout.beforeContentPadding) * (1f - settle.value)
    }
}

internal fun Modifier.reorderCards(
    list: LazyListState,
    order: List<CardProvider>,
    padding: PaddingValues,
    layoutDirection: LayoutDirection,
    onStart: (CardDrag) -> Unit,
    onMove: () -> Unit,
    onFinish: (CardDrag, Boolean) -> Unit,
): Modifier = pointerInput(list, order, padding, layoutDirection) {
    if (order.size < 2) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val left = padding.calculateLeftPadding(layoutDirection).toPx()
        val right = size.width - padding.calculateRightPadding(layoutDirection).toPx()
        if (down.position.x !in left..right) return@awaitEachGesture
        val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        val layout = list.layoutInfo
        val item = layout.visibleItemsInfo.firstOrNull {
            val top = it.offset + layout.beforeContentPadding
            it.index in FIRST_CARD_INDEX until FIRST_CARD_INDEX + order.size && down.position.y >= top && down.position.y < top + it.size
        } ?: return@awaitEachGesture
        val provider = order.firstOrNull { it.name == item.key } ?: return@awaitEachGesture
        val drag = CardDrag(provider, order, (item.offset + layout.beforeContentPadding).toFloat(), item.size, press.position.y)
        var dropped = false
        onStart(drag)
        try {
            while (true) {
                // Claim the gesture before the card's click handler can receive the release.
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == press.id } ?: break
                if (change.isConsumed) break
                change.consume()
                if (event.changes.any { it.id != press.id && it.pressed }) break
                if (!change.pressed) {
                    dropped = true
                    break
                }
                drag.fingerY = change.position.y
                drag.updateOrder(list, onMove)
            }
        } finally {
            onFinish(drag, dropped)
        }
    }
}
