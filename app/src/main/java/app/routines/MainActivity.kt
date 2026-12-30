package app.routines

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.routines.ui.EditorScreen
import app.routines.ui.HomeScreen
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The service and problem notifications need this to show.
        if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 0)
        }
        Store.get(this)
        setContent {
            val context = LocalContext.current
            val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
            MaterialTheme(colorScheme = colors) {
                var editing by remember { mutableStateOf<Routine?>(null) }
                val draft = editing
                if (draft == null) {
                    HomeScreen(onEdit = { editing = it }, onAdd = { editing = Routine() })
                } else {
                    BackHandler { editing = null }
                    EditorScreen(
                        initial = draft,
                        isNew = Store.state.value.routines.none { it.id == draft.id },
                        onClose = { editing = null },
                        onSave = { saved ->
                            editing = null
                            val app = applicationContext
                            thread {
                                Store.update(app) { s ->
                                    val exists = s.routines.any { it.id == saved.id }
                                    s.copy(
                                        routines = if (exists) s.routines.map { if (it.id == saved.id) saved else it }
                                        else s.routines + saved,
                                    )
                                }
                                Engine.evaluate(app)
                            }
                        },
                        onDelete = { id ->
                            editing = null
                            val app = applicationContext
                            thread {
                                Engine.stop(app, id)
                                Store.update(app) { s -> s.copy(routines = s.routines.filter { it.id != id }) }
                                Engine.evaluate(app)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val app = applicationContext
        thread { Engine.evaluate(app) }
    }
}
