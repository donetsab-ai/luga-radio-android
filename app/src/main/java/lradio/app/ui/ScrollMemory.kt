package lradio.app.ui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalConfiguration
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/**
 * Reading position of one page, shared between all layouts of that page.
 *
 * The position is stored as a 0..1 fraction of the scrollable content (plus the first visible
 * item for lazy lists), because rotating the device changes the page width and therefore the
 * content height: a raw pixel offset would end up in a completely different place (or clamp to
 * the very bottom, since the landscape page is much shorter than the portrait one).
 */
@Stable
class ScrollMemory {
    /** 0..1 progress of the scrollable content. */
    var fraction by mutableFloatStateOf(0f)

    /** First visible item of a lazy list. */
    var itemIndex by mutableIntStateOf(0)

    /** Offset inside that item, in pixels. */
    var itemOffset by mutableIntStateOf(0)

    /** True while [itemIndex] / [itemOffset] describe the position (set by a lazy list). */
    var hasItemPosition by mutableStateOf(false)

    /** True once any position has been recorded. */
    var hasPosition by mutableStateOf(false)
}

/** The memories live for the whole process, so a page also reopens where it was left. */
private object ScrollMemoryStore {
    private val memories = mutableMapOf<String, ScrollMemory>()
    fun of(key: String): ScrollMemory = memories.getOrPut(key) { ScrollMemory() }
}

/** Returns the (process-wide) memory of the page with the given [key]. */
@Composable
fun rememberScrollMemory(key: String): ScrollMemory = remember(key) { ScrollMemoryStore.of(key) }

/**
 * [ScrollState] for a `Column` + `verticalScroll` page that remembers its position.
 *
 * The position is restored whenever the effect (re)starts - on the first composition of the
 * page and again on every orientation change - and it is recorded continuously while the user
 * scrolls. [active] lets a caller disable the state while another layout of the same page owns
 * the memory (e.g. MainScreen: the portrait LazyColumn is inactive in landscape).
 */
@Composable
fun rememberRememberedScrollState(
    memory: ScrollMemory,
    active: Boolean = true,
): ScrollState {
    val state = rememberScrollState()
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(state, active, orientation) {
        if (!active) return@LaunchedEffect
        // Value the state settles on after the restore; it must not be written back to the memory
        // (content that loads a bit later grows maxValue and would otherwise shrink the fraction).
        var restoredValue = -1
        if (memory.hasPosition) {
            // Let the new layout (width/height after rotation) be measured first.
            withFrameNanos { }
            val max = snapshotFlow { state.maxValue }.first { it > 0 }
            state.scrollTo((memory.fraction * max).roundToInt().coerceIn(0, max))
            // Let the layout settle, then treat the settled value as the baseline.
            repeat(2) { withFrameNanos { } }
            restoredValue = state.value
        }
        snapshotFlow { state.value to state.maxValue }.collect { (value, max) ->
            if (max > 0 && value != restoredValue) {
                restoredValue = -1 // from now on every change is a real (user) scroll
                memory.fraction = (value.toFloat() / max).coerceIn(0f, 1f)
                memory.hasItemPosition = false
                memory.hasPosition = true
            }
        }
    }
    return state
}

/**
 * [LazyListState] for a `LazyColumn` page that remembers its position.
 *
 * Restoring prefers the stored item index (exact, when the previous layout was a lazy list as
 * well) and falls back to the 0..1 fraction (when the previous layout was a non-lazy scroll
 * container, e.g. the Main screen landscape page).
 */
@Composable
fun rememberRememberedLazyListState(
    memory: ScrollMemory,
    active: Boolean = true,
): LazyListState {
    val state = rememberLazyListState()
    val orientation = LocalConfiguration.current.orientation
    LaunchedEffect(state, active, orientation) {
        if (!active) return@LaunchedEffect
        // Position the list settles on after the restore - not written back to the memory (see the
        // note in rememberRememberedScrollState).
        var restoredIndex = -1
        var restoredOffset = 0
        if (memory.hasPosition) {
            withFrameNanos { }
            val count = snapshotFlow { state.layoutInfo.totalItemsCount }.first { it > 0 }
            val fromItem = memory.hasItemPosition
            val index = if (fromItem) {
                memory.itemIndex.coerceIn(0, count - 1)
            } else {
                (memory.fraction * (count - 1)).roundToInt().coerceIn(0, count - 1)
            }
            state.scrollToItem(index, if (fromItem) memory.itemOffset else 0)
            // Let the list settle (item heights differ between the layouts), then take a baseline.
            repeat(2) { withFrameNanos { } }
            restoredIndex = state.firstVisibleItemIndex
            restoredOffset = state.firstVisibleItemScrollOffset
        }
        snapshotFlow {
            Triple(
                state.layoutInfo.totalItemsCount,
                state.firstVisibleItemIndex,
                state.firstVisibleItemScrollOffset
            )
        }.collect { (count, index, offset) ->
            if (index == restoredIndex && offset == restoredOffset) return@collect
            restoredIndex = -1
            restoredOffset = -1
            memory.itemIndex = index
            memory.itemOffset = offset
            memory.hasItemPosition = true
            memory.hasPosition = true
            memory.fraction = if (count > 1) index.toFloat() / (count - 1) else 0f
        }
    }
    return state
}
