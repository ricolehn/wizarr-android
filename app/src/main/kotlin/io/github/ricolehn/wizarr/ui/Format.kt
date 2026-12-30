package io.github.ricolehn.wizarr.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalResources
import io.github.ricolehn.wizarr.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.delay

class Format(private val resources: Resources, val zone: ZoneId = ZoneId.systemDefault()) {
    val locale: Locale = resources.configuration.locales[0]

    fun date(at: Instant): String = date(at.atZone(zone).toLocalDate())

    fun date(day: LocalDate): String = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(day)

    fun shortDate(at: Instant, now: Instant): String {
        val day = at.atZone(zone).toLocalDate()
        val skeleton = if (day.year == now.atZone(zone).year) "MMMd" else "yMMMd"
        return pattern(skeleton).format(day)
    }

    fun day(day: LocalDate, now: Instant): String {
        val today = now.atZone(zone).toLocalDate()
        return when (day) {
            today -> resources.getString(R.string.history_today)
            today.minusDays(1) -> resources.getString(R.string.history_yesterday)
            else -> pattern(if (day.year == today.year) "EEEEMMMMd" else "EEEEMMMMdyyyy").format(day)
        }
    }

    fun time(at: Instant): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withZone(zone).format(at)

    fun pattern(skeleton: String): DateTimeFormatter =
        DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)

    fun left(until: Instant, now: Instant): String {
        val span = Duration.between(now, until)
        return when {
            span.toDays() >= 1 -> plural(R.plurals.days_left, span.toDays())
            span.toHours() >= 1 -> plural(R.plurals.hours_left, span.toHours())
            span.toMinutes() >= 1 -> plural(R.plurals.minutes_left, span.toMinutes())
            else -> resources.getString(R.string.moments_left)
        }
    }

    fun until(at: Instant, now: Instant): String {
        val span = Duration.between(now, at)
        return when {
            span.toDays() >= 1 -> plural(R.plurals.in_days, span.toDays())
            span.toHours() >= 1 -> plural(R.plurals.in_hours, span.toHours())
            span.toMinutes() >= 1 -> plural(R.plurals.in_minutes, span.toMinutes())
            else -> resources.getString(R.string.in_a_moment)
        }
    }

    fun ago(at: Instant, now: Instant, inside: Boolean = false): String {
        val span = Duration.between(at, now)
        return when {
            span.toDays() > 30 -> shortDate(at, now)
            span.toDays() >= 1 -> plural(R.plurals.days_ago, span.toDays())
            span.toHours() >= 1 -> plural(R.plurals.hours_ago, span.toHours())
            span.toMinutes() >= 1 -> plural(R.plurals.minutes_ago, span.toMinutes())
            else -> resources.getString(if (inside) R.string.just_now_inside else R.string.just_now)
        }
    }

    fun duration(span: Duration): String {
        val minutes = span.toMinutes()
        return when {
            minutes < 60 -> resources.getString(R.string.duration_minutes, minutes)
            minutes % 60 == 0L || minutes >= 100 * 60 -> resources.getString(R.string.duration_hours, minutes / 60)
            else -> resources.getString(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
        }
    }

    fun roughDuration(span: Duration): String =
        if (span.toMinutes() < 600) duration(span) else resources.getString(R.string.duration_hours, span.plusMinutes(30).toHours())

    fun days(count: Int): String =
        if (count % 365 == 0 && count > 0) plural(R.plurals.years, count / 365L) else plural(R.plurals.days, count.toLong())

    fun clock(millis: Long): String {
        val seconds = millis / 1000
        val h = seconds / 3600
        val m = seconds / 60 % 60
        val s = seconds % 60
        return if (h > 0) String.format(locale, "%d:%02d:%02d", h, m, s) else String.format(locale, "%d:%02d", m, s)
    }

    fun number(value: Number): String = java.text.NumberFormat.getIntegerInstance(locale).format(value)

    fun plural(id: Int, count: Long): String = resources.getQuantityString(id, count.toInt(), count.toInt())

    fun plural(id: Int, count: Long, vararg values: Any): String = resources.getQuantityString(id, count.toInt(), *values)

    fun text(id: Int, vararg values: Any): String = resources.getString(id, *values)

    companion object {

        fun endOf(day: LocalDate, zone: ZoneId): Instant = day.atTime(LocalTime.of(23, 59, 59)).atZone(zone).toInstant()
    }
}

val format: Format
    @Composable @ReadOnlyComposable get() = Format(LocalResources.current)

@Composable
fun rememberNow(clock: () -> Instant, every: Duration = Duration.ofSeconds(20)): State<Instant> =
    produceState(clock(), clock, every) {
        while (true) {
            delay(every.toMillis())
            value = clock()
        }
    }
