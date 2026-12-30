package app.routines

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.routines.ui.neededPermissions

/** Tells the user when a routine can't do something because a permission is missing. */
object Problems {
    private const val CHANNEL = "problems"

    fun check(context: Context, routine: Routine, actions: List<Action>) {
        val missing = actions.flatMap { it.neededPermissions() }.distinct().filterNot { it.granted(context) }
        if (missing.isEmpty()) return
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Routine problems", NotificationManager.IMPORTANCE_DEFAULT),
        )
        val fix = missing.firstNotNullOfOrNull { it.intent(context) }
            ?: Intent(context, MainActivity::class.java)
        val name = routine.name.ifBlank { "A routine" }
        val notification = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$name couldn't do everything")
            .setContentText("Needs " + missing.joinToString(" and ") { it.title })
            .setStyle(Notification.BigTextStyle().bigText(missing.joinToString("\n\n") { it.reason }))
            .setContentIntent(
                PendingIntent.getActivity(
                    context, routine.id.hashCode(), fix.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                ),
            )
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(routine.id.hashCode(), notification) }
    }
}
