package io.github.ricolehn.wizarr.ui.people

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.ui.app.LocalNavigator
import io.github.ricolehn.wizarr.ui.app.LocalTab
import io.github.ricolehn.wizarr.ui.app.Route
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.PersonAvatar
import io.github.ricolehn.wizarr.ui.components.itemMotion
import io.github.ricolehn.wizarr.ui.components.pressScale
import io.github.ricolehn.wizarr.ui.components.softEnds
import io.github.ricolehn.wizarr.ui.components.travels
import io.github.ricolehn.wizarr.ui.components.usualLines
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant

@Composable
fun Faces(people: List<Person>?, now: Instant, edge: Dp, modifier: Modifier = Modifier, caption: (Person) -> String?) {
    val navigator = LocalNavigator.current
    val tab = LocalTab.current
    val width = 88.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
    val state = rememberLazyListState()
    LazyRow(modifier.softEnds(state), state, contentPadding = PaddingValues(horizontal = edge - 8.dp), userScrollEnabled = people != null) {
        if (people == null) {
            items(5, contentType = { "bone" }) {
                Column(
                    itemMotion().width(width).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Bone(Modifier.size(60.dp), CircleShape)
                    Bone(Modifier.height(14.dp).width(56.dp))
                }
            }
            return@LazyRow
        }
        items(people, key = { it.key }, contentType = { "face" }) { person ->
            val interaction = remember { MutableInteractionSource() }
            Column(
                itemMotion()
                    .width(width)
                    .pressScale(interaction, 0.95f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(interaction, null, onClick = { navigator.open(Route.Person(person.key)) })
                    .padding(horizontal = 2.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PersonAvatar(person, now, Modifier.travels("avatar:$tab:${person.key}"), 60.dp)
                Spacer(Modifier.height(8.dp))
                Text(person.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                caption(person)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.labelSmall,
                        color = WizarrTheme.colors.fgSubtle,
                        maxLines = usualLines,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}
