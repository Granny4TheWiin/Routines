package app.routines.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.ui.graphics.vector.ImageVector
import app.routines.Action
import app.routines.Condition
import app.routines.Ringer
import app.routines.SoundKind
import app.routines.Stream
import app.routines.formatMinute

/** Appended only, so saved routines keep their icon. */
val routineIcons: List<ImageVector> = listOf(
    Icons.Outlined.Star, Icons.Outlined.Bedtime, Icons.Outlined.WorkOutline, Icons.Outlined.Home,
    Icons.Outlined.DirectionsCar, Icons.Outlined.LocalCafe, Icons.Outlined.FitnessCenter,
    Icons.Outlined.WbTwilight, Icons.Outlined.WbSunny, Icons.Outlined.NightsStay,
    Icons.Outlined.LocalHospital, Icons.Outlined.School, Icons.Outlined.Restaurant,
    Icons.Outlined.Headphones, Icons.Outlined.Flight, Icons.Outlined.SportsEsports,
)

private val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private val dayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

fun describeDays(days: Set<Int>): String = when {
    days.size == 7 -> "Every day"
    days == setOf(1, 2, 3, 4, 5) -> "Weekdays"
    days == setOf(6, 7) -> "Weekends"
    days.isEmpty() -> "No days"
    else -> days.sorted().joinToString(", ") { dayShort[it - 1] }
}

fun dayLetter(day: Int) = dayLetters[day - 1]

fun Condition.title(): String = when (this) {
    Condition.Manual -> "Start manually"
    is Condition.TimePeriod -> "Time period"
    Condition.Charging -> "Charging"
    is Condition.Bluetooth -> "Bluetooth device"
    is Condition.Wifi -> "Wi-Fi network"
}

fun Condition.summary(): String = when (this) {
    Condition.Manual -> "Tap the start button to run it"
    is Condition.TimePeriod -> "${formatMinute(startMinute)} – ${formatMinute(endMinute)}" +
        (if (endMinute <= startMinute && startMinute != endMinute) " (next day)" else "") +
        " · ${describeDays(days)}"
    Condition.Charging -> "While the phone is charging"
    is Condition.Bluetooth -> "Connected to $name"
    is Condition.Wifi -> "Connected to $ssid"
}

fun Condition.icon(): ImageVector = when (this) {
    Condition.Manual -> Icons.Outlined.TouchApp
    is Condition.TimePeriod -> Icons.Outlined.Schedule
    Condition.Charging -> Icons.Outlined.BatteryChargingFull
    is Condition.Bluetooth -> Icons.Outlined.Bluetooth
    is Condition.Wifi -> Icons.Outlined.Wifi
}

fun Stream.label() = when (this) {
    Stream.RING -> "Ringtone volume"
    Stream.NOTIFICATION -> "Notification volume"
    Stream.MEDIA -> "Media volume"
    Stream.ALARM -> "Alarm volume"
}

fun Ringer.label() = when (this) {
    Ringer.SOUND -> "Sound"
    Ringer.VIBRATE -> "Vibrate"
    Ringer.MUTE -> "Mute"
}

fun timeoutLabel(seconds: Int) = if (seconds < 60) "$seconds seconds" else "${seconds / 60} minute" + if (seconds >= 120) "s" else ""

fun Action.title(): String = when (this) {
    is Action.ClockAlarm -> "Alarm"
    is Action.Brightness -> "Brightness"
    is Action.RingerMode -> "Sound mode"
    is Action.Volume -> stream.label()
    is Action.DoNotDisturb -> "Do not disturb"
    is Action.Sound -> if (kind == SoundKind.RINGTONE) "Ringtone" else "Notification sound"
    is Action.ScreenTimeout -> "Screen timeout"
    is Action.NightLight -> "Night Light"
    is Action.ExtraDim -> "Extra dim"
}

fun Action.summary(): String = when (this) {
    is Action.ClockAlarm -> (if (enable) "Turn on " else "Turn off ") + description
    is Action.Brightness -> "$percent%"
    is Action.RingerMode -> mode.label()
    is Action.Volume -> "$percent%"
    is Action.DoNotDisturb -> if (on) "Turn on" else "Turn off"
    is Action.Sound -> title
    is Action.ScreenTimeout -> timeoutLabel(seconds)
    is Action.NightLight -> if (on) "Turn on" else "Turn off"
    is Action.ExtraDim -> if (on) "Turn on" else "Turn off"
}

fun Action.icon(): ImageVector = when (this) {
    is Action.ClockAlarm -> Icons.Outlined.Alarm
    is Action.Brightness -> Icons.Outlined.BrightnessMedium
    is Action.RingerMode -> Icons.Outlined.Vibration
    is Action.Volume -> Icons.Outlined.VolumeUp
    is Action.DoNotDisturb -> Icons.Outlined.DoNotDisturbOn
    is Action.Sound -> if (kind == SoundKind.RINGTONE) Icons.Outlined.MusicNote else Icons.Outlined.NotificationsActive
    is Action.ScreenTimeout -> Icons.Outlined.ScreenLockPortrait
    is Action.NightLight -> Icons.Outlined.Nightlight
    is Action.ExtraDim -> Icons.Outlined.BrightnessLow
}
