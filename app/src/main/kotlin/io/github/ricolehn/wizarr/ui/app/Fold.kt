package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateTo
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Stable
class Fold(
    internal val scroll: ScrollableState,
    private val beside: ScrollableState?,
    private val patience: Float,
    folded: Boolean = false,
) : NestedScrollConnection {

    var share by mutableFloatStateOf(if (folded) 1f else 0f)
        private set

    internal var way = 0f

    private var travelled = 0f
    private var towardsTop by mutableStateOf(true)
    private var settling: Job? = null

    val atEase: Boolean
        get() = towardsTop || !scroll.canScrollBackward

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0f && canFold) Offset(0f, move(available.y)) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        travel(consumed.y)
        return if (available.y > 0f) Offset(0f, move(available.y)) else Offset.Zero
    }

    private val canFold
        get() = share < 1f && (share > 0f || scroll.canScrollForward || scroll.canScrollBackward)

    private fun move(by: Float): Float {
        if (way <= 0f) return 0f

        settling?.cancel()
        val before = share
        val wanted = before - by / way
        share = wanted.coerceIn(0f, 1f)
        val used = if (share == wanted) by else (before - share) * way
        travel(used)
        return used
    }

    private fun travel(by: Float) {
        if (by == 0f) return
        travelled = if (travelled * by < 0f) by else travelled + by
        if (abs(travelled) >= patience) towardsTop = by > 0f
    }

    internal suspend fun watch() =
        snapshotFlow { scroll.isScrollInProgress }
            .collect { moving ->
                if (!moving && share > 0f && share < 1f && settling?.isActive != true) {
                    settle(if (share > (if (travelled < 0f) 0.3f else 0.7f)) 1f else 0f)
                }
            }

    private suspend fun settle(target: Float) = coroutineScope {
        settling?.cancel()
        settling = launch {
            AnimationState(share).animateTo(target, spring(stiffness = 500f, visibilityThreshold = 0.001f)) { share = value.coerceIn(0f, 1f) }
        }
    }

    suspend fun toTop() = coroutineScope {
        travelled = 0f
        towardsTop = true
        launch { settle(0f) }
        when (scroll) {
            is LazyListState -> scroll.animateScrollToItem(0)
            is ScrollState -> scroll.animateScrollTo(0)
        }
    }

    internal val hidden: Float
        get() = maxOf(scroll.hidden, beside?.hidden ?: 0f)

    private val ScrollableState.hidden: Float
        get() =
            when (this) {
                is ScrollState -> value.toFloat()
                is LazyListState -> if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset.toFloat() else Float.MAX_VALUE
                else -> if (canScrollBackward) Float.MAX_VALUE else 0f
            }
}

@Composable
fun rememberFold(scroll: ScrollableState, beside: ScrollableState? = null): Fold {
    val patience = with(LocalDensity.current) { 32.dp.toPx() }
    val saver = remember(scroll, beside, patience) { Saver<Fold, Boolean>({ it.share > 0.5f }, { Fold(scroll, beside, patience, folded = it) }) }
    return rememberSaveable(scroll, beside, patience, saver = saver) { Fold(scroll, beside, patience) }
}
