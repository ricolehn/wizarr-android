package io.github.ricolehn.wizarr.ui.people

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.data.model.PersonStatus
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.LocalRepository
import io.github.ricolehn.wizarr.ui.components.ButtonKind
import io.github.ricolehn.wizarr.ui.components.ButtonSize
import io.github.ricolehn.wizarr.ui.components.CinemaCard
import io.github.ricolehn.wizarr.ui.components.Phase
import io.github.ricolehn.wizarr.ui.components.WizarrButton
import io.github.ricolehn.wizarr.ui.format
import io.github.ricolehn.wizarr.ui.rememberWork
import io.github.ricolehn.wizarr.ui.theme.Motion
import io.github.ricolehn.wizarr.ui.theme.WizarrTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@Composable
fun AccessCard(person: Person, now: Instant, modifier: Modifier = Modifier) {
    val repository = LocalRepository.current
    val format = format
    val colors = WizarrTheme.colors
    val work = rememberWork(repository.scope)
    var pressed by remember { mutableStateOf("") }
    var choosing by rememberSaveable { mutableStateOf(false) }
    val status = person.status(now)
    val end = person.expires

    @Composable
    fun Choice(label: String, kind: ButtonKind = ButtonKind.Secondary, change: suspend () -> Unit) {

        WizarrButton(
            label,
            { if (work.start { change() }) pressed = label },
            kind = kind,
            size = ButtonSize.Small,
            phase = if (pressed == label) work.phase else Phase.Idle,
            again = true,
        )
    }

    CinemaCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.access), style = MaterialTheme.typography.labelMedium, color = colors.fgMuted)
            val headline =
                when {
                    status == PersonStatus.Disabled -> stringResource(R.string.access_off)
                    end == null -> stringResource(R.string.access_unlimited)
                    status == PersonStatus.Expired -> stringResource(R.string.access_ended_on, format.date(end))
                    else -> stringResource(R.string.access_until, format.date(end))
                }
            val text =
                when {
                    status == PersonStatus.Disabled -> stringResource(R.string.access_off_text)
                    end == null -> stringResource(R.string.access_unlimited_text)
                    status == PersonStatus.Expired -> format.ago(end, now)
                    else -> format.left(end, now)
                }
            AnimatedContent(
                headline to text,
                Modifier.fillMaxWidth(),
                transitionSpec = {

                    (slideInVertically(Motion.enter(380, 60)) { it / 2 } + fadeIn(Motion.enter(260, 80)) togetherWith
                            slideOutVertically(Motion.exit(140)) { -it / 3 } + fadeOut(Motion.exit(90)))
                        .using(SizeTransform(clip = false))
                },
                label = "end",
            ) { (first, second) ->
                Column(Modifier.padding(top = 2.dp, bottom = 16.dp)) {
                    Text(first, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        second,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                            when (status) {
                                PersonStatus.Expiring -> colors.warning
                                PersonStatus.Expired -> colors.danger
                                else -> colors.fgMuted
                            },
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (status == PersonStatus.Disabled) {
                    Choice(stringResource(R.string.access_turn_on), ButtonKind.Primary) {
                        person.accounts.filter { it.disabled == true }.forEach { account ->
                            repository.setDisabled(account, disabled = false)

                            if (account.expires?.isAfter(now) == false) repository.extendAccess(account, 30)
                        }
                    }
                } else {
                    val counted = end != null
                    listOf(7, 30, 365).forEach { days ->
                        Choice(format.step(days, counted)) { person.accounts.forEach { repository.extendAccess(it, days) } }
                    }
                    if (counted) {
                        Choice(stringResource(R.string.access_never)) {
                            person.accounts.filter { it.expires != null }.forEach { repository.setExpiry(it, null) }
                        }
                    }
                    val choose = stringResource(R.string.access_choose)
                    WizarrButton(
                        choose,
                        { if (work.phase != Phase.Working) choosing = true },
                        kind = ButtonKind.Secondary,
                        size = ButtonSize.Small,
                        icon = R.drawable.ic_calendar_month,
                        phase = if (pressed == choose) work.phase else Phase.Idle,
                        again = true,
                    )
                }
            }
            if (end != null && status != PersonStatus.Disabled) {
                Text(
                    stringResource(R.string.access_ends_note),
                    Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.fgSubtle,
                )
            }
        }
    }
    if (choosing) {
        EndDatePicker(end, now, onClose = { choosing = false }) { day ->
            choosing = false
            val until = Format.endOf(day, format.zone)
            if (work.start { person.accounts.forEach { repository.setExpiry(it, until) } }) pressed = format.text(R.string.access_choose)
        }
    }
}

private fun Format.step(days: Int, counted: Boolean): String {
    val years = days / 365
    return when {
        years > 0 -> plural(if (counted) R.plurals.access_add_years else R.plurals.access_in_years, years.toLong())
        else -> plural(if (counted) R.plurals.add_days else R.plurals.access_in_days, days.toLong())
    }
}

@Composable
fun EndDatePicker(selected: Instant?, now: Instant, onClose: () -> Unit, onChoose: (LocalDate) -> Unit) {
    val zone = format.zone
    val today = now.atZone(zone).toLocalDate()
    val start = selected?.atZone(zone)?.toLocalDate()?.takeIf { !it.isBefore(today) } ?: today.plusDays(30)
    val state =
        rememberDatePickerState(
            initialSelectedDateMillis = start.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),

            yearRange = today.year..maxOf(today.year + 10, start.year),
            selectableDates =
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = !dayOf(utcTimeMillis).isBefore(today)

                    override fun isSelectableYear(year: Int) = year >= today.year
                },
        )
    val colors = WizarrTheme.colors
    val picker =
        DatePickerDefaults.colors(
            containerColor = colors.surface2,
            selectedDayContainerColor = colors.accentFill,
            selectedDayContentColor = colors.onAccentFill,
            todayContentColor = colors.accentText,
            todayDateBorderColor = colors.accentText,
        )
    DatePickerDialog(
        onDismissRequest = onClose,
        confirmButton = {
            WizarrButton(
                stringResource(R.string.access_set),
                { state.selectedDateMillis?.let { onChoose(dayOf(it)) } },
                Modifier.padding(end = 8.dp, bottom = 8.dp),
                size = ButtonSize.Small,
                enabled = state.selectedDateMillis != null,
            )
        },
        dismissButton = {
            WizarrButton(stringResource(R.string.cancel), onClose, Modifier.padding(bottom = 8.dp), kind = ButtonKind.Faint, size = ButtonSize.Small)
        },
        shape = MaterialTheme.shapes.extraLargeIncreased,
        colors = picker,
    ) {
        DatePicker(state, colors = picker)
    }
}

private fun dayOf(utcMillis: Long): LocalDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
