package pt.aguiarvieira.lark.links

import androidx.annotation.Keep
import kotlinx.serialization.Serializable

/** The screens of the app. */
@Serializable
sealed interface Route {
    @Serializable data object Home : Route

    @Serializable data class Search(val query: String = "", val kind: SearchKind = SearchKind.TOP) : Route

    @Serializable data object Library : Route

    @Serializable data object Settings : Route

    @Serializable data class Profile(val username: String, val tab: String? = null) : Route

    @Serializable data class Tweet(val id: String) : Route

    @Serializable data class History(val id: String) : Route

    @Serializable data class Article(val id: String) : Route

    @Serializable data class TwitterList(val id: String) : Route

    @Serializable data class Community(val id: String) : Route

    @Serializable data class Users(val kind: UsersKind, val id: String) : Route

    @Serializable data class Broadcast(val id: String) : Route

    @Serializable data class Space(val id: String) : Route

    /** @property media the serialized attachments, since they aren't stored anywhere */
    @Serializable data class Viewer(val media: String, val index: Int) : Route

    /** A link that needs the network to find out where it leads. */
    @Serializable data class Resolve(val path: String) : Route

    @Serializable data class ListBySlug(val owner: String, val slug: String) : Route

    /** A link to a part of Twitter nitter doesn't have. */
    @Serializable data class Unsupported(val url: String) : Route
}

@Serializable
@Keep
enum class SearchKind { TOP, LATEST, MEDIA, USERS, LISTS }

@Serializable
@Keep
enum class UsersKind { FOLLOWERS, FOLLOWING, LIST_MEMBERS, COMMUNITY_MEMBERS }
