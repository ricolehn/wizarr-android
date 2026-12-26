package io.github.ricolehn.wizarr.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ricolehn.wizarr.data.model.Picture
import io.github.ricolehn.wizarr.data.model.TopPerson
import io.github.ricolehn.wizarr.data.model.TopTitle
import io.github.ricolehn.wizarr.data.model.Totals
import io.github.ricolehn.wizarr.data.model.WatchEvent
import io.github.ricolehn.wizarr.data.net.ApiFailure
import io.github.ricolehn.wizarr.data.net.Window
import io.github.ricolehn.wizarr.data.repo.Feed
import io.github.ricolehn.wizarr.data.repo.WizarrRepository
import java.time.Duration
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

data class Summary(val span: Span, val now: Totals, val before: Totals, val people: List<TopPerson>, val titles: List<TopTitle>)

data class Bar(val bucket: Bucket, val totals: Totals)

data class Chart(val span: Span, val bars: List<Bar>)

class ActivityModel(private val repository: WizarrRepository) : ViewModel() {
    private val zone = ZoneId.systemDefault()
    private val firstDay = WeekFields.of(Locale.getDefault()).firstDayOfWeek

    private val gate = Semaphore(4)

    private val past = ConcurrentHashMap<Window, Totals>()

    inner class Report(span: Span) {
        val summary =
            Feed(viewModelScope, repository.clock) {
                repository.rest {
                    coroutineScope {
                        val now = repository.clock()
                        val window = span.window(now, zone, firstDay)
                        val totals = async { repository.api.totals(window) }
                        val before = async { repository.api.totals(span.before(now, zone, firstDay)) }
                        val people = async { repository.api.topPeople(window, 5) }
                        val titles = async { repository.api.topTitles(window, 5) }

                        val days = if (totals.await().sessions > MANY) 30 else Duration.between(window.start, now).toDays().toInt() + 1
                        val posters = titles.await().map { it.copy(poster = it.poster ?: Picture.ofTitle(it.title, it.kind, days)) }
                        Summary(span, totals.await(), before.await(), people.await(), posters)
                    }
                }
            }

        val chart =
            Feed(viewModelScope, repository.clock) {
                repository.rest {
                    val now = repository.clock()
                    coroutineScope { Chart(span, span.buckets(now, zone, firstDay).map { async { Bar(it, count(it, it.end == now)) } }.awaitAll()) }
                }
            }

        suspend fun refresh(): ApiFailure? = coroutineScope {
            past.clear()
            val chart = async { chart.refresh() }
            summary.refresh() ?: chart.await()
        }
    }

    private suspend fun count(bucket: Bucket, running: Boolean): Totals {
        val window = Window(bucket.start, bucket.end)
        return past[window]
            ?: gate.withPermit { repository.api.totals(window) }.also { if (!running) past[window] = it }
    }

    private val reports = Span.entries.associateWith { lazy(LazyThreadSafetyMode.NONE) { Report(it) } }

    fun report(span: Span): Report = reports.getValue(span).value

    val latest: Feed<List<WatchEvent>> =
        Feed(viewModelScope, repository.clock) {

            val today = repository.history(1).orEmpty()
            (if (today.size < LATEST) repository.history(7).orEmpty() else today).take(LATEST)
        }

    companion object {
        const val LATEST = 4
        private const val MANY = 1500
        val INTERVAL: Duration = Duration.ofMinutes(5)
    }
}
