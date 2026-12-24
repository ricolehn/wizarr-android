package io.github.ricolehn.wizarr.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.material3.Scaffold
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.navigation3.LocalListDetailSceneScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.components.GlyphButton
import io.github.ricolehn.wizarr.ui.components.LocalPictures
import io.github.ricolehn.wizarr.ui.components.RefreshWizard
import io.github.ricolehn.wizarr.ui.components.Shimmer
import io.github.ricolehn.wizarr.ui.components.refreshes
import io.github.ricolehn.wizarr.ui.components.rememberRefresh
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.launch

val LocalTabsAtBottom = compositionLocalOf { false }

val LocalLogoBeside = compositionLocalOf { false }

val TabBarHeight = 64.dp

@Composable
fun pageInsets(root: Boolean): WindowInsets {
    val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    return if (root && LocalTabsAtBottom.current) sides.add(WindowInsets(bottom = TabBarHeight)) else sides
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
val besideList: Boolean
    @Composable get() = LocalListDetailSceneScope.current != null

val lowWindow: Boolean
    @Composable get() = LocalWindowInfo.current.containerDpSize.height < WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND.dp

@Composable
fun Page(
    title: String,

    fold: Fold,
    modifier: Modifier = Modifier,

    subtitle: String? = null,
    root: Boolean = false,
    large: Boolean = root && !lowWindow,
    navigation: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    fab: @Composable () -> Unit = {},

    bottom: @Composable () -> Unit = {},
    background: @Composable () -> Unit = {},

    onRefresh: (suspend () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val navigator = LocalNavigator.current
    val beside = besideList
    val back: @Composable () -> Unit =
        navigation
            ?: {
                if (!root && !beside) {
                    val here = LocalRoute.current
                    GlyphButton(R.drawable.ic_arrow_back, stringResource(R.string.back), { navigator.backFrom(here) })
                }
            }
    LaunchedEffect(fold) { fold.watch() }
    if (root) {
        val tab = LocalTab.current
        LaunchedEffect(navigator, tab, fold) {

            navigator.reselected.collect { if (it == tab) launch { fold.toTop() } }
        }
    }
    val pictures = LocalPictures.current?.pictures
    val refresh =
        onRefresh?.let {
            rememberRefresh {
                pictures?.reset()
                it()
            }
        }
    Scaffold(

        modifier.refreshes(refresh).nestedScroll(fold),
        topBar = { if (large) LargeBar(title, subtitle, fold, back, actions) else SmallBar(title, subtitle, fold, back, actions) },
        bottomBar = bottom,
        floatingActionButton = fab,
        containerColor = WizarrTheme.colors.canvas,
        contentColor = WizarrTheme.colors.fg,
        contentWindowInsets = pageInsets(root),
    ) { padding ->
        background()
        Box(Modifier.fillMaxSize().endsAt(padding)) {
            Shimmer { content(padding) }
            if (refresh != null) RefreshWizard(refresh, padding, Modifier.align(Alignment.TopCenter))
        }
        ButtonsProtection()
    }
}

private fun Modifier.endsAt(padding: PaddingValues): Modifier = drawWithContent {
    clipRect(top = padding.calculateTopPadding().toPx()) { this@drawWithContent.drawContent() }
}

@Composable
fun PaddingValues.and(horizontal: Dp = 0.dp, top: Dp = 0.dp, bottom: Dp = 0.dp): PaddingValues =
    remember(this, horizontal, top, bottom) { this + PaddingValues(horizontal, top, horizontal, bottom) }

@Composable
private fun ButtonsProtection() {
    Box(Modifier.fillMaxSize(), Alignment.BottomCenter) {
        Box(Modifier.fillMaxWidth().windowInsetsBottomHeight(WindowInsets.tappableElement).background(WizarrTheme.colors.canvas.copy(alpha = 0.88f)))
    }
}
