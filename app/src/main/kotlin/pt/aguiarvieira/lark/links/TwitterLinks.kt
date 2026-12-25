package pt.aguiarvieira.lark.links

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Maps the urls of Twitter, X and nitter to screens. */
object TwitterLinks {
    private val twitterHosts = setOf("twitter.com", "x.com")
    private val prefixes = listOf("www.", "mobile.", "m.")
    private val shortHosts = setOf("t.co", "pic.twitter.com", "pic.x.com")

    private val username = Regex("[A-Za-z0-9_]{1,20}")
    private val id = Regex("[0-9]{1,19}")
    private val mediaId = Regex("[A-Za-z0-9]{1,32}")
    private val link = Regex("https?://\\S+")

    // top level pages that would otherwise look like usernames
    private val reserved = setOf(
        "about", "account", "bookmarks", "compose", "download", "i", "intent", "jobs", "login", "logout",
        "messages", "notifications", "privacy", "settings", "share", "signup", "tos",
    )

    /** Finds the first link in a text shared from another app. */
    fun findUrl(text: String): String? =
        link.find(text)?.value?.trimEnd('.', ',', ')', '"', '\'')

    /**
     * @param url absolute, or a path on Twitter
     * @param instance whose links are recognized as well
     * @return null if it isn't a link to Twitter
     */
    fun parse(url: String, instance: HttpUrl): Route? {
        val absolute = if (url.startsWith("/") && !url.startsWith("//")) "https://x.com$url" else url
        val parsed = absolute.toHttpUrlOrNull() ?: return null
        val host = parsed.host

        return when {
            host in shortHosts -> parsed.pathSegments.first().takeIf(mediaId::matches)
                ?.let { Route.Resolve("/t.co/$it") }
                ?: Route.Unsupported(url)
            host == instance.host || bareHost(host) in twitterHosts ->
                parsePath(parsed) ?: Route.Unsupported(absolute)
            else -> null
        }
    }

    private fun bareHost(host: String): String =
        prefixes.firstOrNull(host::startsWith)?.let(host::removePrefix) ?: host

    private fun parsePath(url: HttpUrl): Route? {
        val path = url.pathSegments.filter(String::isNotEmpty)
        val first = path.firstOrNull()?.lowercase()
        return when {
            first == null || first == "home" -> Route.Home
            first == "explore" -> Route.Search()
            first == "search" -> parseSearch(url)
            first == "hashtag" -> path.getOrNull(1)?.let { Route.Search("#$it", SearchKind.LATEST) }
            first == "t.co" -> path.getOrNull(1)?.takeIf(mediaId::matches)?.let { Route.Resolve("/t.co/$it") }
            first == "i" -> parseInternal(path.drop(1))
            first == "intent" -> parseIntent(path.getOrNull(1), url)
            first !in reserved && username.matches(path[0]) -> parseUser(path[0], path.drop(1))
            else -> null
        }
    }

    private fun parseSearch(url: HttpUrl): Route {
        val kind = when (url.queryParameter("f")) {
            "live", "tweets" -> SearchKind.LATEST
            "media", "image", "video" -> SearchKind.MEDIA
            "user", "users" -> SearchKind.USERS
            "list", "lists" -> SearchKind.LISTS
            else -> SearchKind.TOP
        }
        return Route.Search(url.queryParameter("q").orEmpty(), kind)
    }

    private fun parseIntent(action: String?, url: HttpUrl): Route? {
        if (action != "user" && action != "follow") return null
        url.queryParameter("screen_name")?.takeIf(username::matches)?.let { return Route.Profile(it) }
        return url.queryParameter("user_id")?.takeIf(id::matches)?.let { Route.Resolve("/i/user/$it") }
    }

    private fun parseInternal(path: List<String>): Route? {
        val target = path.getOrNull(1) ?: return null
        val isId = id.matches(target)
        return when (path[0]) {
            "status" -> if (isId) Route.Tweet(target) else null
            "web" -> if (target == "status") parseInternal(path.drop(1)) else null
            "article" -> if (isId) Route.Article(target) else null
            "user" -> if (isId) Route.Resolve("/i/user/$target") else null
            "lists", "communities" -> if (isId) parseGroup(path[0], target, path.getOrNull(2)) else null
            "broadcasts" -> if (mediaId.matches(target)) Route.Broadcast(target) else null
            "spaces" -> if (mediaId.matches(target)) Route.Space(target) else null
            else -> null
        }
    }

    private fun parseGroup(type: String, id: String, page: String?): Route {
        val isList = type == "lists"
        return when {
            page == "members" -> Route.Users(if (isList) UsersKind.LIST_MEMBERS else UsersKind.COMMUNITY_MEMBERS, id)
            isList -> Route.TwitterList(id)
            else -> Route.Community(id)
        }
    }

    private fun parseUser(name: String, path: List<String>): Route? {
        val target = path.getOrNull(1)
        val isId = target != null && id.matches(target)
        return when (path.firstOrNull()) {
            null -> Route.Profile(name)
            "status", "statuses", "thread" -> when {
                !isId -> null
                path.getOrNull(2) == "history" -> Route.History(target)
                // photo/1, video/1, analytics etc. belong to the tweet
                else -> Route.Tweet(target)
            }
            "article" -> if (isId) Route.Article(target) else null
            "lists" -> target?.let { Route.ListBySlug(name, it) }
            "followers", "verified_followers" -> Route.Users(UsersKind.FOLLOWERS, name)
            "following" -> Route.Users(UsersKind.FOLLOWING, name)
            "with_replies" -> Route.Profile(name, "REPLIES")
            "media" -> Route.Profile(name, "MEDIA")
            "articles" -> Route.Profile(name, "ARTICLES")
            // likes, highlights etc. aren't available, but the profile is still useful
            else -> Route.Profile(name)
        }
    }
}
