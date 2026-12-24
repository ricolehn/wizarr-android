package io.github.ricolehn.wizarr.ui.app

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.data.repo.Load
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import io.github.ricolehn.wizarr.ui.FailureNotice
import io.github.ricolehn.wizarr.ui.components.Arriving
import io.github.ricolehn.wizarr.ui.components.Bone
import io.github.ricolehn.wizarr.ui.components.Glyph
import io.github.ricolehn.wizarr.ui.components.Notice
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Duration

private enum class Absence { OnItsWay, OutOfReach, Gone }

@Composable
internal fun AbsentPage(
    list: Load<*>,
    onRetry: () -> Unit,
    @StringRes gone: Int,
    @StringRes goneText: Int,
    @DrawableRes goneIcon: Int,
    bones: @Composable ColumnScope.() -> Unit = { HeroBones() },
) {
    val now = LocalRepository.current.clock()
    var isGone by remember { mutableStateOf(false) }
    if (list.value != null && list.at?.let { Duration.between(it, now) < WizarrRepository.LIST_INTERVAL } == true) isGone = true
    val failure = list.failure
    val absence = if (isGone) Absence.Gone else if (failure != null) Absence.OutOfReach else Absence.OnItsWay
    val scroll = rememberScrollState()
    Page(title = "", fold = rememberFold(scroll)) { padding ->
        Arriving(absence, Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().verticalScroll(scroll).padding(padding),
                verticalArrangement = if (it == Absence.OnItsWay) Arrangement.Top else Arrangement.Center,
            ) {
                when (it) {
                    Absence.Gone ->
                        Notice(
                            stringResource(gone),
                            text = stringResource(goneText),
                            art = { Glyph(goneIcon, size = 48.dp, tint = WizarrTheme.colors.fgSubtle) },
                        )
                    Absence.OutOfReach -> if (failure != null) FailureNotice(failure, onRetry)
                    Absence.OnItsWay -> Column(Modifier.fillMaxWidth().padding(16.dp), content = bones)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.HeroBones() {
    Column(
        Modifier.align(Alignment.CenterHorizontally).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Bone(Modifier.size(104.dp), CircleShape)
        Bone(Modifier.width(160.dp).height(28.dp))
        Bone(Modifier.width(200.dp).height(18.dp))
    }
    Bone(Modifier.fillMaxWidth().height(148.dp), MaterialTheme.shapes.large)
}
