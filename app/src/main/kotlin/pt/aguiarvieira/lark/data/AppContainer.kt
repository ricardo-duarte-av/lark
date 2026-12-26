package pt.aguiarvieira.lark.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.KSerializer
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import pt.aguiarvieira.lark.data.api.AuthGate
import pt.aguiarvieira.lark.data.api.AuthInterceptor
import pt.aguiarvieira.lark.data.api.CredentialStore
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.LarkApi
import pt.aguiarvieira.lark.data.store.EncryptedCredentialStore
import pt.aguiarvieira.lark.data.store.JsonSerializer
import pt.aguiarvieira.lark.data.store.Library
import pt.aguiarvieira.lark.data.store.LibraryStore
import pt.aguiarvieira.lark.data.store.Settings
import pt.aguiarvieira.lark.data.store.SettingsStore
import java.util.concurrent.TimeUnit

/** The objects that live as long as the app. */
class AppContainer(
    private val context: Context,
    credentials: CredentialStore = EncryptedCredentialStore(context),
) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settingsStore = SettingsStore(dataStore("settings.json", Settings(), Settings.serializer()))
    val libraryStore = LibraryStore(dataStore("library.json", Library(), Library.serializer()))

    /** Null until read from disk, so that nothing is requested from the wrong instance. */
    val settings: StateFlow<Settings?> = settingsStore.settings.stateIn(scope, SharingStarted.Eagerly, null)
    val library: StateFlow<Library?> = libraryStore.library.stateIn(scope, SharingStarted.Eagerly, null)

    /** Whether there is anything to show yet. */
    val isLoaded get() = settings.value != null && library.value != null

    val authGate = AuthGate(credentials)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(::currentInstance, authGate))
        // Nitter waits for Twitter, and might have to retry
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    val api = LarkApi(httpClient) { settings.filterNotNull().first().instanceUrl }

    fun imageLoader(): ImageLoader = ImageLoader.Builder(context)
        // shares the login of the instance with the API
        .components { add(OkHttpNetworkFetcherFactory(callFactory = { httpClient })) }
        .crossfade(true)
        .build()

    fun currentInstance(): HttpUrl = settings.value?.instanceUrl ?: InstanceUrl.default

    private fun <T> dataStore(name: String, default: T, serializer: KSerializer<T>) = DataStoreFactory.create(
        serializer = JsonSerializer(default, serializer),
        corruptionHandler = ReplaceFileCorruptionHandler { default },
        produceFile = { context.dataStoreFile(name) },
    )
}

val Settings.instanceUrl: HttpUrl get() = InstanceUrl.parse(instance) ?: InstanceUrl.default
