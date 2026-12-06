package com.example.remindme

import android.app.*
import android.content.*
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build

data class Rem(val id: Int, val at: Long, val title: String)

object Store {
    private fun p(c: Context) = c.getSharedPreferences("rem", Context.MODE_PRIVATE)
    fun load(c: Context): MutableList<Rem> =
        (p(c).getString("d", "") ?: "").lines().filter { it.isNotBlank() }.mapNotNull {
            val s = it.split("|", limit = 3)
            if (s.size == 3) Rem(s[0].toInt(), s[1].toLong(), s[2]) else null
        }.toMutableList()
    fun save(c: Context, l: List<Rem>) {
        p(c).edit().putString("d", l.joinToString("\n") { "${it.id}|${it.at}|${it.title}" }).apply()
    }
}

object Sched {
    private const val DAY = 86400000L
    private fun pi(c: Context, r: Rem, kind: Int): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java)
            .putExtra("title", r.title).putExtra("kind", kind).putExtra("id", r.id)
        return PendingIntent.getBroadcast(c, r.id * 2 + kind, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
    fun set(c: Context, r: Rem) {
        val am = c.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        for (kind in 0..1) {
            val t = if (kind == 0) r.at - DAY else r.at
            if (t <= System.currentTimeMillis()) continue
            am.setAlarmClock(AlarmManager.AlarmClockInfo(t, show), pi(c, r, kind))
        }
    }
    fun cancel(c: Context, r: Rem) {
        val am = c.getSystemService(AlarmManager::class.java)
        for (kind in 0..1) am.cancel(pi(c, r, kind))
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val title = i.getStringExtra("title") ?: ""
        val kind = i.getIntExtra("kind", 1)
        val nid = i.getIntExtra("id", 0) * 2 + kind
        val nm = c.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel("alarm", "Reminders", NotificationManager.IMPORTANCE_HIGH)
        ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        ch.enableVibration(true)
        nm.createNotificationChannel(ch)
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val dis = PendingIntent.getBroadcast(c, nid, Intent(c, DismissReceiver::class.java).putExtra("nid", nid),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val act = Notification.Action.Builder(
            Icon.createWithResource(c, android.R.drawable.ic_menu_close_clear_cancel), "Dismiss", dis).build()
        val n = Notification.Builder(c, "alarm")
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(if (kind == 0) "Tomorrow" else "Today")
            .setContentText(title)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .setContentIntent(open)
            .setFullScreenIntent(open, true)
            .addAction(act)
            .build()
        n.flags = n.flags or Notification.FLAG_INSISTENT
        nm.notify(nid, n)
    }
}

class DismissReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        c.getSystemService(NotificationManager::class.java).cancel(i.getIntExtra("nid", 0))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        Store.load(c).forEach { Sched.set(c, it) }
    }
}
