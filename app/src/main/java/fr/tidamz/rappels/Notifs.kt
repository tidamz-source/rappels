package fr.tidamz.rappels

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

const val ACT_DONE = "fr.tidamz.rappels.DONE"
const val ACT_10 = "fr.tidamz.rappels.SNOOZE_10"
const val ACT_60 = "fr.tidamz.rappels.SNOOZE_60"
const val ACT_TOMORROW = "fr.tidamz.rappels.TOMORROW"

private const val ORANGE = 0xFFFF9500.toInt()

object Notifs {

    /** Crée le canal correspondant aux réglages actuels et supprime les anciens. */
    fun createChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val s = Settings.value
        val id = s.channelId()
        nm.notificationChannels
            .filter { it.id.startsWith("rappels") && it.id != id }
            .forEach { nm.deleteNotificationChannel(it.id) }

        val ch = NotificationChannel(id, "Rappels", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Notification à l'heure du rappel"
            setSound(
                s.soundUri(),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            enableVibration(true)
            vibrationPattern = s.vibration.pattern
            enableLights(true)
            lightColor = ORANGE
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(ch)
    }

    fun notifId(id: Long): Int = (id xor (id ushr 32)).toInt()

    private fun canPost(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun action(ctx: Context, id: Long, act: String): PendingIntent {
        val i = Intent(ctx, ActionReceiver::class.java)
            .setAction(act)
            .setData(Uri.parse("rappels://action/$act/$id"))
            .putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, r: Reminder, silent: Boolean) {
        if (!canPost(ctx)) return
        val open = Intent(ctx, MainActivity::class.java)
            .setData(Uri.parse("rappels://open/${r.id}"))
            .putExtra(EXTRA_ID, r.id)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val openPi = PendingIntent.getActivity(
            ctx, 0, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val b = NotificationCompat.Builder(ctx, Settings.value.channelId())
            .setSmallIcon(R.drawable.ic_notif)
            .setColor(ORANGE)
            .setContentTitle(r.title)
            .setContentText(r.note.ifBlank { r.whenLabel() })
            .setStyle(NotificationCompat.BigTextStyle().bigText(r.note.ifBlank { r.whenLabel() }))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(
                if (Settings.value.hideOnLock) NotificationCompat.VISIBILITY_PRIVATE
                else NotificationCompat.VISIBILITY_PUBLIC
            )
            .setPublicVersion(
                NotificationCompat.Builder(ctx, Settings.value.channelId())
                    .setSmallIcon(R.drawable.ic_notif)
                    .setColor(ORANGE)
                    .setContentTitle("Rappel")
                    .setContentText("Déverrouille pour voir le détail")
                    .build()
            )
            .setContentIntent(openPi)
            .setSilent(silent)
            .setOnlyAlertOnce(silent)
            // Un rappel « toute la journée » reste affiché jusqu'à ce qu'on le coche.
            .setOngoing(r.allDay)
            .setAutoCancel(!r.allDay)
            .addAction(0, "Fait", action(ctx, r.id, ACT_DONE))

        if (r.allDay) {
            b.addAction(0, "Demain", action(ctx, r.id, ACT_TOMORROW))
        } else {
            b.addAction(0, "10 min", action(ctx, r.id, ACT_10))
            b.addAction(0, "1 h", action(ctx, r.id, ACT_60))
        }

        NotificationManagerCompat.from(ctx).notify(notifId(r.id), b.build())
    }

    fun cancel(ctx: Context, id: Long) {
        NotificationManagerCompat.from(ctx).cancel(notifId(id))
    }
}
