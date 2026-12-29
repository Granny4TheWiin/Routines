package app.routines.ui

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.view.ViewGroup
import androidx.activity.ComponentDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.routines.Engine
import app.routines.Routine
import app.routines.Store
import kotlin.concurrent.thread

/** The panel the quick settings tile opens: one card per manual routine, in its own color. */
class TilePanelDialog(context: Context) : ComponentDialog(context) {
    init {
        setContentView(
            ComposeView(context).apply {
                setContent {
                    val ctx = LocalContext.current
                    val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
                    MaterialTheme(colorScheme = colors) { TilePanel(onClose = { dismiss() }) }
                }
            },
        )
        window?.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
    }

    override fun onStart() {
        super.onStart()
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
}

@Composable
private fun TilePanel(onClose: () -> Unit) {
    val state by Store.state.collectAsState()
    val manual = state.routines.filter { it.enabled && it.isManual }
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    ) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp)) {
            Text(
                "Routines",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(start = 8.dp, bottom = 16.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                manual.forEach { r -> RoutineColorCard(r, r.id in state.running) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onClose) { Text("Done") }
            }
        }
    }
}

@Composable
private fun RoutineColorCard(routine: Routine, running: Boolean) {
    val context = LocalContext.current
    val (bg, fg) = routineColors(routine.color)
    Surface(
        onClick = {
            val app = context.applicationContext
            thread { if (running) Engine.stop(app, routine.id) else Engine.start(app, routine) }
        },
        shape = RoundedCornerShape(20.dp),
        color = bg,
        contentColor = fg,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (running) Modifier.border(2.dp, fg, RoundedCornerShape(20.dp)) else Modifier),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(fg.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(routineIcons[routine.icon.coerceIn(routineIcons.indices)], null, Modifier.size(24.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    routine.name.ifBlank { "Routine" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    if (running) "Running" else routine.actions.joinToString(" · ") { it.title() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = fg.copy(alpha = if (running) 1f else 0.8f),
                    fontWeight = if (running) FontWeight.Medium else null,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(40.dp).background(fg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (running) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    if (running) "Stop" else "Start",
                    tint = bg,
                )
            }
        }
    }
}
