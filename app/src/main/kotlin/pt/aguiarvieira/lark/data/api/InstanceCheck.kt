package pt.aguiarvieira.lark.data.api

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.HttpUrl
import okhttp3.OkHttpClient

// The first tweet and its author, which any working instance knows
private const val SampleUser = "jack"
private const val SampleTweet = "20"

/**
 * Tests whether an instance has the API Lark needs, which regular ones don't, by
 * loading a bit of everything.
 *
 * @throws ApiException saying what's wrong with it
 */
suspend fun checkInstance(client: OkHttpClient, url: HttpUrl, credentials: Credentials?) {
    // on its own, as this login isn't in use yet, and might be wrong
    val gate = AuthGate(FixedCredentials(credentials))
    val ownClient = client.newBuilder()
        .apply { interceptors().clear() }
        .addInterceptor(AuthInterceptor({ url }, gate))
        .build()
    val api = LarkApi(ownClient) { url }

    probe { api.instance() }
    coroutineScope {
        listOf(
            async { probe { ensure(api.user(SampleUser).username.equals(SampleUser, ignoreCase = true)) } },
            async { probe { api.timeline(listOf(SampleUser), cursor = null) } },
            async { probe { ensure(api.tweet(SampleTweet, ReplySort.RELEVANCE).tweet.id == SampleTweet) } },
        ).awaitAll()
    }
}

private suspend fun probe(request: suspend () -> Unit) = try {
    request()
} catch (_: ApiException.RateLimited) {
    // it has the API, and only needs a break
} catch (e: ApiException.Rejected) {
    throw ApiException.Incompatible(e)
}

private fun ensure(condition: Boolean) {
    if (!condition) throw ApiException.Incompatible()
}

private class FixedCredentials(private val credentials: Credentials?) : CredentialStore {
    override fun get(instance: HttpUrl) = credentials
    override fun set(instance: HttpUrl, credentials: Credentials?) = Unit
}
