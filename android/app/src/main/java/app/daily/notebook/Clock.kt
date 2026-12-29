package app.daily.notebook

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.daily.notebook.core.EMPTY
import app.daily.notebook.core.monthNews
import app.daily.notebook.core.nextMonthNews
import app.daily.notebook.core.nextReminder
import app.daily.notebook.core.reminder
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

/** Wakes for the evening reminder, for a new day in the box, and when a month is over. Set again after a restart, an update and a change of the clock. */
class Clock : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val wait = goAsync(); val b = Keeper.book(c)
        when (i.action) {
            EVENING -> if (b.settings.remind) reminder(b, today())?.let { tell(c, EVENING, "Evening reminder", it) }
            MONTH -> { val month = YearMonth.now().minusMonths(1)
                if (b.settings.tellMonth && b.settings.told.let { it == null || it < month }) monthNews(b, month, today())?.let { news -> tell(c, MONTH, "Month overview", news); Keeper.change(c) { it.copy(settings = it.settings.copy(told = month)) } } }
        }
        Box.draw(c); set(c)
        for (l in Keeper.listeners) l()
        Copies.later(c); Copies.then { wait?.finish() }
    }

    companion object {
        const val EVENING = "evening"; const val MIDNIGHT = "midnight"; const val MONTH = "month"

        fun set(c: Context) {
            val b = Keeper.book(c); val now = LocalDateTime.now()
            alarm(c, EVENING, if (b.settings.remind) nextReminder(now, b.settings.remindAt) else null)
            alarm(c, MONTH, if (b.settings.tellMonth) nextMonthNews(b, now) else null)
            alarm(c, MIDNIGHT, now.toLocalDate().plusDays(1).atStartOfDay().plusSeconds(2), wake = false)
        }

        private fun alarm(c: Context, what: String, at: LocalDateTime?, wake: Boolean = true) {
            val clock = c.getSystemService(AlarmManager::class.java)
            val tap = PendingIntent.getBroadcast(c, 4, Intent(c, Clock::class.java).setAction(what), PendingIntent.FLAG_IMMUTABLE)
            if (at == null) return clock.cancel(tap)
            val ms = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (wake) clock.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, tap) else clock.set(AlarmManager.RTC, ms, tap)        // the box only matters while the screen is on
        }

        private fun tell(c: Context, channel: String, name: String, news: Pair<String, String>) {
            val m = c.getSystemService(NotificationManager::class.java)
            m.createNotificationChannel(NotificationChannel(channel, name, NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
            // when only the spending is missing, a tap opens the entry window at once
            val to = if (channel == EVENING && news.second.startsWith("Did you")) Intent(c, AddActivity::class.java) else Intent(c, MainActivity::class.java).putExtra(MainActivity.PAGE, if (channel == MONTH) "month/${YearMonth.now().minusMonths(1)}" else if (news.first == EMPTY) "planner" else "today")
            m.notify(channel, 1, Notification.Builder(c, channel).setSmallIcon(R.drawable.small).setColor(c.getColor(R.color.ink)).setContentTitle(news.first).setContentText(news.second).setStyle(Notification.BigTextStyle().bigText(news.second))
                .setContentIntent(PendingIntent.getActivity(c, if (channel == MONTH) 6 else 5, to, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).setAutoCancel(true).build())
        }

        fun hide(c: Context) = c.getSystemService(NotificationManager::class.java).cancelAll()
    }
}
