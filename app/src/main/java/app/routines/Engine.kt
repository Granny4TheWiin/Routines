package app.routines

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.util.Log
import java.time.LocalDateTime

/** Decides which routines should run, and starts or stops them. */
object Engine {
    private const val TAG = "Routines"

    @Synchronized
    fun evaluate(context: Context) {
        val state = Store.get(context)
        val byId = state.routines.associateBy { it.id }

        // Stop running routines that were deleted, turned off, or (if automatic) no longer match.
        state.running.keys.forEach { id ->
            val r = byId[id]
            val keep = r != null && r.enabled && (r.isManual || conditionsMet(context, r, state))
            if (!keep) stop(context, id)
        }
        // Start automatic routines that now match.
        state.routines.filter { it.enabled && !it.isManual && it.conditions.isNotEmpty() }
            .filter { it.id !in Store.get(context).running && conditionsMet(context, it, state) }
            .forEach { start(context, it) }

        scheduleNextCheck(context)
        Monitor.sync(context)
    }

    @Synchronized
    fun start(context: Context, routine: Routine) {
        if (routine.id in Store.get(context).running) return
        Monitor.sync(context)
        Problems.check(context, routine, routine.actions)
        val saved = routine.actions.mapNotNull { a ->
            runCatching { Effects.capture(context, a) }.onFailure { Log.w(TAG, "capture $a", it) }.getOrNull()
        }
        routine.actions.forEach { a ->
            runCatching { Effects.apply(context, a) }.onFailure { Log.w(TAG, "apply $a", it) }
        }
        Store.update(context) { it.copy(running = it.running + (routine.id to saved)) }
        RoutinesTile.refresh(context)
    }

    @Synchronized
    fun stop(context: Context, routineId: String) {
        val state = Store.get(context)
        val saved = state.running[routineId] ?: return
        val routine = state.routines.firstOrNull { it.id == routineId }
        if (routine?.reverseOnEnd != false) {
            saved.reversed().forEach { s ->
                runCatching { Effects.restore(context, s) }.onFailure { Log.w(TAG, "restore $s", it) }
            }
        }
        routine?.let { Problems.check(context, it, it.endActions) }
        routine?.endActions?.forEach { a ->
            runCatching { Effects.apply(context, a) }.onFailure { Log.w(TAG, "end action $a", it) }
        }
        Store.update(context) { it.copy(running = it.running - routineId) }
        RoutinesTile.refresh(context)
    }

    private fun conditionsMet(context: Context, routine: Routine, state: AppState): Boolean =
        routine.conditions.isNotEmpty() && routine.conditions.all { isMet(context, it, state) }

    fun isMet(context: Context, condition: Condition, state: AppState): Boolean = when (condition) {
        Condition.Manual -> false
        is Condition.TimePeriod -> inPeriod(condition, LocalDateTime.now())
        Condition.Charging -> isCharging(context)
        is Condition.Bluetooth -> condition.address in state.connectedBluetooth
        is Condition.Wifi -> currentSsid(context)?.equals(condition.ssid) == true
    }

    fun inPeriod(p: Condition.TimePeriod, now: LocalDateTime): Boolean {
        val minute = now.hour * 60 + now.minute
        val day = now.dayOfWeek.value
        val yesterday = now.minusDays(1).dayOfWeek.value
        return when {
            p.startMinute == p.endMinute -> day in p.days
            p.startMinute < p.endMinute -> day in p.days && minute >= p.startMinute && minute < p.endMinute
            else -> (day in p.days && minute >= p.startMinute) || (yesterday in p.days && minute < p.endMinute)
        }
    }

    private fun isCharging(context: Context): Boolean {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
    }

    fun currentSsid(context: Context): String? {
        Monitor.lastSsid?.let { return it }
        @Suppress("DEPRECATION")
        val ssid = context.getSystemService(WifiManager::class.java)?.connectionInfo?.ssid ?: return null
        return ssid.trim('"').takeIf { it.isNotBlank() && it != "<unknown ssid>" }
    }

    /** Wakes up at the next start or end of any time period. */
    private fun scheduleNextCheck(context: Context) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, EventReceiver::class.java).setAction(EventReceiver.ACTION_CHECK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val minutes = Store.get(context).routines.filter { it.enabled }
            .flatMap { it.conditions }.filterIsInstance<Condition.TimePeriod>()
            .flatMap { listOf(it.startMinute, it.endMinute) }.toSet()
        if (minutes.isEmpty()) {
            alarms.cancel(intent)
            return
        }
        val now = LocalDateTime.now()
        val next = minutes.map { m ->
            var t = now.toLocalDate().atTime(m / 60, m % 60)
            if (!t.isAfter(now)) t = t.plusDays(1)
            t
        }.min()
        val millis = next.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, intent)
        }
    }
}
