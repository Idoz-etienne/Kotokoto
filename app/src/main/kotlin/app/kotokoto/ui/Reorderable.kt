package app.kotokoto.ui

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.zIndex
import app.kotokoto.R

/**
 * Une colonne dont les lignes se déplacent par leur poignée. Le lecteur d'écran propose
 * « Monter » et « Descendre » sur la même poignée.
 */
@Composable
fun <T> ReorderableColumn(
    items: List<T>,
    keyOf: (T) -> String,
    onMove: (from: Int, to: Int) -> Unit,
    row: @Composable (index: Int, item: T, handle: Modifier) -> Unit,
) {
    val heights = remember { mutableMapOf<String, Int>() }
    var draggedKey by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val currentItems by rememberUpdatedState(items)
    val currentOnMove by rememberUpdatedState(onMove)
    val up = stringResource(R.string.move_up)
    val down = stringResource(R.string.move_down)

    fun drag(delta: Float) {
        val index = currentItems.indexOfFirst { keyOf(it) == draggedKey }
        if (index < 0) return
        offset += delta
        val target = if (offset > 0) index + 1 else index - 1
        val neighbour = currentItems.getOrNull(target)?.let { heights[keyOf(it)] }
        if (neighbour == null) {
            // Première ou dernière ligne : elle ne sort pas de la liste.
            offset = 0f
        } else if (kotlin.math.abs(offset) > neighbour / 2f) {
            offset += if (offset > 0) -neighbour.toFloat() else neighbour.toFloat()
            currentOnMove(index, target)
        }
    }

    Column {
        items.forEachIndexed { index, item ->
            val id = keyOf(item)
            key(id) {
                val dragged = draggedKey == id
                val handle = Modifier
                    .pointerInput(id) {
                        detectVerticalDragGestures(
                            onDragStart = {
                                draggedKey = id
                                offset = 0f
                            },
                            onDragEnd = { draggedKey = null },
                            onDragCancel = { draggedKey = null },
                        ) { change, delta ->
                            change.consume()
                            drag(delta)
                        }
                    }
                    .semantics {
                        customActions = buildList {
                            if (index > 0) add(CustomAccessibilityAction(up) { onMove(index, index - 1); true })
                            if (index < items.lastIndex) add(CustomAccessibilityAction(down) { onMove(index, index + 1); true })
                        }
                    }
                Box(
                    Modifier
                        .onSizeChanged { heights[id] = it.height }
                        .zIndex(if (dragged) 1f else 0f)
                        .graphicsLayer { translationY = if (draggedKey == id) offset else 0f },
                ) { row(index, item, handle) }
            }
        }
    }
}
