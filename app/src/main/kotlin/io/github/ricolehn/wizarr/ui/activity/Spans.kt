package io.github.ricolehn.wizarr.ui.activity

import androidx.annotation.StringRes
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.net.Window
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class Step { Day, Week, Month }

data class Bucket(val day: LocalDate, val start: Instant, val end: Instant)

enum class Span(@param:StringRes val label: Int, @param:StringRes val heading: Int, val step: Step, val bars: Int) {
    Week(R.string.span_week, R.string.span_week_heading, Step.Day, 7),
    Month(R.string.span_month, R.string.span_month_heading, Step.Day, 30),
    Quarter(R.string.span_quarter, R.string.span_quarter_heading, Step.Week, 13),
    Year(R.string.span_year, R.string.span_year_heading, Step.Month, 12);

    fun buckets(now: Instant, zone: ZoneId, firstDayOfWeek: DayOfWeek): List<Bucket> {
        val today = now.atZone(zone).toLocalDate()
        val last =
            when (step) {
                Step.Day -> today
                Step.Week -> today.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
                Step.Month -> today.withDayOfMonth(1)
            }
        return List(bars) { index ->
            val day = last.back(bars - 1L - index)
            val end = if (index == bars - 1) now else last.back(bars - 2L - index).atStartOfDay(zone).toInstant()
            Bucket(day, day.atStartOfDay(zone).toInstant(), end)
        }
    }

    private fun LocalDate.back(count: Long): LocalDate =
        when (step) {
            Step.Day -> minusDays(count)
            Step.Week -> minusWeeks(count)
            Step.Month -> minusMonths(count)
        }

    fun window(now: Instant, zone: ZoneId, firstDayOfWeek: DayOfWeek): Window =
        Window(buckets(now, zone, firstDayOfWeek).first().start, now)

    fun before(now: Instant, zone: ZoneId, firstDayOfWeek: DayOfWeek): Window {
        val end = now.atZone(zone)
        val start = window(now, zone, firstDayOfWeek).start!!.atZone(zone)
        return when (step) {
            Step.Day -> Window(start.minusDays(bars.toLong()).toInstant(), end.minusDays(bars.toLong()).toInstant())
            Step.Week -> Window(start.minusWeeks(bars.toLong()).toInstant(), end.minusWeeks(bars.toLong()).toInstant())
            Step.Month -> Window(start.minusMonths(bars.toLong()).toInstant(), end.minusMonths(bars.toLong()).toInstant())
        }
    }
}
