package io.github.ricolehn.wizarr.ui.app

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.res.stringResource
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.ui.LocalMessages
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme

@Composable
fun NewInviteButton(expanded: Boolean) {
    val navigator = LocalNavigator.current
    val messages = LocalMessages.current
    val label = stringResource(R.string.new_invite)
    val place = LocalButtonPlace.current
    val lift by animateFloatAsState(messages.height.toFloat(), MaterialTheme.motionScheme.defaultSpatialSpec(), label = "lift")
    ExtendedFloatingActionButton(
        text = { Text(label, style = MaterialTheme.typography.labelLarge) },

        icon = { Glyph(R.drawable.ic_add, label) },
        onClick = { navigator.open(Route.NewInvite()) },
        modifier = Modifier.graphicsLayer { translationY = -lift }.onPlaced { place.coordinates = it },
        expanded = expanded,
        containerColor = WizarrTheme.colors.accentFill,
        contentColor = WizarrTheme.colors.onAccentFill,
    )
}
