package app.daily.notebook

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import app.daily.notebook.core.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ClockTest {
    @Before fun start() { Keeper.forget(); files() }
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.associate { shadowOf(it.operation).savedIntent.action!! to LocalDateTime.ofInstant(Instant.ofEpochMilli(it.triggerAtMs), ZoneId.systemDefault()) }
    private val said get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.map { it.extras.getString(Notification.EXTRA_TITLE) to it.extras.getString(Notification.EXTRA_TEXT) }
    private fun wake(what: String) { Clock().onReceive(app, Intent(what)); settle() }

    @Test fun `Android knows when to call`() { for (x in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) assertEquals(x, Clock::class.java.name, app.packageManager.queryBroadcastReceivers(Intent(x).setPackage(app.packageName), 0).single().activityInfo.name) }

    @Test fun `alarms are there after a restart, an update and a change of the clock`() {
        for (x in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) {
            shadowOf(app.getSystemService(AlarmManager::class.java)).scheduledAlarms.toList().forEach { app.getSystemService(AlarmManager::class.java).cancel(it.operation!!) }
            wake(x); assertEquals(x, setOf(Clock.EVENING, Clock.MIDNIGHT, Clock.MONTH), alarms.keys)
        }
        assertEquals(LocalTime.of(21, 0), alarms[Clock.EVENING]!!.toLocalTime()); assertEquals(today().plusDays(1), alarms[Clock.MIDNIGHT]!!.toLocalDate())
        val month = alarms[Clock.MONTH]!!; assertEquals(1 to LocalTime.of(10, 0), month.dayOfMonth to month.toLocalTime())
    }

    @Test fun `off means off, and another time counts`() {
        Keeper.act(app, "set", listOf("remindAt", "20:15")); settle(); assertEquals(LocalTime.of(20, 15), alarms[Clock.EVENING]!!.toLocalTime())
        Keeper.act(app, "set", listOf("remind", "0")); Keeper.act(app, "set", listOf("tellMonth", "0")); settle(); assertEquals(setOf(Clock.MIDNIGHT), alarms.keys)
        Keeper.act(app, "addHabit", listOf("Read")); wake(Clock.EVENING); assertTrue(said.isEmpty())
    }

    @Test fun `the evening message only comes when something is open`() {
        wake(Clock.EVENING); assertTrue("an unused app is quiet", said.isEmpty())
        Keeper.act(app, "addHabit", listOf("Read")); Keeper.act(app, "add", listOf("5000 lunch")); wake(Clock.EVENING); assertEquals(listOf<Any?>("Still open today: Read" to "Spent today: 5,000"), said)
        app.getSystemService(NotificationManager::class.java).cancelAll(); Keeper.act(app, "tick", listOf(Keeper.book(app).habits[0].id, "${today()}", "1")); wake(Clock.EVENING); assertTrue(said.isEmpty())
    }

    @Test fun `an empty planner opens at the planner`() {
        Keeper.act(app, "startPlanner", listOf("${today()}")); wake(Clock.EVENING); assertEquals(listOf<Any?>("Your planner is still empty today" to "Tap to fill it in."), said)
        assertEquals("planner", shadowOf(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single().contentIntent).savedIntent.getStringExtra(MainActivity.PAGE))
    }

    @Test fun `a finished month is told once`() {
        val before = YearMonth.now().minusMonths(1)
        Keeper.change(app) { it.copy(entries = listOf(Entry("a", before.atDay(3), 7000, "Lunch", "food", 1)), settings = it.settings.copy(told = before.minusMonths(1))) }
        assertTrue("soon", alarms[Clock.MONTH]!! <= maxOf(LocalDateTime.now().plusMinutes(2), today().atTime(10, 0)))
        wake(Clock.MONTH); assertTrue(said.toString(), said.single().first!!.endsWith("is ready: 7,000 dinar"))
        val tap = shadowOf(shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single().contentIntent).savedIntent; assertEquals("month/$before", tap.getStringExtra(MainActivity.PAGE)); app.getSystemService(NotificationManager::class.java).cancelAll()
        wake(Clock.MONTH); assertTrue(said.isEmpty()); assertEquals(1, alarms[Clock.MONTH]!!.dayOfMonth)
    }

    @Test fun `the first use does not make old months news`() { Keeper.act(app, "addHabit", listOf("Read")); assertEquals(YearMonth.now().minusMonths(1), Keeper.book(app).settings.told) }
}
