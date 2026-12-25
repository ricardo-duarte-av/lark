package pt.aguiarvieira.lark.data.store

import androidx.datastore.core.DataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import pt.aguiarvieira.lark.data.api.Author
import pt.aguiarvieira.lark.data.api.Tweet
import pt.aguiarvieira.lark.data.api.TwitterList

/** Everything a Twitter account would usually remember, kept on the device. */
@Serializable
data class Library(
    val follows: List<Author> = emptyList(),
    val lists: List<TwitterList> = emptyList(),
    val bookmarks: List<Tweet> = emptyList(),
    val searches: List<String> = emptyList(),
) {
    fun follows(username: String) = follows.any { it.username.equals(username, ignoreCase = true) }
    fun hasList(id: String) = lists.any { it.id == id }
    fun hasBookmark(id: String) = bookmarks.any { it.id == id }
}

class LibraryStore(private val store: DataStore<Library>) {
    val library: Flow<Library> = store.data

    suspend fun toggleFollow(user: Author) = update { library ->
        val others = library.follows.filterNot { it.username.equals(user.username, ignoreCase = true) }
        if (others.size < library.follows.size) {
            library.copy(follows = others)
        } else {
            library.copy(follows = (others + user).sortedBy { it.name.lowercase() })
        }
    }

    suspend fun toggleList(list: TwitterList) = update { library ->
        val others = library.lists.filterNot { it.id == list.id }
        library.copy(lists = if (others.size < library.lists.size) others else others + list)
    }

    suspend fun toggleBookmark(tweet: Tweet) = update { library ->
        val others = library.bookmarks.filterNot { it.id == tweet.id }
        if (others.size < library.bookmarks.size) {
            library.copy(bookmarks = others)
        } else {
            // whoever retweeted it has nothing to do with the bookmark
            val original = tweet.copy(retweetId = null, retweetedBy = null, retweetedAt = null, pinned = false)
            library.copy(bookmarks = listOf(original) + others)
        }
    }

    suspend fun addSearch(query: String) = update { library ->
        val others = library.searches.filterNot { it.equals(query, ignoreCase = true) }
        library.copy(searches = (listOf(query) + others).take(MaxSearches))
    }

    suspend fun removeSearch(query: String) = update { it.copy(searches = it.searches - query) }

    private suspend fun update(transform: (Library) -> Library) {
        store.updateData { transform(it) }
    }

    private companion object {
        const val MaxSearches = 20
    }
}
