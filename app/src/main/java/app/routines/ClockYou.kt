package app.routines

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** Talks to the Clock You fork's alarm control hook. */
object ClockYou {
    private val PACKAGES = listOf("com.bnyro.clock.debug", "com.bnyro.clock")
    private const val PERMISSION = "com.bnyro.clock.permission.CONTROL_ALARMS"
    private const val ACTION_SET_ENABLED = "com.bnyro.clock.action.SET_ALARM_ENABLED"

    data class Alarm(val id: Long, val label: String?, val minuteOfDay: Int, val enabled: Boolean, val days: List<Int>) {
        val description: String
            get() = buildString {
                append(formatMinute(minuteOfDay))
                if (!label.isNullOrBlank()) append(" · ").append(label)
            }
    }

    /** The installed Clock You that has the hook and lets us use it, if any. */
    fun packageName(context: Context): String? {
        if (context.checkSelfPermission(PERMISSION) != PackageManager.PERMISSION_GRANTED) return null
        return PACKAGES.firstOrNull { context.packageManager.resolveContentProvider("$it.alarmcontrol", 0) != null }
    }

    fun alarms(context: Context): List<Alarm> {
        val pkg = packageName(context) ?: return emptyList()
        val uri = Uri.parse("content://$pkg.alarmcontrol/alarms")
        return runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val list = mutableListOf<Alarm>()
                while (c.moveToNext()) {
                    list += Alarm(
                        id = c.getLong(c.getColumnIndexOrThrow("_id")),
                        label = c.getString(c.getColumnIndexOrThrow("label")),
                        minuteOfDay = (c.getLong(c.getColumnIndexOrThrow("time")) / 60_000L).toInt(),
                        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
                        days = c.getString(c.getColumnIndexOrThrow("days")).orEmpty()
                            .split(",").mapNotNull { it.toIntOrNull() },
                    )
                }
                list
            }
        }.getOrNull().orEmpty()
    }

    fun setEnabled(context: Context, alarmId: Long, enabled: Boolean) {
        val pkg = packageName(context) ?: return
        context.sendBroadcast(
            Intent(ACTION_SET_ENABLED).setPackage(pkg)
                .putExtra("alarm_id", alarmId)
                .putExtra("enabled", enabled),
        )
    }
}

fun formatMinute(minute: Int): String = "%02d:%02d".format((minute / 60) % 24, minute % 60)
