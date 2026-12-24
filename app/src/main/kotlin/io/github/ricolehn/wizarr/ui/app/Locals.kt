package io.github.ricolehn.wizarr.ui.app

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.ricolehn.wizarr.AppGraph
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.data.store.AppSettings

val LocalGraph = staticCompositionLocalOf<AppGraph> { error("No graph") }

val LocalSettings = staticCompositionLocalOf { AppSettings() }

val LocalRepository = staticCompositionLocalOf<WizarrRepository> { error("No repository") }

val LocalRoute = staticCompositionLocalOf<Route> { error("No route") }

val LocalTab = staticCompositionLocalOf { Tab.Home }
