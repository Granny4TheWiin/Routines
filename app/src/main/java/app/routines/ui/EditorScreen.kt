package app.routines.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.routines.Action
import app.routines.Condition
import app.routines.Routine
import app.routines.SoundKind
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.outlined.DoNotDisturbOn
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.BrightnessLow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow

private enum class ConditionKind(val title: String, val icon: ImageVector) {
    MANUAL("Start manually", Icons.Outlined.TouchApp),
    TIME("Time period", Icons.Outlined.Schedule),
    CHARGING("Charging", Icons.Outlined.BatteryChargingFull),
    BLUETOOTH("Bluetooth device", Icons.Outlined.Bluetooth),
    WIFI("Wi-Fi network", Icons.Outlined.Wifi),
}

private enum class ActionKind(val title: String, val icon: ImageVector) {
    ALARM("Alarm", Icons.Outlined.Alarm),
    BRIGHTNESS("Brightness", Icons.Outlined.BrightnessMedium),
    RINGER("Sound mode", Icons.Outlined.Vibration),
    VOLUME("Volume", Icons.Outlined.VolumeUp),
    DND("Do not disturb", Icons.Outlined.DoNotDisturbOn),
    RINGTONE("Ringtone", Icons.Outlined.MusicNote),
    NOTIFICATION_SOUND("Notification sound", Icons.Outlined.NotificationsActive),
    TIMEOUT("Screen timeout", Icons.Outlined.ScreenLockPortrait),
    NIGHT_LIGHT("Night Light", Icons.Outlined.Nightlight),
    EXTRA_DIM("Extra dim", Icons.Outlined.BrightnessLow),
}

private fun Condition.kind() = when (this) {
    Condition.Manual -> ConditionKind.MANUAL
    is Condition.TimePeriod -> ConditionKind.TIME
    Condition.Charging -> ConditionKind.CHARGING
    is Condition.Bluetooth -> ConditionKind.BLUETOOTH
    is Condition.Wifi -> ConditionKind.WIFI
}

private fun Action.kind() = when (this) {
    is Action.ClockAlarm -> ActionKind.ALARM
    is Action.Brightness -> ActionKind.BRIGHTNESS
    is Action.RingerMode -> ActionKind.RINGER
    is Action.Volume -> ActionKind.VOLUME
    is Action.DoNotDisturb -> ActionKind.DND
    is Action.Sound -> if (kind == SoundKind.RINGTONE) ActionKind.RINGTONE else ActionKind.NOTIFICATION_SOUND
    is Action.ScreenTimeout -> ActionKind.TIMEOUT
    is Action.NightLight -> ActionKind.NIGHT_LIGHT
    is Action.ExtraDim -> ActionKind.EXTRA_DIM
}

/** Which item is being set up: its kind, its index in the list (-1 = new), and for
 *  actions whether it belongs to "When routine ends". */
private data class Editing<K>(val kind: K, val index: Int, val end: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    initial: Routine,
    isNew: Boolean,
    onClose: () -> Unit,
    onSave: (Routine) -> Unit,
    onDelete: (String) -> Unit,
) {
    val context = LocalContext.current
    var routine by remember { mutableStateOf(initial) }
    var pickCondition by remember { mutableStateOf(false) }
    var pickAction by remember { mutableStateOf<Boolean?>(null) } // true = end actions
    var editCondition by remember { mutableStateOf<Editing<ConditionKind>?>(null) }
    var editAction by remember { mutableStateOf<Editing<ActionKind>?>(null) }
    var permission by remember { mutableStateOf<SpecialPermission?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    fun putCondition(index: Int, c: Condition) {
        var list = routine.conditions
        // "Start manually" can't be combined with automatic triggers.
        list = if (c is Condition.Manual) emptyList() else list.filter { it !is Condition.Manual }
        val i = if (c is Condition.Manual) -1 else index.takeIf { it in list.indices } ?: -1
        list = if (i >= 0) list.toMutableList().also { it[i] = c } else list + c
        routine = routine.copy(conditions = list)
    }

    fun putAction(index: Int, a: Action, end: Boolean) {
        val list = if (end) routine.endActions else routine.actions
        val next = if (index in list.indices) list.toMutableList().also { it[index] = a } else list + a
        routine = if (end) routine.copy(endActions = next) else routine.copy(actions = next)
        permission = a.neededPermissions().firstOrNull { !it.granted(context) }
    }

    var soundTarget by remember { mutableStateOf<Editing<ActionKind>?>(null) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val target = soundTarget ?: return@rememberLauncherForActivityResult
        soundTarget = null
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val uri = result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
        val kind = if (target.kind == ActionKind.RINGTONE) SoundKind.RINGTONE else SoundKind.NOTIFICATION
        val title = uri?.let { RingtoneManager.getRingtone(context, it)?.getTitle(context) } ?: "None"
        putAction(target.index, Action.Sound(kind, uri?.toString(), title), target.end)
    }

    fun openAction(kind: ActionKind, index: Int, end: Boolean) {
        if (kind == ActionKind.RINGTONE || kind == ActionKind.NOTIFICATION_SOUND) {
            soundTarget = Editing(kind, index, end)
            val type = if (kind == ActionKind.RINGTONE) RingtoneManager.TYPE_RINGTONE else RingtoneManager.TYPE_NOTIFICATION
            soundPicker.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, type)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                    .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false),
            )
        } else {
            editAction = Editing(kind, index, end)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isNew) "Add routine" else "Edit routine") },
                navigationIcon = { IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close") } },
                actions = {
                    if (!isNew) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Outlined.Delete, "Delete") }
                    TextButton(
                        onClick = { onSave(routine.copy(name = routine.name.trim())) },
                        enabled = routine.conditions.isNotEmpty() && routine.actions.isNotEmpty(),
                    ) { Text("Save") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            NameCard(routine) { routine = it }

            SectionCard("If") {
                routine.conditions.forEachIndexed { i, c ->
                    ItemRow(c.icon(), c.title(), c.summary(),
                        onClick = { if (c != Condition.Manual && c != Condition.Charging) editCondition = Editing(c.kind(), i) },
                        onRemove = { routine = routine.copy(conditions = routine.conditions.filterIndexed { j, _ -> j != i }) },
                    )
                }
                AddRow(
                    if (routine.conditions.isEmpty()) "Add what will trigger this routine" else "Add another condition",
                    enabled = !routine.isManual,
                ) { pickCondition = true }
            }

            SectionCard("Then") {
                routine.actions.forEachIndexed { i, a ->
                    ItemRow(a.icon(), a.title(), a.summary(),
                        onClick = { openAction(a.kind(), i, false) },
                        onRemove = { routine = routine.copy(actions = routine.actions.filterIndexed { j, _ -> j != i }) },
                    )
                }
                AddRow("Add what this routine will do") { pickAction = false }
            }

            SectionCard("When routine ends") {
                ListItem(
                    headlineContent = { Text("Undo changes") },
                    supportingContent = { Text("Put changed settings back the way they were") },
                    trailingContent = {
                        Switch(routine.reverseOnEnd, { routine = routine.copy(reverseOnEnd = it) })
                    },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    modifier = Modifier.clickable { routine = routine.copy(reverseOnEnd = !routine.reverseOnEnd) },
                )
                routine.endActions.forEachIndexed { i, a ->
                    ItemRow(a.icon(), a.title(), a.summary(),
                        onClick = { openAction(a.kind(), i, true) },
                        onRemove = { routine = routine.copy(endActions = routine.endActions.filterIndexed { j, _ -> j != i }) },
                    )
                }
                AddRow("Add what to do when it ends") { pickAction = true }
            }
            if (routine.conditions.size > 1) {
                Text(
                    "The routine runs while all of its conditions are met.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        }
    }

    if (pickCondition) {
        KindSheet("If", ConditionKind.entries.filter { it != ConditionKind.MANUAL || routine.conditions.isEmpty() },
            { it.title }, { it.icon }, onDismiss = { pickCondition = false }) { kind ->
            pickCondition = false
            when (kind) {
                ConditionKind.MANUAL -> putCondition(-1, Condition.Manual)
                ConditionKind.CHARGING -> putCondition(-1, Condition.Charging)
                else -> editCondition = Editing(kind, -1)
            }
        }
    }
    pickAction?.let { end ->
        KindSheet(if (end) "When routine ends" else "Then", ActionKind.entries, { it.title }, { it.icon },
            onDismiss = { pickAction = null }) { kind ->
            pickAction = null
            openAction(kind, -1, end)
        }
    }

    editCondition?.let { e ->
        val current = routine.conditions.getOrNull(e.index)
        val done: (Condition) -> Unit = { putCondition(e.index, it); editCondition = null }
        val dismiss = { editCondition = null }
        when (e.kind) {
            ConditionKind.TIME -> TimePeriodDialog(current as? Condition.TimePeriod, dismiss, done)
            ConditionKind.BLUETOOTH -> BluetoothDialog(current as? Condition.Bluetooth, dismiss, done)
            ConditionKind.WIFI -> WifiDialog(current as? Condition.Wifi, dismiss, done)
            else -> editCondition = null
        }
    }

    editAction?.let { e ->
        val current = (if (e.end) routine.endActions else routine.actions).getOrNull(e.index)
        val done: (Action) -> Unit = { editAction = null; putAction(e.index, it, e.end) }
        val dismiss = { editAction = null }
        when (e.kind) {
            ActionKind.ALARM -> AlarmDialog(current as? Action.ClockAlarm, dismiss, done)
            ActionKind.BRIGHTNESS -> BrightnessDialog(current as? Action.Brightness, dismiss, done)
            ActionKind.RINGER -> RingerDialog(current as? Action.RingerMode, dismiss, done)
            ActionKind.VOLUME -> VolumeDialog(current as? Action.Volume, dismiss, done)
            ActionKind.DND -> DndDialog(current as? Action.DoNotDisturb, dismiss, done)
            ActionKind.TIMEOUT -> TimeoutDialog(current as? Action.ScreenTimeout, dismiss, done)
            ActionKind.NIGHT_LIGHT -> OnOffDialog("Night Light", (current as? Action.NightLight)?.on, dismiss) {
                done(Action.NightLight(it))
            }
            ActionKind.EXTRA_DIM -> OnOffDialog("Extra dim", (current as? Action.ExtraDim)?.on, dismiss) {
                done(Action.ExtraDim(it))
            }
            else -> editAction = null
        }
    }

    permission?.let { PermissionDialog(it) { permission = null } }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete routine?") },
            text = { Text("If it's running, its changes are undone first.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete(routine.id) }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NameCard(routine: Routine, onChange: (Routine) -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RoutineBadge(routine, 56)
                Spacer(Modifier.width(16.dp))
                OutlinedTextField(
                    value = routine.name,
                    onValueChange = { onChange(routine.copy(name = it)) },
                    label = { Text("Routine name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                routineIcons.forEachIndexed { i, icon ->
                    val selected = i == routine.icon
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(
                                if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                CircleShape,
                            )
                            .clickable { onChange(routine.copy(icon = i)) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(icon, null, Modifier.size(20.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (0 until ROUTINE_COLOR_COUNT).forEach { i ->
                    val (bg, _) = routineColors(i)
                    Box(
                        Modifier
                            .size(36.dp)
                            .background(bg, CircleShape)
                            .then(
                                if (i == routine.color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier,
                            )
                            .clickable { onChange(routine.copy(color = i)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            content()
        }
    }
}

@Composable
private fun ItemRow(icon: ImageVector, title: String, summary: String, onClick: () -> Unit, onRemove: () -> Unit) {
    ListItem(
        leadingContent = { IconBubble(icon) },
        headlineContent = { Text(title) },
        supportingContent = { Text(summary) },
        trailingContent = {
            IconButton(onClick = onRemove) { Icon(Icons.Outlined.RemoveCircleOutline, "Remove") }
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun AddRow(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    if (!enabled) return
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Add, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(text, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun IconBubble(icon: ImageVector) {
    Box(
        Modifier.size(40.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(22.dp)) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <K> KindSheet(
    title: String,
    kinds: List<K>,
    label: (K) -> String,
    icon: (K) -> ImageVector,
    onDismiss: () -> Unit,
    onPick: (K) -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
        )
        kinds.forEach { k ->
            ListItem(
                leadingContent = { IconBubble(icon(k)) },
                headlineContent = { Text(label(k)) },
                colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
                modifier = Modifier.clickable { onPick(k) },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
