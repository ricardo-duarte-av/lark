package pt.aguiarvieira.lark.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.data.PageSource
import pt.aguiarvieira.lark.data.Paginator
import pt.aguiarvieira.lark.data.api.ApiException

/** Keeps a list while its screen is on the back stack. */
class FeedViewModel<T : Any>(key: (T) -> Any, source: () -> PageSource<T>) : ViewModel() {
    val paginator = Paginator(viewModelScope, key, source)
    private var version: Any? = null

    fun load(version: Any) {
        if (this.version == version) return
        this.version = version
        paginator.reset()
    }
}

/**
 * @param name unique within the screen
 * @param version starts over when it changes
 */
@Composable
fun <T : Any> rememberFeed(
    name: String,
    key: (T) -> Any,
    version: Any? = null,
    source: () -> PageSource<T>,
): Paginator<T> {
    val session = LocalSession.current
    val model = viewModel(key = name) { FeedViewModel(key, source) }
    LaunchedEffect(model, session, version) { model.load(session to version) }
    return model.paginator
}

sealed interface Loaded<out T> {
    data object Loading : Loaded<Nothing>
    data class Failed(val error: ApiException) : Loaded<Nothing>
    data class Success<T>(val value: T) : Loaded<T>
}

val <T> Loaded<T>.valueOrNull: T? get() = (this as? Loaded.Success)?.value

/** Keeps a single thing while its screen is on the back stack. */
class ItemViewModel<T : Any>(private val fetch: suspend () -> T) : ViewModel() {
    private val mutableState = MutableStateFlow<Loaded<T>>(Loaded.Loading)
    val state: StateFlow<Loaded<T>> = mutableState.asStateFlow()

    private var version: Any? = null
    private var job: Job? = null

    fun load(version: Any) {
        if (this.version == version) return
        this.version = version
        reload()
    }

    fun reload() {
        job?.cancel()
        job = viewModelScope.launch {
            mutableState.value = Loaded.Loading
            mutableState.value = try {
                Loaded.Success(fetch())
            } catch (e: ApiException) {
                Loaded.Failed(e)
            }
        }
    }
}

@Composable
fun <T : Any> rememberItem(name: String, fetch: suspend () -> T): ItemViewModel<T> {
    val session = LocalSession.current
    val model = viewModel(key = name) { ItemViewModel(fetch) }
    LaunchedEffect(model, session) { model.load(session) }
    return model
}
