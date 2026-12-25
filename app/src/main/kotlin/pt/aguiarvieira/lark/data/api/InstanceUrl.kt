package pt.aguiarvieira.lark.data.api

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

const val DefaultInstance = "https://nitter.aguiarvieira.pt/"

object InstanceUrl {
    val default: HttpUrl = DefaultInstance.toHttpUrl()

    /**
     * Turns what a person would type, e.g. "nitter.net", into the root url of an
     * instance. Credentials in the url are dropped, they're asked for separately.
     */
    fun parse(input: String): HttpUrl? {
        val text = input.trim()
        if (text.isEmpty() || text.any(Char::isWhitespace)) return null
        val withScheme = if ("://" in text) text else "https://$text"
        val url = withScheme.toHttpUrlOrNull() ?: return null
        return HttpUrl.Builder().scheme(url.scheme).host(url.host).port(url.port).build()
    }
}

fun HttpUrl.isSameOrigin(other: HttpUrl): Boolean =
    scheme == other.scheme && host == other.host && port == other.port

/** Resolves a media path from the API. */
fun HttpUrl.media(path: String?): String? = path?.let { resolve(it) }?.toString()
