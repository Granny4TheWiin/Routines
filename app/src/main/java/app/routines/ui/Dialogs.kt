package app.routines.ui

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.routines.Action
import app.routines.ClockYou
import app.routines.Condition
import app.routines.Engine
import app.routines.Ringer
import app.routines.Stream
import app.routines.formatMinute
import kotlin.math.roundToInt

/** Shared dialog frame: title, content, Cancel / Done. */
@Composable
fun ConfigDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    confirmEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onClick = onConfirm, enabled = confirmEnabled) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun RadioRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
fun <T> ChoiceDialog(title: String, options: List<T>, initial: T, label: (T) -> String, onDismiss: () -> Unit, onDone: (T) -> Unit) {
    var selected by remember { mutableStateOf(initial) }
    ConfigDialog(title, onDismiss, { onDone(selected) }) {
        options.forEach { RadioRow(label(it), it == selected) { selected = it } }
    }
}

@Composable
fun OnOffRow(on: Boolean, onChange: (Boolean) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        listOf(true to "Turn on", false to "Turn off").forEachIndexed { i, (value, text) ->
            SegmentedButton(
                selected = on == value,
                onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(i, 2),
            ) { Text(text) }
        }
    }
}

@Composable
fun PercentSlider(value: Float, onChange: (Float) -> Unit) {
    Text("${value.roundToInt()}%", style = MaterialTheme.typography.titleMedium)
    Slider(value = value, onValueChange = onChange, valueRange = 0f..100f)
}

// ---------- "If" dialogs ----------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePeriodDialog(initial: Condition.TimePeriod?, onDismiss: () -> Unit, onDone: (Condition) -> Unit) {
    var start by remember { mutableIntStateOf(initial?.startMinute ?: (22 * 60)) }
    var end by remember { mutableIntStateOf(initial?.endMinute ?: (7 * 60)) }
    var days by remember { mutableStateOf(initial?.days ?: (1..7).toSet()) }
    var picking by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end

    val which = picking
    if (which != null) {
        val context = LocalContext.current
        val current = if (which) start else end
        val state = rememberTimePickerState(current / 60, current % 60, DateFormat.is24HourFormat(context))
        AlertDialog(
            onDismissRequest = { picking = null },
            title = { Text(if (which) "Start time" else "End time") },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    val m = state.hour * 60 + state.minute
                    if (which) start = m else end = m
                    picking = null
                }) { Text("Done") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("Cancel") } },
        )
        return
    }

    ConfigDialog("Time period", onDismiss, { onDone(Condition.TimePeriod(start, end, days)) }, days.isNotEmpty()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TimeBox("Start", start, Modifier.weight(1f)) { picking = true }
            TimeBox("End", end, Modifier.weight(1f)) { picking = false }
        }
        if (end <= start && end != start) {
            Text(
                "Ends the next day",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text("Repeat", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..7).forEach { d ->
                val on = d in days
                Box(
                    Modifier
                        .size(34.dp)
                        .background(
                            if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            CircleShape,
                        )
                        .clickable { days = if (on) days - d else days + d },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        dayLetter(d),
                        color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeBox(label: String, minute: Int, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(formatMinute(minute), style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
fun BluetoothDialog(initial: Condition.Bluetooth?, onDismiss: () -> Unit, onDone: (Condition) -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var selected by remember { mutableStateOf(initial) }

    ConfigDialog("Bluetooth device", onDismiss, { selected?.let(onDone) }, selected != null) {
        if (!granted) {
            Text("Routines needs the Nearby devices permission to see your Bluetooth devices.")
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = { request.launch(Manifest.permission.BLUETOOTH_CONNECT) }) { Text("Allow") }
            return@ConfigDialog
        }
        @Suppress("MissingPermission")
        val devices = remember {
            context.getSystemService(BluetoothManager::class.java)?.adapter?.bondedDevices.orEmpty()
                .map { Condition.Bluetooth(it.address, it.name ?: it.address) }
                .sortedBy { it.name.lowercase() }
        }
        if (devices.isEmpty()) Text("No paired devices. Pair a device in Settings first.")
        devices.forEach { d -> RadioRow(d.name, selected?.address == d.address) { selected = d } }
    }
}

@Composable
fun WifiDialog(initial: Condition.Wifi?, onDismiss: () -> Unit, onDone: (Condition) -> Unit) {
    val context = LocalContext.current
    fun has(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    var fine by remember { mutableStateOf(has(Manifest.permission.ACCESS_FINE_LOCATION)) }
    var background by remember { mutableStateOf(has(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) }
    val requestFine = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { fine = it }
    val requestBackground = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { background = it }
    var ssid by remember { mutableStateOf(initial?.ssid.orEmpty()) }

    ConfigDialog("Wi-Fi network", onDismiss, { onDone(Condition.Wifi(ssid.trim())) }, ssid.isNotBlank()) {
        if (!fine) {
            Text("Android only shares Wi-Fi network names with apps that have location access.")
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = { requestFine.launch(Manifest.permission.ACCESS_FINE_LOCATION) }) { Text("Allow location") }
            return@ConfigDialog
        }
        OutlinedTextField(
            value = ssid, onValueChange = { ssid = it },
            label = { Text("Network name") }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { Engine.currentSsid(context)?.let { ssid = it } }) { Text("Use current network") }
        if (!background) {
            Spacer(Modifier.height(8.dp))
            Text(
                "To notice Wi-Fi changes while closed, set location access to Allow all the time.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            FilledTonalButton(onClick = { requestBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION) }) {
                Text("Allow all the time")
            }
        }
    }
}

// ---------- "Then" dialogs ----------

@Composable
fun AlarmDialog(initial: Action.ClockAlarm?, onDismiss: () -> Unit, onDone: (Action) -> Unit) {
    val context = LocalContext.current
    val available = remember { ClockYou.packageName(context) != null }
    val alarms = remember { ClockYou.alarms(context) }
    var selected by remember { mutableStateOf(initial?.alarmId) }
    var enable by remember { mutableStateOf(initial?.enable ?: true) }

    ConfigDialog(
        "Alarm", onDismiss,
        {
            val a = alarms.first { it.id == selected }
            onDone(Action.ClockAlarm(a.id, a.description, enable))
        },
        selected != null && alarms.any { it.id == selected },
    ) {
        if (!available) {
            Text("Install the Clock You fork, then reinstall Routines so it gets permission to control alarms.")
            return@ConfigDialog
        }
        OnOffRow(enable) { enable = it }
        Spacer(Modifier.height(8.dp))
        if (alarms.isEmpty()) Text("No alarms in Clock You yet.")
        alarms.forEach { a -> RadioRow(a.description, selected == a.id) { selected = a.id } }
    }
}

@Composable
fun BrightnessDialog(initial: Action.Brightness?, onDismiss: () -> Unit, onDone: (Action) -> Unit) {
    var value by remember { mutableFloatStateOf((initial?.percent ?: 50).toFloat()) }
    ConfigDialog("Brightness", onDismiss, { onDone(Action.Brightness(value.roundToInt())) }) {
        PercentSlider(value) { value = it }
        Text(
            "Adaptive brightness turns off while the routine runs.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun VolumeDialog(initial: Action.Volume?, onDismiss: () -> Unit, onDone: (Action) -> Unit) {
    var stream by remember { mutableStateOf(initial?.stream ?: Stream.RING) }
    var value by remember { mutableFloatStateOf((initial?.percent ?: 50).toFloat()) }
    ConfigDialog("Volume", onDismiss, { onDone(Action.Volume(stream, value.roundToInt())) }) {
        Stream.entries.forEach { s -> RadioRow(s.label(), s == stream) { stream = s } }
        Spacer(Modifier.height(8.dp))
        PercentSlider(value) { value = it }
    }
}

@Composable
fun RingerDialog(initial: Action.RingerMode?, onDismiss: () -> Unit, onDone: (Action) -> Unit) =
    ChoiceDialog("Sound mode", Ringer.entries, initial?.mode ?: Ringer.VIBRATE, { it.label() }, onDismiss) {
        onDone(Action.RingerMode(it))
    }

@Composable
fun OnOffDialog(title: String, initial: Boolean?, onDismiss: () -> Unit, onDone: (Boolean) -> Unit) {
    var on by remember { mutableStateOf(initial ?: true) }
    ConfigDialog(title, onDismiss, { onDone(on) }) { OnOffRow(on) { on = it } }
}

@Composable
fun DndDialog(initial: Action.DoNotDisturb?, onDismiss: () -> Unit, onDone: (Action) -> Unit) {
    var on by remember { mutableStateOf(initial?.on ?: true) }
    ConfigDialog("Do not disturb", onDismiss, { onDone(Action.DoNotDisturb(on)) }) { OnOffRow(on) { on = it } }
}

private val timeouts = listOf(15, 30, 60, 120, 300, 600, 1800)

@Composable
fun TimeoutDialog(initial: Action.ScreenTimeout?, onDismiss: () -> Unit, onDone: (Action) -> Unit) =
    ChoiceDialog("Screen timeout", timeouts, initial?.seconds ?: 30, ::timeoutLabel, onDismiss) {
        onDone(Action.ScreenTimeout(it))
    }

@Composable
fun PermissionDialog(permission: SpecialPermission, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(permission.title) },
        text = { Text(permission.reason) },
        confirmButton = {
            val intent = permission.intent(context)
            if (intent != null) {
                TextButton(onClick = {
                    onDismiss()
                    context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }) { Text("Open settings") }
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = { if (permission.intent(context) != null) TextButton(onClick = onDismiss) { Text("Not now") } },
    )
}

/** Opens this app's system settings page (for permissions granted there). */
fun appSettingsIntent(packageName: String) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
