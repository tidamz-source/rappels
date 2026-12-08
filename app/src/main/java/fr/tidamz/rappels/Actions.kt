package fr.tidamz.rappels

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Job
import java.time.LocalDate
import java.time.ZoneId

const val EXTRA_ID = "id"

/** Toutes les opérations sur les rappels passent par ici (liste, notifs, alarmes, widget). */
object Actions {

    fun save(ctx: Context, r: Reminder): Job {
        Notifs.cancel(ctx, r.id)
        val job = Store.upsert(r)
        Scheduler.schedule(ctx, r)
        return job
    }

    fun complete(ctx: Context, id: Long): Job {
        val r = Store.get(id) ?: return Store.refreshWidget()
        Notifs.cancel(ctx, id)
        return if (r.repeat != Repeat.NONE) {
            save(ctx, r.nextOccurrence())
        } else {
            Scheduler.cancel(ctx, id)
            Store.upsert(r.copy(done = true, doneAt = System.currentTimeMillis()))
        }
    }

    fun uncomplete(ctx: Context, id: Long): Job {
        val r = Store.get(id) ?: return Store.refreshWidget()
        return save(ctx, r.copy(done = false, doneAt = 0L))
    }

    fun snoozeMinutes(ctx: Context, id: Long, minutes: Long): Job {
        val r = Store.get(id) ?: return Store.refreshWidget()
        return save(ctx, r.snoozedMinutes(minutes))
    }

    fun snoozeTomorrow(ctx: Context, id: Long): Job {
        val r = Store.get(id) ?: return Store.refreshWidget()
        return save(ctx, r.snoozedTomorrow())
    }

    fun delete(ctx: Context, id: Long): Job {
        Notifs.cancel(ctx, id)
        Scheduler.cancel(ctx, id)
        return Store.remove(id)
    }

    fun rescheduleAll(ctx: Context) {
        Store.items.value.filter { !it.done }.forEach { Scheduler.schedule(ctx, it) }
    }
}

object Scheduler {

    private fun intent(ctx: Context, id: Long): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setData(Uri.parse("rappels://alarm/$id"))
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancel(ctx: Context, id: Long) {
        ctx.getSystemService(AlarmManager::class.java).cancel(intent(ctx, id))
    }

    fun schedule(ctx: Context, r: Reminder) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = intent(ctx, r.id)
        am.cancel(pi)
        if (r.done) return

        val at = r.triggerAt().atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (at <= System.currentTimeMillis()) {
            // Rappel « toute la journée » d'aujourd'hui dont l'heure est passée :
            // la notification reste affichée, sans sonner.
            if (r.allDay && r.date == LocalDate.now()) Notifs.show(ctx, r, silent = true)
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}
