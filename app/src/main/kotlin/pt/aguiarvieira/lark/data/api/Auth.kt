package pt.aguiarvieira.lark.data.api

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

data class Credentials(val username: String, val password: String) {
    // keeps the password out of logs
    override fun toString() = "Credentials($username)"
}

interface CredentialStore {
    operator fun get(instance: HttpUrl): Credentials?
    operator fun set(instance: HttpUrl, credentials: Credentials?)
}

/**
 * @property rejected whether credentials were sent, but turned out to be wrong
 */
data class AuthChallenge(val instance: HttpUrl, val realm: String?, val rejected: Boolean)

/** Connects requests that need a login with the dialog asking for it. */
class AuthGate(private val store: CredentialStore) {
    private val mutableChallenge = MutableStateFlow<AuthChallenge?>(null)
    val challenge: StateFlow<AuthChallenge?> = mutableChallenge.asStateFlow()

    private val mutableRevision = MutableStateFlow(0)

    /** Changes when different credentials are in use, and failed requests are worth retrying. */
    val revision: StateFlow<Int> = mutableRevision.asStateFlow()

    fun credentials(instance: HttpUrl): Credentials? = store[instance]

    fun require(instance: HttpUrl, realm: String?, used: Credentials?) {
        // the login might have succeeded while this request was in flight
        if (store[instance] != used) return
        mutableChallenge.value = AuthChallenge(instance, realm, rejected = used != null)
    }

    fun submit(challenge: AuthChallenge, credentials: Credentials) {
        store[challenge.instance] = credentials
        mutableChallenge.value = null
        mutableRevision.update { it + 1 }
    }

    fun dismiss() {
        mutableChallenge.value = null
    }

    fun signOut(instance: HttpUrl) {
        store[instance] = null
        mutableRevision.update { it + 1 }
    }
}

/**
 * Adds HTTP basic auth to requests going to the instance, and only there, and
 * reports when it's missing or wrong. Used for the API, images and videos alike.
 */
class AuthInterceptor(private val instance: () -> HttpUrl, private val gate: AuthGate) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val origin = instance()
        val request = chain.request()
        if (!request.url.isSameOrigin(origin)) return chain.proceed(request)

        val credentials = gate.credentials(origin)
        val authorized = if (credentials == null) {
            request
        } else {
            request.newBuilder()
                .header("Authorization", basicAuth(credentials))
                .build()
        }

        val response = chain.proceed(authorized)
        // Media only loads after the API did, so it never needs to ask by itself
        if (response.code == 401 && request.url.encodedPath.startsWith("/api/")) {
            val challenge = response.challenges().firstOrNull { it.scheme.equals("Basic", ignoreCase = true) }
            if (challenge != null) gate.require(origin, challenge.realm, credentials)
        }
        return response
    }
}

fun basicAuth(credentials: Credentials): String =
    okhttp3.Credentials.basic(credentials.username, credentials.password, Charsets.UTF_8)
