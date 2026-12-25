package pt.aguiarvieira.lark.data.api

import java.io.IOException

sealed class ApiException(message: String, cause: Throwable? = null) : IOException(message, cause) {
    /** The instance couldn't be reached. */
    class Network(cause: IOException) : ApiException("Network error: ${cause.message}", cause)

    /** Something in front of the instance asks for a login. */
    class AuthRequired : ApiException("Authentication required")

    /** The instance ran out of Twitter sessions or rate limit. */
    class RateLimited : ApiException("Rate limited")

    /** The instance understood the request, but there's nothing to show. */
    class Rejected(val code: String, override val message: String) : ApiException(message)

    /** The response isn't from a nitter with the JSON API. */
    class Incompatible(cause: Throwable? = null) : ApiException("Not a compatible nitter instance", cause)

    /** The instance or its proxy failed. */
    class Server(val status: Int) : ApiException("Server error $status")
}
