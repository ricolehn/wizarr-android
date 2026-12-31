package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemColors
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.ShortNavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.PaneScaffoldDirective
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.NavigationBackHandler
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SinglePaneSceneStrategy
import androidx.navigation3.scene.rememberNavigationEventState
import androidx.navigation3.scene.rememberSceneState
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventTransitionState
import androidx.window.core.layout.WindowSizeClass
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.MessageHost
import io.github.ricolehn.wizarr.ui.components.FillingGlyph
import io.github.ricolehn.wizarr.ui.components.LocalPictures
import io.github.ricolehn.wizarr.ui.components.LocalStageScope
import io.github.ricolehn.wizarr.ui.components.WizarrLogo
import io.github.ricolehn.wizarr.ui.components.fitting
import io.github.ricolehn.wizarr.ui.components.rememberPictures
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.connect.LOGO
import io.github.ricolehn.wizarr.ui.rememberMessages
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

private typealias SceneScope = AnimatedContentTransitionScope<Scene<Route>>

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun MainScreen(repository: WizarrRepository, server: String?, navigator: Navigator = rememberNavigator()) {
    val messages = rememberMessages(repository.scope, server)
    val window = currentWindowAdaptiveInfoV2()
    val height = LocalWindowInfo.current.containerDpSize.height

    val tabs = 256.dp + 64.dp * LocalDensity.current.fontScale

    val wide = window.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) && height >= tabs
    val logo = wide && height >= tabs + 140.dp
    val spacious = logo && window.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_LARGE_LOWER_BOUND)

    val entries = navigator.entries { tab -> remember(navigator, repository) { { route: Route -> screen(tab, route, navigator.stack(tab), repository) } } }
    val listDetail = rememberListDetail(calculatePaneScaffoldDirective(window))
    val scenes = rememberSceneState(entries, listOf(listDetail, SinglePaneSceneStrategy()), onBack = navigator::back)
    val gesture = rememberNavigationEventState(scenes)
    SwipeRelay { NavigationBackHandler(scenes, gesture, onBackCompleted = navigator::back) }

    val shown = remember { Animatable(if (navigator.current.isRoot) 1f else 0f) }
    val before by rememberUpdatedState(scenes.previousScenes.lastOrNull())
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(navigator, gesture, spring) {
        snapshotFlow {
                val swipe = (gesture.transitionState as? NavigationEventTransitionState.InProgress)?.latestEvent?.progress ?: 0f
                when {
                    navigator.current.isRoot -> 1f

                    before?.entries?.any { it.metadata[ROOT] == true } == true -> swipe
                    else -> 0f
                }
            }
            .collectLatest { shown.animateTo(it, spring) }
    }

    val graph = LocalGraph.current
    LaunchedEffect(graph, navigator) {
        graph.wanted.filterNotNull().collect { route ->
            graph.wanted.value = null
            navigator.arrive(route)
        }
    }

    LifecycleResumeEffect(messages) { onPauseOrDispose { messages.dismiss() } }

    val swiping = remember(gesture) { derivedStateOf { gesture.transitionState is NavigationEventTransitionState.InProgress } }
    CompositionLocalProvider(
        LocalSwipingBack provides swiping,
        LocalButtonPlace provides remember { ButtonPlace() },
        LocalNavigator provides navigator,
        LocalPictures provides rememberPictures(repository.pictures),
        LocalMessages provides messages,
        LocalTabsAtBottom provides !wide,
        LocalLogoBeside provides logo,
    ) {
        Row(Modifier.fillMaxSize().background(WizarrTheme.colors.canvas)) {
            if (wide) TabRail(navigator, expanded = spacious, logo)
            Box(
                Modifier.weight(1f)
                    .then(if (wide) Modifier.clipToBounds().consumeWindowInsets(WindowInsets.safeDrawing.only(WindowInsetsSides.Start)) else Modifier)
            ) {
                NavDisplay(
                    scenes,
                    gesture,
                    Modifier.fillMaxSize(),
                    transitionSpec = { if (samePlace()) rearrange() else if (betweenTabs()) fadeThrough() else push() },
                    popTransitionSpec = { if (samePlace()) rearrange() else if (betweenTabs()) fadeThrough() else pop() },
                    predictivePopTransitionSpec = { edge -> predictivePop(edge) },
                )
                MessageHost(
                    messages,
                    Modifier.align(Alignment.BottomCenter)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                        .roomBelow { if (wide) 0.dp else TabBarHeight * shown.value.coerceIn(0f, 1f) },
                )
                if (!wide) {
                    TabBar(
                        navigator,
                        Modifier.align(Alignment.BottomCenter).graphicsLayer {

                            translationY = (1f - shown.value).coerceAtLeast(0f) * size.height
                            alpha = if (shown.value <= 0.01f) 0f else 1f
                        },
                        active = navigator.current.isRoot,
                    )
                }
            }
        }
    }
}

private fun Modifier.roomBelow(room: () -> Dp): Modifier = layout { measurable, constraints ->
    val below = room().roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = -below))
    layout(placeable.width, placeable.height + below) { placeable.place(0, 0) }
}

internal const val ROOT = "root"

@Composable
private fun Navigator.entries(provider: @Composable (Tab) -> (Route) -> NavEntry<Route>): List<NavEntry<Route>> {
    val all =
        Tab.entries.associateWith { tab ->
            rememberDecoratedNavEntries(
                stack(tab),
                listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
                provider(tab),
            )
        }
    return all.getValue(Tab.Home) + if (tab == Tab.Home) emptyList() else all.getValue(tab)
}

internal fun contentKey(tab: Tab, route: Route) = "${tab.name}:$route"

private fun AnimatedContentTransitionScope<out Scene<*>>.betweenTabs(): Boolean {
    fun Scene<*>.tab() = entries.last().contentKey.toString().substringBefore(':')
    return initialState.tab() != targetState.tab()
}

private fun SceneScope.samePlace(): Boolean = initialState.entries.last().contentKey == targetState.entries.last().contentKey

private fun rearrange(): ContentTransform = fadeIn(Motion.enter(200)) togetherWith fadeOut(Motion.exit(120))

private fun fadeThrough(): ContentTransform =
    fadeIn(Motion.enter(240, 60)) + scaleIn(Motion.enter(300, 60), initialScale = 0.97f) togetherWith fadeOut(Motion.exit(90))

private fun push(): ContentTransform =
    fadeIn(Motion.enter(260, 40)) + slideInHorizontally(Motion.move(380)) { it / 9 } togetherWith
        fadeOut(Motion.exit(140)) + slideOutHorizontally(Motion.move(380)) { -it / 14 }

private fun pop(): ContentTransform =
    fadeIn(Motion.enter(260, 40)) + slideInHorizontally(Motion.move(380)) { -it / 14 } togetherWith
        fadeOut(Motion.exit(140)) + slideOutHorizontally(Motion.move(380)) { it / 9 }

private fun predictivePop(edge: Int, millis: Int = SWIPE_MILLIS): ContentTransform {
    val direction = if (edge == NavigationEvent.EDGE_RIGHT) -1 else 1
    return slideInHorizontally(Motion.move(millis)) { -direction * it / 16 } togetherWith
        (scaleOut(Motion.move(millis), 0.88f, TransformOrigin(if (direction > 0) 0.85f else 0.15f, 0.5f)) +
            slideOutHorizontally(Motion.move(millis)) { direction * it / 12 })
}

@Composable
private fun tabColors(): NavigationItemColors {
    val colors = WizarrTheme.colors
    return ShortNavigationBarItemDefaults.colors(
        selectedIconColor = colors.accentText,
        selectedTextColorTopIconPosition = colors.fg,
        selectedTextColorStartIconPosition = colors.accentText,
        selectedIndicatorColor = colors.accentSoft,
        unselectedIconColor = colors.fgMuted,
        unselectedTextColor = colors.fgMuted,
    )
}

@Composable
private fun tabStyle(room: Dp): TextStyle {
    val usual = MaterialTheme.typography.labelMedium
    val largest = with(LocalDensity.current) { 20.dp.toSp() }
    val start = if (usual.fontSize.value > largest.value) usual.copy(fontSize = largest) else usual
    val size = Tab.entries.map { fitting(stringResource(it.label), start, room).fontSize }.minBy { it.value }
    return usual.copy(fontSize = size, lineHeight = usual.lineHeight * (size.value / usual.fontSize.value))
}

@Composable
private fun TabBar(navigator: Navigator, modifier: Modifier = Modifier, active: Boolean = true) {
    val haptics = LocalHapticFeedback.current
    val style = tabStyle(LocalWindowInfo.current.containerDpSize.width / Tab.entries.size - 8.dp)
    Box(modifier.focusProperties { canFocus = active }) {
        ShortNavigationBar(
            containerColor = WizarrTheme.colors.surface,
            windowInsets = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom),
        ) {
            Tab.entries.forEach { tab ->
                ShortNavigationBarItem(
                    selected = navigator.tab == tab,
                    onClick = {
                        if (active) {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            navigator.select(tab)
                        }
                    },
                    icon = { FillingGlyph(tab.icon, tab.filled, navigator.tab == tab, null) },
                    label = { Text(stringResource(tab.label), style = style, maxLines = 1) },
                    colors = tabColors(),
                )
            }
        }
        HorizontalDivider(Modifier.align(Alignment.TopCenter), color = WizarrTheme.colors.line)
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun rememberListDetail(usual: PaneScaffoldDirective): ListDetailSceneStrategy<Route> {

    val keys = LocalInputModeManager.current.inputMode == InputMode.Keyboard
    val directive =
        PaneScaffoldDirective(
            maxHorizontalPartitions = usual.maxHorizontalPartitions,
            horizontalPartitionSpacerSize = 0.dp,
            maxVerticalPartitions = 1,
            verticalPartitionSpacerSize = usual.verticalPartitionSpacerSize,
            defaultPanePreferredWidth = usual.defaultPanePreferredWidth,
            defaultPanePreferredHeight = usual.defaultPanePreferredHeight,
            excludedBounds = usual.excludedBounds,
            shouldAutoFocusCurrentDestination = keys,
        )
    return key(keys) { rememberListDetailSceneStrategy(directive = directive) }
}

@Composable
private fun TabRail(navigator: Navigator, expanded: Boolean, logo: Boolean) {
    val state = rememberWideNavigationRailState(if (expanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed)
    LaunchedEffect(expanded) { if (expanded) state.expand() else state.collapse() }
    val style = tabStyle(if (expanded) 140.dp else 80.dp)
    WideNavigationRail(
        state = state,
        colors = WideNavigationRailDefaults.colors(containerColor = WizarrTheme.colors.surface),
        header =
            if (!logo) null
            else {
                { WizarrLogo(40.dp, Modifier.padding(start = 28.dp, bottom = 12.dp).travels(LOGO, LocalStageScope.current).landing()) }
            },
        arrangement = if (logo) Arrangement.spacedBy(4.dp) else Arrangement.Center,
        contentPadding = if (logo) WideNavigationRailDefaults.ContentPadding else PaddingValues(),
    ) {
        Tab.entries.forEach { tab ->
            WideNavigationRailItem(
                selected = navigator.tab == tab,
                onClick = { navigator.select(tab) },
                icon = { FillingGlyph(tab.icon, tab.filled, navigator.tab == tab, null) },
                label = { Text(stringResource(tab.label), style = style, maxLines = 1) },
                railExpanded = expanded,
                colors = tabColors(),
            )
        }
    }
}

internal val GrowsFromButton: Map<String, Any> =
    NavDisplay.transitionSpec { EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished } +
        NavDisplay.popTransitionSpec { if (betweenTabs()) null else EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished } +
        NavDisplay.predictivePopTransitionSpec { edge -> predictivePop(edge, HOMING_MILLIS) }

internal val PrintsTicket: Map<String, Any> =
    NavDisplay.transitionSpec { fadeIn(Motion.enter(280, 120)) togetherWith fadeOut(Motion.exit(FIRST_MOMENT)) }

internal fun list(key: String, placeholder: @Composable () -> Unit): Map<String, Any> =
    @OptIn(ExperimentalMaterial3AdaptiveApi::class) ListDetailSceneStrategy.listPane(key) { placeholder() }

internal fun detail(key: String): Map<String, Any> =
    @OptIn(ExperimentalMaterial3AdaptiveApi::class) ListDetailSceneStrategy.detailPane(key)
