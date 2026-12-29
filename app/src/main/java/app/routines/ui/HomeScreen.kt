package app.routines.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.routines.Engine
import app.routines.Routine
import app.routines.Store
import kotlin.concurrent.thread

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(onEdit: (Routine) -> Unit, onAdd: () -> Unit) {
    val context = LocalContext.current
    val state by Store.state.collectAsState()
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = { TopAppBar(title = { Text("Routines") }, scrollBehavior = scroll) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text("Add routine") },
            )
        },
    ) { padding ->
        if (state.routines.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(padding).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Outlined.AutoMode, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(16.dp))
                Text(
                    "Routines change your phone's settings automatically, based on the time, place or what you're doing.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            return@Scaffold
        }

        val running = state.routines.filter { it.id in state.running }
        val others = state.routines.filter { it.id !in state.running }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (running.isNotEmpty()) {
                item { SectionHeader("Running") }
                itemsIndexed(running, key = { _, r -> r.id }) { i, r ->
                    RoutineCard(r, true, groupShape(i, running.size), onEdit)
                }
            }
            if (others.isNotEmpty()) {
                item { SectionHeader("My routines") }
                itemsIndexed(others, key = { _, r -> r.id }) { i, r ->
                    RoutineCard(r, false, groupShape(i, others.size), onEdit)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 20.dp, bottom = 8.dp),
    )
}

@Composable
private fun RoutineCard(routine: Routine, running: Boolean, shape: CornerBasedShape, onEdit: (Routine) -> Unit) {
    val context = LocalContext.current
    Surface(
        shape = shape,
        color = if (running) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().clickable { onEdit(routine) },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            RoutineBadge(routine, 48)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    routine.name.ifBlank { "Routine" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    (if (routine.isManual) routine.actions.joinToString(" · ") { it.title() }
                    else routine.conditions.joinToString(" · ") { it.summary() }).ifBlank { "Nothing set" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (running) {
                    Text(
                        "Running",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (routine.isManual) {
                FilledTonalIconButton(onClick = {
                    val app = context.applicationContext
                    thread { if (running) Engine.stop(app, routine.id) else Engine.start(app, routine) }
                }) {
                    Icon(if (running) Icons.Filled.Stop else Icons.Filled.PlayArrow, if (running) "Stop" else "Start")
                }
            } else {
                Switch(checked = routine.enabled, onCheckedChange = { on ->
                    val app = context.applicationContext
                    thread {
                        Store.update(app) { s ->
                            s.copy(routines = s.routines.map { if (it.id == routine.id) it.copy(enabled = on) else it })
                        }
                        Engine.evaluate(app)
                    }
                })
            }
        }
    }
}

/** The routine's icon in a tonal circle, colored by its color choice. */
@Composable
fun RoutineBadge(routine: Routine, sizeDp: Int) {
    val (bg, fg) = routineColors(routine.color)
    Box(
        Modifier.size(sizeDp.dp).background(bg, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(routineIcons[routine.icon.coerceIn(routineIcons.indices)], null, tint = fg, modifier = Modifier.size((sizeDp / 2).dp))
    }
}

const val ROUTINE_COLOR_COUNT = 10

/** Large corners at the ends of a group, small ones between items. */
fun groupShape(index: Int, count: Int): CornerBasedShape {
    val big = 24.dp
    val small = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else small, topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small, bottomEnd = if (index == count - 1) big else small,
    )
}

/** Badge colors: the first four follow the wallpaper theme, the rest are fixed hues. */
@Composable
fun routineColors(index: Int): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    fun fixed(light: Long, deep: Long) = if (dark) Color(deep) to Color(light) else Color(light) to Color(deep)
    return when (index % ROUTINE_COLOR_COUNT) {
        1 -> c.secondaryContainer to c.onSecondaryContainer
        2 -> c.tertiaryContainer to c.onTertiaryContainer
        3 -> c.errorContainer to c.onErrorContainer
        4 -> fixed(0xFFFFDCC2, 0xFF6E3900) // orange
        5 -> fixed(0xFFFFE086, 0xFF574500) // yellow
        6 -> fixed(0xFFC4EED0, 0xFF0F5223) // green
        7 -> fixed(0xFFB8EEEA, 0xFF00504C) // teal
        8 -> fixed(0xFFD6E3FF, 0xFF0F4A8A) // blue
        9 -> fixed(0xFFFFD8E8, 0xFF7A2950) // pink
        else -> c.primaryContainer to c.onPrimaryContainer
    }
}
