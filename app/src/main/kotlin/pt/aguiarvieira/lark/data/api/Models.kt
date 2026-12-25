package pt.aguiarvieira.lark.data.api

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl

// These mirror nitter's /api/v1 responses. Fields the server may leave out or
// send as null have defaults, so that a newer or older instance still works.

@Serializable
enum class Verified {
    @SerialName("none") NONE,
    @SerialName("blue") BLUE,
    @SerialName("business") BUSINESS,
    @SerialName("government") GOVERNMENT,
}

@Serializable
enum class SegmentType {
    @SerialName("text") TEXT,
    @SerialName("mention") MENTION,
    @SerialName("hashtag") HASHTAG,
    @SerialName("cashtag") CASHTAG,
    @SerialName("link") LINK,
}

@Serializable
data class Segment(
    val type: SegmentType = SegmentType.TEXT,
    val text: String = "",
    val username: String? = null,
    val tag: String? = null,
    val url: String? = null,
)

fun List<Segment>.plainText(): String = joinToString("") { it.text }

/** The part of a user that's shown next to their tweets. */
@Serializable
data class Author(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val avatar: String? = null,
    val verified: Verified = Verified.NONE,
    val protected: Boolean = false,
)

@Serializable
data class UserStats(
    val tweets: Long = 0,
    val following: Long = 0,
    val followers: Long = 0,
    val likes: Long = 0,
    val media: Long = 0,
)

@Serializable
data class User(
    val id: String = "",
    val username: String = "",
    val name: String = "",
    val avatar: String? = null,
    val verified: Verified = Verified.NONE,
    val protected: Boolean = false,
    val banner: String? = null,
    val bannerColor: String? = null,
    val bio: List<Segment> = emptyList(),
    val location: String? = null,
    val website: String? = null,
    val joinedAt: Long? = null,
    val stats: UserStats = UserStats(),
) {
    fun toAuthor() = Author(id, username, name, avatar, verified, protected)
}

@Serializable
data class AccountInfo(
    val username: String = "",
    val joinedAt: Long? = null,
    val basedIn: String? = null,
    val source: String? = null,
    val usernameChanges: Int = 0,
    val lastUsernameChangeAt: Long? = null,
    val affiliateUsername: String? = null,
    val affiliateLabel: String? = null,
    val identityVerified: Boolean = false,
    val verifiedSince: Long? = null,
)

@Serializable
enum class MediaType {
    @SerialName("photo") PHOTO,
    @SerialName("video") VIDEO,
    @SerialName("gif") GIF,
}

@Serializable
data class VideoFile(val url: String, val bitrate: Long = 0, val resolution: Int? = null)

@Serializable
data class Media(
    val type: MediaType = MediaType.PHOTO,
    val url: String? = null,
    val thumbnail: String? = null,
    val original: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val alt: String? = null,
    val available: Boolean = true,
    val title: String? = null,
    val description: String? = null,
    val durationMs: Long? = null,
    val hls: String? = null,
    val mp4: List<VideoFile> = emptyList(),
) {
    val aspectRatio: Float?
        get() {
            val w = width ?: return null
            val h = height ?: return null
            return if (w > 0 && h > 0) w.toFloat() / h else null
        }

    /** The file to offer for saving or sharing, as opposed to streaming. */
    val downloadPath: String?
        get() = when (type) {
            MediaType.PHOTO -> original ?: url
            MediaType.GIF -> url
            MediaType.VIDEO -> mp4.firstOrNull()?.url
        }
}

@Serializable
data class Card(
    val kind: String = "",
    val url: String? = null,
    val title: String = "",
    val description: String? = null,
    val domain: String? = null,
    val image: String? = null,
    val video: Media? = null,
)

@Serializable
data class PollOption(val label: String, val votes: Long = 0)

@Serializable
data class Poll(
    val options: List<PollOption> = emptyList(),
    val votes: Long = 0,
    val leader: Int = -1,
    val status: String = "",
)

@Serializable
data class ArticlePreview(
    val id: String,
    val title: String = "",
    val preview: String? = null,
    val cover: String? = null,
)

@Serializable
data class TweetStats(
    val replies: Long = 0,
    val retweets: Long = 0,
    val likes: Long = 0,
    val views: Long = 0,
)

@Serializable
data class Tweet(
    val id: String,
    val available: Boolean = true,
    val unavailableReason: String? = null,
    val author: Author? = null,
    val createdAt: Long? = null,
    val text: List<Segment> = emptyList(),
    val replyToId: String? = null,
    val replyTo: List<String> = emptyList(),
    val pinned: Boolean = false,
    val hasThread: Boolean = false,
    val location: String? = null,
    val stats: TweetStats = TweetStats(),
    val media: List<Media> = emptyList(),
    val mediaTags: List<Author> = emptyList(),
    val editIds: List<String> = emptyList(),
    val isAd: Boolean = false,
    val isAI: Boolean = false,
    val quote: Tweet? = null,
    val card: Card? = null,
    val poll: Poll? = null,
    val communityNote: List<Segment> = emptyList(),
    val attribution: Author? = null,
    val article: ArticlePreview? = null,
    val retweetId: String? = null,
    val retweetedBy: Author? = null,
    val retweetedAt: Long? = null,
) {
    /** Unique within a timeline, where a tweet and its retweets can both appear. */
    val key: String get() = retweetId ?: id

    /** When it appeared in the timeline. */
    val timelineTime: Long get() = retweetedAt ?: createdAt ?: 0

    private val path get() = "${author?.username?.ifEmpty { null } ?: "i"}/status/$id"

    val url: String get() = "https://x.com/$path"

    /** Its page on a nitter instance. */
    fun urlOn(instance: HttpUrl): String = instance.newBuilder().addPathSegments(path).build().toString()
}

@Serializable
data class TweetThread(val tweets: List<Tweet> = emptyList(), val hasMore: Boolean = false) {
    val key: String get() = tweets.joinToString("-") { it.key }
    val timelineTime: Long get() = tweets.maxOfOrNull { it.timelineTime } ?: 0
}

@Serializable
data class Timeline(val threads: List<TweetThread> = emptyList(), val cursor: String? = null)

@Serializable
data class Replies(
    val threads: List<TweetThread> = emptyList(),
    val related: List<TweetThread> = emptyList(),
    val cursor: String? = null,
)

@Serializable
data class Conversation(
    val tweet: Tweet,
    val before: TweetThread = TweetThread(),
    val after: TweetThread = TweetThread(),
    val replies: Replies = Replies(),
)

@Serializable
data class EditHistory(val latest: Tweet, val history: List<Tweet> = emptyList())

@Serializable
data class UserPage(val users: List<User> = emptyList(), val cursor: String? = null)

@Serializable
data class TwitterList(
    val id: String,
    val name: String = "",
    val description: String? = null,
    val ownerUsername: String = "",
    val members: Long = 0,
    val banner: String? = null,
)

@Serializable
data class ListPage(val lists: List<TwitterList> = emptyList(), val cursor: String? = null)

@Serializable
data class CommunityRule(val name: String = "", val description: String? = null)

@Serializable
data class Community(
    val id: String,
    val name: String = "",
    val description: String? = null,
    val members: Long = 0,
    val banner: String? = null,
    val creator: Author? = null,
    val category: String? = null,
    val createdAt: Long? = null,
    val rules: List<CommunityRule> = emptyList(),
)

@Serializable
data class Broadcast(
    val id: String,
    val title: String = "",
    val live: Boolean = false,
    val thumbnail: String? = null,
    val host: Author? = null,
    val viewers: Long = 0,
    val startedAt: Long? = null,
    val stream: String? = null,
)

@Serializable
data class Space(
    val id: String,
    val title: String = "",
    val live: Boolean = false,
    val host: Author? = null,
    val admins: List<Author> = emptyList(),
    val speakers: List<Author> = emptyList(),
    val listeners: Long = 0,
    val startedAt: Long? = null,
    val stream: String? = null,
)

@Serializable
enum class BlockType {
    @SerialName("paragraph") PARAGRAPH,
    @SerialName("heading1") HEADING1,
    @SerialName("heading2") HEADING2,
    @SerialName("heading3") HEADING3,
    @SerialName("orderedItem") ORDERED_ITEM,
    @SerialName("unorderedItem") UNORDERED_ITEM,
    @SerialName("quote") QUOTE,
    @SerialName("code") CODE,
    @SerialName("media") MEDIA,
    @SerialName("tweet") TWEET,
    @SerialName("divider") DIVIDER,
}

@Serializable
data class ArticleSpan(
    val text: String = "",
    val bold: Boolean = false,
    val italic: Boolean = false,
    val strikethrough: Boolean = false,
    val underline: Boolean = false,
    val code: Boolean = false,
    val url: String? = null,
)

@Serializable
data class ArticleBlock(
    val type: BlockType = BlockType.PARAGRAPH,
    val spans: List<ArticleSpan> = emptyList(),
    val media: List<Media> = emptyList(),
    val caption: String? = null,
    val tweet: Tweet? = null,
)

@Serializable
data class Article(
    val id: String,
    val title: String = "",
    val cover: String? = null,
    val author: Author? = null,
    val createdAt: Long? = null,
    val stats: TweetStats = TweetStats(),
    val blocks: List<ArticleBlock> = emptyList(),
)

@Serializable
data class InstanceInfo(
    val software: String = "",
    val name: String = "",
    val apiVersion: Int = 0,
    val maxTimelineUsers: Int = 20,
)

@Serializable
internal data class UserResponse(val user: User)

@Serializable
internal data class AboutResponse(val about: AccountInfo)

@Serializable
internal data class ListResponse(val list: TwitterList)

@Serializable
internal data class CommunityResponse(val community: Community)

@Serializable
internal data class BroadcastResponse(val broadcast: Broadcast)

@Serializable
internal data class SpaceResponse(val space: Space)

@Serializable
internal data class ErrorResponse(val error: Body) {
    @Serializable
    data class Body(val code: String = "", val message: String = "")
}
