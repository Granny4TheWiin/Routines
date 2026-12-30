package app.routines

import android.app.NotificationManager
import android.content.Context
import android.media.AudioManager
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import kotlin.math.exp
import kotlin.math.roundToInt

/** Reads, applies and restores each kind of action. */
object Effects {
    private const val NIGHT_LIGHT = "night_display_activated"
    private const val EXTRA_DIM = "reduce_bright_colors_activated"

    fun capture(context: Context, action: Action): Saved? {
        val cr = context.contentResolver
        val audio = context.getSystemService(AudioManager::class.java)
        return when (action) {
            is Action.ClockAlarm -> ClockYou.alarms(context).firstOrNull { it.id == action.alarmId }
                ?.let { Saved.Alarm(it.id, it.enabled) }
            is Action.Brightness -> Saved.Brightness(
                Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS, 128),
                Settings.System.getInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) ==
                    Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC,
            )
            is Action.RingerMode -> Saved.RingerMode(audio.ringerMode)
            is Action.Volume -> Saved.Volume(action.stream, audio.getStreamVolume(action.stream.id))
            is Action.DoNotDisturb -> Saved.DoNotDisturb(
                context.getSystemService(NotificationManager::class.java).currentInterruptionFilter,
            )
            is Action.Sound -> Saved.Sound(
                action.kind,
                RingtoneManager.getActualDefaultRingtoneUri(context, action.kind.type)?.toString(),
            )
            is Action.ScreenTimeout -> Saved.ScreenTimeout(
                Settings.System.getInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, 30_000),
            )
            // Android may refuse to let apps read these; then assume they were off.
            is Action.NightLight -> Saved.SecureInt(NIGHT_LIGHT, readSecure(cr, NIGHT_LIGHT))
            is Action.ExtraDim -> Saved.SecureInt(EXTRA_DIM, readSecure(cr, EXTRA_DIM))
        }
    }

    fun apply(context: Context, action: Action) {
        val cr = context.contentResolver
        val audio = context.getSystemService(AudioManager::class.java)
        when (action) {
            is Action.ClockAlarm -> ClockYou.setEnabled(context, action.alarmId, action.enable)
            is Action.Brightness -> {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, brightnessValue(action.percent))
            }
            is Action.RingerMode -> audio.ringerMode = when (action.mode) {
                Ringer.SOUND -> AudioManager.RINGER_MODE_NORMAL
                Ringer.VIBRATE -> AudioManager.RINGER_MODE_VIBRATE
                Ringer.MUTE -> AudioManager.RINGER_MODE_SILENT
            }
            is Action.Volume -> {
                val max = audio.getStreamMaxVolume(action.stream.id)
                audio.setStreamVolume(action.stream.id, (max * action.percent / 100f).roundToInt(), 0)
            }
            is Action.DoNotDisturb -> context.getSystemService(NotificationManager::class.java)
                .setInterruptionFilter(
                    if (action.on) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                    else NotificationManager.INTERRUPTION_FILTER_ALL,
                )
            is Action.Sound -> RingtoneManager.setActualDefaultRingtoneUri(
                context, action.kind.type, action.uri?.let(Uri::parse),
            )
            is Action.ScreenTimeout -> Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, action.seconds * 1000)
            is Action.NightLight -> Settings.Secure.putInt(cr, NIGHT_LIGHT, if (action.on) 1 else 0)
            is Action.ExtraDim -> Settings.Secure.putInt(cr, EXTRA_DIM, if (action.on) 1 else 0)
        }
    }

    fun restore(context: Context, saved: Saved) {
        val cr = context.contentResolver
        val audio = context.getSystemService(AudioManager::class.java)
        when (saved) {
            is Saved.Alarm -> ClockYou.setEnabled(context, saved.alarmId, saved.enabled)
            is Saved.Brightness -> {
                Settings.System.putInt(cr, Settings.System.SCREEN_BRIGHTNESS, saved.value)
                Settings.System.putInt(
                    cr, Settings.System.SCREEN_BRIGHTNESS_MODE,
                    if (saved.auto) Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                    else Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                )
            }
            is Saved.RingerMode -> audio.ringerMode = saved.mode
            is Saved.Volume -> audio.setStreamVolume(saved.stream.id, saved.level, 0)
            is Saved.DoNotDisturb -> context.getSystemService(NotificationManager::class.java)
                .setInterruptionFilter(saved.filter)
            is Saved.Sound -> RingtoneManager.setActualDefaultRingtoneUri(
                context, saved.kind.type, saved.uri?.let(Uri::parse),
            )
            is Saved.ScreenTimeout -> Settings.System.putInt(cr, Settings.System.SCREEN_OFF_TIMEOUT, saved.millis)
            is Saved.SecureInt -> Settings.Secure.putInt(cr, saved.key, saved.value)
        }
    }

    private fun readSecure(cr: android.content.ContentResolver, key: String): Int =
        runCatching { Settings.Secure.getInt(cr, key, 0) }.getOrDefault(0)

    /** Slider percent to the 1..255 setting, using the same curve as the system slider. */
    private fun brightnessValue(percent: Int): Int {
        val x = percent.coerceIn(0, 100) / 100f
        val r = 0.5f; val a = 0.17883277f; val b = 0.28466892f; val c = 0.55991073f
        val linear = (if (x <= r) (x / r) * (x / r) else exp((x - c) / a) + b) / 12f
        return (1 + 254 * linear.coerceIn(0f, 1f)).roundToInt()
    }
}

val Stream.id: Int
    get() = when (this) {
        Stream.RING -> AudioManager.STREAM_RING
        Stream.NOTIFICATION -> AudioManager.STREAM_NOTIFICATION
        Stream.MEDIA -> AudioManager.STREAM_MUSIC
        Stream.ALARM -> AudioManager.STREAM_ALARM
    }

val SoundKind.type: Int
    get() = when (this) {
        SoundKind.RINGTONE -> RingtoneManager.TYPE_RINGTONE
        SoundKind.NOTIFICATION -> RingtoneManager.TYPE_NOTIFICATION
    }
