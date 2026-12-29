package app.routines

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.util.UUID

/** "If": what starts a routine. All conditions must be true at once. */
@Serializable
sealed interface Condition {
    /** Started and stopped by hand only. */
    @Serializable @SerialName("manual")
    data object Manual : Condition

    /** [startMinute]..[endMinute] after midnight on [days] (1 = Monday .. 7 = Sunday). Can cross midnight. */
    @Serializable @SerialName("time")
    data class TimePeriod(val startMinute: Int, val endMinute: Int, val days: Set<Int>) : Condition

    @Serializable @SerialName("charging")
    data object Charging : Condition

    @Serializable @SerialName("bluetooth")
    data class Bluetooth(val address: String, val name: String) : Condition

    @Serializable @SerialName("wifi")
    data class Wifi(val ssid: String) : Condition
}

/** "Then": what a routine changes. */
@Serializable
sealed interface Action {
    /** Turns a Clock You alarm on or off. */
    @Serializable @SerialName("alarm")
    data class ClockAlarm(val alarmId: Long, val description: String, val enable: Boolean) : Action

    @Serializable @SerialName("brightness")
    data class Brightness(val percent: Int) : Action

    @Serializable @SerialName("ringer")
    data class RingerMode(val mode: Ringer) : Action

    @Serializable @SerialName("volume")
    data class Volume(val stream: Stream, val percent: Int) : Action

    @Serializable @SerialName("dnd")
    data class DoNotDisturb(val on: Boolean) : Action

    @Serializable @SerialName("sound")
    data class Sound(val kind: SoundKind, val uri: String?, val title: String) : Action

    @Serializable @SerialName("timeout")
    data class ScreenTimeout(val seconds: Int) : Action

    /** Night Light (warm screen). Needs WRITE_SECURE_SETTINGS, granted once over adb. */
    @Serializable @SerialName("nightlight")
    data class NightLight(val on: Boolean) : Action

    /** Extra dim. Needs WRITE_SECURE_SETTINGS, granted once over adb. */
    @Serializable @SerialName("extradim")
    data class ExtraDim(val on: Boolean) : Action
}

@Serializable enum class Ringer { SOUND, VIBRATE, MUTE }
@Serializable enum class Stream { RING, NOTIFICATION, MEDIA, ALARM }
@Serializable enum class SoundKind { RINGTONE, NOTIFICATION }

@Serializable
data class Routine(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val color: Int = 0,
    val icon: Int = 0,
    val enabled: Boolean = true,
    val conditions: List<Condition> = emptyList(),
    val actions: List<Action> = emptyList(),
    val reverseOnEnd: Boolean = true,
    /** Extra actions run when the routine ends (after undoing, if that's on). */
    val endActions: List<Action> = emptyList(),
) {
    val isManual get() = conditions.any { it is Condition.Manual }
}

/** A value saved before a routine changed it, so it can be put back. */
@Serializable
sealed interface Saved {
    @Serializable @SerialName("alarm") data class Alarm(val alarmId: Long, val enabled: Boolean) : Saved
    @Serializable @SerialName("brightness") data class Brightness(val value: Int, val auto: Boolean) : Saved
    @Serializable @SerialName("ringer") data class RingerMode(val mode: Int) : Saved
    @Serializable @SerialName("volume") data class Volume(val stream: Stream, val level: Int) : Saved
    @Serializable @SerialName("dnd") data class DoNotDisturb(val filter: Int) : Saved
    @Serializable @SerialName("sound") data class Sound(val kind: SoundKind, val uri: String?) : Saved
    @Serializable @SerialName("timeout") data class ScreenTimeout(val millis: Int) : Saved
    @Serializable @SerialName("secure") data class SecureInt(val key: String, val value: Int) : Saved
}

@Serializable
data class AppState(
    val routines: List<Routine> = emptyList(),
    /** Running routine id -> values to restore when it ends. */
    val running: Map<String, List<Saved>> = emptyMap(),
    /** Bluetooth devices currently connected (addresses), tracked from system broadcasts. */
    val connectedBluetooth: Set<String> = emptySet(),
)
