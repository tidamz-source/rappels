package fr.tidamz.rappels

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.launch

class RappelsApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Store.init(this)
        Notifs.createChannel(this)
    }
}

/** Se déclenche à l'heure du rappel. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val r = Store.get(intent.getLongExtra(EXTRA_ID, -1L)) ?: return
        if (!r.done) Notifs.show(context, r, silent = false)
    }
}

/** Boutons de la notification : Fait, 10 min, 1 h, Demain. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        val id = intent.getLongExtra(EXTRA_ID, -1L)
        val job = when (intent.action) {
            ACT_DONE -> Actions.complete(context, id)
            ACT_10 -> Actions.snoozeMinutes(context, id, 10)
            ACT_60 -> Actions.snoozeMinutes(context, id, 60)
            ACT_TOMORROW -> Actions.snoozeTomorrow(context, id)
            else -> return
        }
        val pending = goAsync()
        Store.scope.launch {
            try { job.join() } finally { pending.finish() }
        }
    }
}

/** Reprogramme les alarmes après un redémarrage, une mise à jour ou un changement d'heure. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Store.init(context)
        Actions.rescheduleAll(context)
        val pending = goAsync()
        Store.scope.launch {
            try { Store.refreshWidget().join() } finally { pending.finish() }
        }
    }
}
