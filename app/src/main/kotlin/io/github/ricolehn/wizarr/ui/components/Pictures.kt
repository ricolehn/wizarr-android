package io.github.ricolehn.wizarr.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.pictures.PictureLoader
import io.github.ricolehn.wizarr.data.pictures.request
import io.github.ricolehn.wizarr.ui.theme.Motion
import kotlinx.coroutines.delay

@Immutable
class PictureSource(
    val pictures: PictureLoader,
    val round: Int,
)

val LocalPictures = compositionLocalOf<PictureSource?> { null }

@Composable
fun rememberPictures(pictures: PictureLoader): PictureSource {
    val round by pictures.round.collectAsStateWithLifecycle()
    LifecycleStartEffect(pictures) {
        pictures.reset()
        onStopOrDispose {}
    }
    return remember(pictures, round) { PictureSource(pictures, round) }
}

@Stable
internal class Sight(val model: Any?, round: Int) {
    var here: Boolean? by mutableStateOf(if (model == null) false else null)
    var attempt by mutableIntStateOf(round)
}

@Composable
internal fun rememberSight(picture: Picture?): Sight {
    val source = LocalPictures.current
    val context = LocalContext.current
    val model =
        remember(picture, source?.pictures) {
            if (picture == null || source == null) null
            else picture.request(context, source.pictures).placeholderMemoryCacheKey(picture.name).build()
        }
    return rememberSight(model, source?.round ?: 0)
}

@Composable
internal fun rememberSight(model: Any?, round: Int = 0): Sight {
    val sight = remember(model) { Sight(model, round) }
    if (sight.here == false && sight.attempt != round) SideEffect { sight.attempt = round }
    return sight
}

@Composable
internal fun Shown(sight: Sight, modifier: Modifier, contentDescription: String? = null, colorFilter: ColorFilter? = null) {
    if (sight.model == null) return
    key(sight.attempt) {
        AsyncImage(
            model = sight.model,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop,
            colorFilter = colorFilter,
            onState = {
                when (it) {
                    is AsyncImagePainter.State.Success -> sight.here = true
                    is AsyncImagePainter.State.Error -> sight.here = false
                    else -> if (it.painter != null) sight.here = true
                }
            },
        )
    }
}

@Composable
internal fun rememberSymbol(sight: Sight): State<Float> {
    val shown = remember(sight) { Animatable(if (sight.here == false) 1f else 0f) }
    LaunchedEffect(sight, sight.here) {
        if (sight.here == null) delay(600)
        shown.animateTo(if (sight.here == true) 0f else 1f, Motion.enter(220))
    }
    return shown.asState()
}

@Composable
internal fun rememberLetter(sight: Sight): State<Float> =
    animateFloatAsState(if (sight.here == true) 0f else 1f, Motion.exit(220), label = "letter")
