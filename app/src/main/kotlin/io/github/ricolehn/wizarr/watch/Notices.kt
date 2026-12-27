package io.github.ricolehn.wizarr.watch

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.ricolehn.wizarr.MainActivity
import io.github.ricolehn.wizarr.R
import io.github.ricolehn.wizarr.data.model.Person
import io.github.ricolehn.wizarr.ui.Format
import io.github.ricolehn.wizarr.ui.app.Route
import java.time.Instant

class Notices(private val context: Context) {
    enum class Channel(val id: String, val title: Int, val text: Int, val importance: Int) {
        Joined("joined", R.string.notify_joined, R.string.notify_joined_text, NotificationManagerCompat.IMPORTANCE_DEFAULT),
        Ending("ending", R.string.notify_expiring, R.string.notify_expiring_text, NotificationManagerCompat.IMPORTANCE_DEFAULT),
        Servers("servers", R.string.notify_servers, R.string.notify_servers_text, NotificationManagerCompat.IMPORTANCE_HIGH),
    }

    private val manager = NotificationManagerCompat.from(context)

    val allowed: Boolean
        get() = manager.areNotificationsEnabled()

    fun createChannels() =
        manager.createNotificationChannelsCompat(
            Channel.entries.map {
                NotificationChannelCompat.Builder(it.id, it.importance)
                    .setName(context.getString(it.title))
                    .setDescription(context.getString(it.text))
                    .build()
            }
        )

    fun post(news: News, now: Instant, photo: Bitmap? = null) {
        val format = Format(context.resources)
        when (news) {
            is News.Joined -> {
                val single = news.people.singleOrNull()
                val title =
                    if (single != null) context.getString(R.string.notice_joined, single.name)
                    else format.plural(R.plurals.notice_joined_many, news.people.size.toLong())
                val text =
                    if (single != null) single.servers.mapNotNull { it.first }.joinToString(", ")
                    else news.people.joinToString(", ") { it.name }
                show(
                    JOINED,
                    news.people.first().primary.id,
                    builder(Channel.Joined, title, text, photo)
                        .setContentIntent(open(if (single != null) Route.Person(single.key) else Route.People)),
                )
            }
            is News.Ending ->
                show(
                    ENDING,
                    news.person.primary.id,
                    builder(
                            Channel.Ending,
                            context.getString(R.string.notice_ending, news.person.name, format.until(news.expires, now)),
                            context.getString(R.string.notice_ending_text),
                            photo,
                        )
                        .setContentIntent(open(Route.Person(news.person.key)))
                        .addAction(
                            NotificationCompat.Action.Builder(
                                    R.drawable.ic_more_time,
                                    format.plural(R.plurals.add_days, EXTEND_DAYS.toLong()),
                                    ExtendReceiver.intent(
                                        context,
                                        Extension(news.person.primary.id, news.expires, EXTEND_DAYS),
                                    ),
                                )

                                .setAuthenticationRequired(true)
                                .build()
                        ),
                )
            is News.Settled -> manager.cancel(ENDING, news.account)
            is News.ServerDown ->
                show(
                    SERVER,
                    news.server.id,
                    builder(
                            Channel.Servers,
                            context.getString(R.string.notice_down, news.server.name),
                            context.getString(R.string.notice_down_text),
                        )
                        .setContentIntent(open(Route.Server(news.server.id))),
                )
            is News.ServerBack -> manager.cancel(SERVER, news.id)
        }
    }

    fun extended(extension: Extension, person: Person, until: Instant, now: Instant, photo: Bitmap?) =
        show(
            ENDING,
            extension.account,
            builder(Channel.Ending, person.name, context.getString(R.string.needs_access_done, Format(context.resources).shortDate(until, now)), photo)
                .setContentIntent(open(Route.Person(person.key)))
                .setSilent(true)
                .setTimeoutAfter(20_000),
        )

    fun extendFailed(extension: Extension, person: Person?) =
        show(
            ENDING,
            extension.account,
            builder(
                    Channel.Ending,
                    context.getString(R.string.notice_extend_failed),
                    person?.name ?: context.getString(R.string.notice_open_app),
                )
                .setContentIntent(open(person?.let { Route.Person(it.key) } ?: Route.Home)),
        )

    fun clear() = manager.cancelAll()

    private fun builder(channel: Channel, title: String, text: String, photo: Bitmap? = null) =
        NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(R.drawable.ic_notification)
            .setLargeIcon(photo)
            .setColor(ContextCompat.getColor(context, R.color.logo_red))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))

            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)

    private fun open(route: Route): PendingIntent =
        PendingIntent.getActivity(
            context,
            route.hashCode(),
            MainActivity.intent(context, route).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    @SuppressLint("MissingPermission")
    private fun show(tag: String, id: Int, notice: NotificationCompat.Builder) {
        if (granted(context)) manager.notify(tag, id, notice.build())
    }

    companion object {
        const val EXTEND_DAYS = 30
        private const val JOINED = "joined"
        private const val ENDING = "ending"
        private const val SERVER = "server"

        fun granted(context: Context): Boolean =
            Build.VERSION.SDK_INT < 33 ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}
