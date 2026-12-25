package pt.aguiarvieira.lark.data.store

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import pt.aguiarvieira.lark.data.api.DefaultInstance

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class Settings(
    val instance: String = DefaultInstance,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val hideRetweets: Boolean = false,
)

class SettingsStore(private val store: DataStore<Settings>) {
    val settings: Flow<Settings> = store.data

    suspend fun update(transform: (Settings) -> Settings) {
        store.updateData { transform(it) }
    }
}
