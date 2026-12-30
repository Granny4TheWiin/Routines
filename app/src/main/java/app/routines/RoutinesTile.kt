package app.routines

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.routines.ui.TilePanelDialog
import kotlin.concurrent.thread

/**
 * Quick settings tile for manual routines. With one manual routine it starts or
 * stops it directly; with several it shows a list to pick from.
 */
class RoutinesTile : TileService() {
    override fun onStartListening() = update()

    override fun onClick() {
        val state = Store.get(this)
        val manual = state.routines.filter { it.enabled && it.isManual }
        when {
            manual.isEmpty() -> return
            manual.size == 1 -> toggle(manual.single())
            else -> runCatching { showDialog(TilePanelDialog(this)) }.onFailure { openApp() }
        }
    }

    private fun openApp() {
        val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
        )
    }

    private fun toggle(routine: Routine) {
        val app = applicationContext
        thread {
            if (routine.id in Store.get(app).running) Engine.stop(app, routine.id) else Engine.start(app, routine)
        }
    }

    private fun update() {
        val tile = qsTile ?: return
        val state = Store.get(this)
        val running = state.routines.filter { it.id in state.running }
        tile.state = if (running.isEmpty()) Tile.STATE_INACTIVE else Tile.STATE_ACTIVE
        tile.label = "Routines"
        tile.subtitle = when {
            running.isEmpty() -> "Off"
            running.size == 1 -> running.single().name.ifBlank { "Running" }
            else -> "${running.size} running"
        }
        tile.updateTile()
    }

    companion object {
        fun refresh(context: Context) {
            runCatching { requestListeningState(context, ComponentName(context, RoutinesTile::class.java)) }
        }
    }
}
