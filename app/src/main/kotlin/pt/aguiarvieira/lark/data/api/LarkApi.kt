package pt.aguiarvieira.lark.data.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.coroutines.executeAsync
import java.io.IOException

val LarkJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

enum class ProfileTab(val path: String) {
    TWEETS("tweets"),
    REPLIES("replies"),
    MEDIA("media"),
    ARTICLES("articles"),
}

enum class ReplySort(val value: String) {
    RELEVANCE("relevance"),
    RECENCY("recency"),
    LIKES("likes"),
}

enum class TweetSearch(val value: String) {
    TOP("top"),
    LATEST("tweets"),
    MEDIA("media"),
}

/** Client for the JSON API of nitter, see its API.md. */
class LarkApi(private val client: OkHttpClient, private val baseUrl: suspend () -> HttpUrl) {
    private val resolver = client.newBuilder().followRedirects(false).build()

    suspend fun instance(): InstanceInfo {
        val info = get<InstanceInfo>("instance")
        if (info.apiVersion < 1) throw ApiException.Incompatible()
        return info
    }

    suspend fun user(name: String): User = get<UserResponse>("users/$name").user

    suspend fun about(name: String): AccountInfo = get<AboutResponse>("users/$name/about").about

    suspend fun userTimeline(name: String, tab: ProfileTab, cursor: String?): Timeline =
        get("users/$name/${tab.path}", "cursor" to cursor)

    suspend fun followers(name: String, cursor: String?): UserPage = get("users/$name/followers", "cursor" to cursor)

    suspend fun following(name: String, cursor: String?): UserPage = get("users/$name/following", "cursor" to cursor)

    suspend fun timeline(users: List<String>, cursor: String?): Timeline =
        get("timeline", "users" to users.joinToString(","), "cursor" to cursor)

    suspend fun tweet(id: String, sort: ReplySort): Conversation = get("tweets/$id", "sort" to sort.value)

    suspend fun replies(id: String, sort: ReplySort, cursor: String?): Replies =
        get("tweets/$id/replies", "sort" to sort.value, "cursor" to cursor)

    suspend fun history(id: String): EditHistory = get("tweets/$id/history")

    suspend fun article(id: String): Article = get("articles/$id")

    suspend fun searchTweets(query: String, kind: TweetSearch, cursor: String?): Timeline =
        get("search/tweets", "q" to query, "f" to kind.value, "cursor" to cursor)

    suspend fun searchUsers(query: String, cursor: String?): UserPage =
        get("search/users", "q" to query, "cursor" to cursor)

    suspend fun searchLists(query: String, cursor: String?): ListPage =
        get("search/lists", "q" to query, "cursor" to cursor)

    suspend fun list(id: String): TwitterList = get<ListResponse>("lists/$id").list

    suspend fun listTimeline(id: String, cursor: String?): Timeline = get("lists/$id/tweets", "cursor" to cursor)

    suspend fun listMembers(id: String, cursor: String?): UserPage = get("lists/$id/members", "cursor" to cursor)

    suspend fun listBySlug(owner: String, slug: String): TwitterList =
        get<ListResponse>("users/$owner/lists/$slug").list

    suspend fun community(id: String): Community = get<CommunityResponse>("communities/$id").community

    suspend fun communityTimeline(id: String, latest: Boolean, cursor: String?): Timeline =
        get("communities/$id/tweets", "sort" to if (latest) "latest" else "top", "cursor" to cursor)

    suspend fun communityMedia(id: String, cursor: String?): Timeline =
        get("communities/$id/media", "cursor" to cursor)

    suspend fun communityMembers(id: String, cursor: String?): UserPage =
        get("communities/$id/members", "cursor" to cursor)

    suspend fun broadcast(id: String): Broadcast = get<BroadcastResponse>("broadcasts/$id").broadcast

    suspend fun space(id: String): Space = get<SpaceResponse>("spaces/$id").space

    /**
     * Follows links Twitter redirects itself, like t.co, by asking the instance.
     * Returns null if they lead nowhere.
     */
    suspend fun resolve(path: String): HttpUrl? {
        val url = baseUrl().resolve(path) ?: return null
        return resolver.request(url) { response ->
            if (response.code == 401) throw ApiException.AuthRequired()
            response.header("Location")?.let(url::resolve)
        }
    }

    private suspend inline fun <reified T> get(path: String, vararg query: Pair<String, String?>): T {
        val url = baseUrl().newBuilder()
            .addPathSegments("api/v1/$path")
            .apply { query.forEach { (name, value) -> if (value != null) addQueryParameter(name, value) } }
            .build()
        return client.request(url) { response ->
            val body = response.body.string()
            if (!response.isSuccessful) throw response.toException(body)
            try {
                LarkJson.decodeFromString<T>(body)
            } catch (e: SerializationException) {
                throw ApiException.Incompatible(e)
            }
        }
    }

    private suspend fun <T> OkHttpClient.request(url: HttpUrl, read: (Response) -> T): T =
        withContext(Dispatchers.IO) {
            try {
                newCall(Request.Builder().url(url).build()).executeAsync().use(read)
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException.Network(e)
            }
        }
}

private fun Response.toException(body: String): ApiException {
    val error = try {
        LarkJson.decodeFromString<ErrorResponse>(body).error
    } catch (_: SerializationException) {
        null
    }
    return when {
        code == 401 -> ApiException.AuthRequired()
        code == 429 -> ApiException.RateLimited()
        // a proxy's error page, or a nitter without the API
        error == null -> if (code >= 500) ApiException.Server(code) else ApiException.Incompatible()
        code >= 500 -> ApiException.Server(code)
        else -> ApiException.Rejected(error.code, error.message)
    }
}
