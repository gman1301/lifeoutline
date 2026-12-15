package com.zuzamedia.lonative

import android.app.AlarmManager
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class LoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Platform.channel(this)
    }
}

/** Reminders, the home-screen widget and other phone features. */
object Platform {
    const val CHANNEL = "reminders"
    const val ACTION_QUICK_ADD = "com.zuzamedia.lonative.QUICK_ADD"
    private const val MAX_ALARMS = 60

    fun channel(c: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Task reminders", NotificationManager.IMPORTANCE_HIGH)
            ch.description = "Reminders you set on LifeOutline tasks"
            c.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    fun afterChange(c: Context) {
        try { scheduleReminders(c) } catch (_: Exception) { }
        try { refreshWidget(c) } catch (_: Exception) { }
    }

    fun canExact(c: Context): Boolean {
        val am = c.getSystemService(AlarmManager::class.java)
        return Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
    }

    private fun alarmIntent(c: Context, id: String, title: String?): PendingIntent {
        val i = Intent(c, ReminderReceiver::class.java).setAction("lo.rem.$id").putExtra("id", id)
        if (title != null) i.putExtra("title", title)
        return PendingIntent.getBroadcast(c, id.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun scheduleReminders(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val sp = c.getSharedPreferences("lo_alarms", Context.MODE_PRIVATE)
        val old = sp.getStringSet("ids", emptySet()) ?: emptySet()
        val now = System.currentTimeMillis()
        val due = if (!Store.signedIn.value) emptyList() else Store.tasks.values
            .filter { !it.b("done") && isDateTime(it.s("rem")) }
            .mapNotNull { t -> reminderTime(t.s("rem"))?.takeIf { it > now }?.let { t to it } }
            .sortedBy { it.second }.take(MAX_ALARMS)
        val keep = due.map { it.first.s("id") }.toSet()
        for (id in old - keep) am.cancel(alarmIntent(c, id, null))
        val exact = canExact(c)
        for ((t, at) in due) {
            val pi = alarmIntent(c, t.s("id"), t.s("title").ifEmpty { "Untitled" })
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
        sp.edit().putStringSet("ids", keep).apply()
    }

    fun refreshWidget(c: Context) {
        val mgr = AppWidgetManager.getInstance(c)
        val ids = mgr.getAppWidgetIds(ComponentName(c, LoWidget::class.java))
        if (ids.isEmpty()) return
        val v = LoWidget.build(c)
        for (id in ids) mgr.updateAppWidget(id, v)
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.init(c)
        val id = i.getStringExtra("id") ?: return
        val t = Store.tasks[id]
        if (t != null && t.b("done")) return
        val title = t?.s("title")?.ifEmpty { null } ?: i.getStringExtra("title") ?: "Reminder"
        val open = Intent(c, MainActivity::class.java).putExtra("openTask", id).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(c, id.hashCode(), open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(c, Platform.CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_lo)
            .setContentTitle(title)
            .setContentText(t?.s("due")?.let { if (it.isNotEmpty()) "Due " + dueLabel(it) else "LifeOutline reminder" } ?: "LifeOutline reminder")
            .setContentIntent(pi).setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        try { NotificationManagerCompat.from(c).notify(id.hashCode(), n) } catch (_: SecurityException) { }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.init(c)
        Platform.afterChange(c)
    }
}

/** Home-screen widget: the top To-Do items plus a quick-add button. */
class LoWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, mgr: AppWidgetManager, ids: IntArray) {
        Store.init(c)
        val v = build(c)
        for (id in ids) mgr.updateAppWidget(id, v)
    }

    companion object {
        private val ROWS = intArrayOf(R.id.w_item1, R.id.w_item2, R.id.w_item3, R.id.w_item4, R.id.w_item5)

        fun build(c: Context): RemoteViews {
            val v = RemoteViews(c.packageName, R.layout.lo_widget)
            var shown = 0
            var header = "To-Do"
            if (Store.signedIn.value) {
                val items = Store.model().nextActions().filter { !it.t.b("done") }
                header = "To-Do · ${items.size} next action" + if (items.size == 1) "" else "s"
                for (it in items.take(ROWS.size)) {
                    val due = it.c.due
                    v.setTextViewText(ROWS[shown], "• " + it.t.s("title").ifEmpty { "Untitled" } + if (due.isNotEmpty()) "   " + dueLabel(due) else "")
                    v.setViewVisibility(ROWS[shown], View.VISIBLE)
                    shown++
                }
            } else header = "LifeOutline — sign in"
            for (i in shown until ROWS.size) v.setViewVisibility(ROWS[i], View.GONE)
            v.setTextViewText(R.id.w_header, header)
            v.setViewVisibility(R.id.w_empty, if (shown == 0) View.VISIBLE else View.GONE)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val open = Intent(c, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            v.setOnClickPendingIntent(R.id.w_root, PendingIntent.getActivity(c, 1, open, flags))
            val add = Intent(c, MainActivity::class.java).setAction(Platform.ACTION_QUICK_ADD).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            v.setOnClickPendingIntent(R.id.w_add, PendingIntent.getActivity(c, 2, add, flags))
            return v
        }
    }
}
