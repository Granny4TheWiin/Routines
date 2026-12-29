package app.routines

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.Json
import java.io.File

/** All app state in one JSON file. Small enough to rewrite on every change. */
object Store {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> get() = _state
    private var loaded = false

    private fun file(context: Context) =
        File(context.createDeviceProtectedStorageContext().filesDir, "state.json")

    @Synchronized
    fun get(context: Context): AppState {
        if (!loaded) {
            _state.value = runCatching { json.decodeFromString<AppState>(file(context).readText()) }
                .getOrDefault(AppState())
            loaded = true
        }
        return _state.value
    }

    @Synchronized
    fun update(context: Context, change: (AppState) -> AppState): AppState {
        val next = change(get(context))
        _state.value = next
        val f = file(context)
        val tmp = File(f.parentFile, "state.json.tmp")
        tmp.writeText(json.encodeToString(AppState.serializer(), next))
        tmp.renameTo(f)
        return next
    }
}
