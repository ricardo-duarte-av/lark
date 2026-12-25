package pt.aguiarvieira.lark.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.data.store.Library
import pt.aguiarvieira.lark.ui.LocalContainer
import pt.aguiarvieira.lark.ui.components.ActionButton
import pt.aguiarvieira.lark.ui.components.ConnectedButtons
import pt.aguiarvieira.lark.ui.components.LarkScaffold
import pt.aguiarvieira.lark.ui.components.MessageState
import pt.aguiarvieira.lark.ui.components.TweetCard
import pt.aguiarvieira.lark.ui.components.UserItem
import pt.aguiarvieira.lark.ui.components.withMargins
import pt.aguiarvieira.lark.ui.theme.segmentShape

private enum class Section(val label: Int, val icon: ImageVector, val empty: Int, val count: (Library) -> Int) {
    FOLLOWING(R.string.library_following, Icons.Rounded.Groups, R.string.library_no_follows, { it.follows.size }),
    LISTS(
        R.string.library_lists,
        Icons.AutoMirrored.Rounded.ViewList,
        R.string.library_no_lists,
        { it.lists.size },
    ),
    BOOKMARKS(
        R.string.library_bookmarks,
        Icons.Rounded.Bookmark,
        R.string.library_no_bookmarks,
        { it.bookmarks.size },
    ),
}

@Composable
fun LibraryScreen() {
    val container = LocalContainer.current
    val scope = rememberCoroutineScope()
    val library = container.library.collectAsStateWithLifecycle().value ?: return
    var section by rememberSaveable { mutableStateOf(Section.FOLLOWING) }

    LarkScaffold(title = stringResource(R.string.nav_library), topLevel = true) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = padding.withMargins(),
            verticalArrangement = Arrangement.spacedBy(
                if (section == Section.BOOKMARKS) 8.dp else ListItemDefaults.SegmentedGap,
            ),
        ) {
            item("sections") {
                ConnectedButtons(Section.entries, section, { section = it }, Modifier.padding(bottom = 8.dp)) {
                    stringResource(it.label)
                }
            }
            if (section.count(library) == 0) {
                item("empty") { MessageState(section.icon, stringResource(section.empty)) }
            }
            when (section) {
                Section.FOLLOWING ->
                    itemsIndexed(library.follows, key = { _, user -> user.username }) { index, user ->
                        UserItem(user, index, library.follows.size, Modifier.animateItem()) {
                            ActionButton(Icons.Rounded.PersonRemove, stringResource(R.string.unfollow), {
                                scope.launch { container.libraryStore.toggleFollow(user) }
                            })
                        }
                    }
                Section.LISTS ->
                    itemsIndexed(library.lists, key = { _, list -> list.id }) { index, list ->
                        ListItem(list, index, library.lists.size, Modifier.animateItem())
                    }
                Section.BOOKMARKS ->
                    itemsIndexed(library.bookmarks, key = { _, tweet -> tweet.id }) { _, tweet ->
                        TweetCard(tweet, segmentShape(0, 1), Modifier.animateItem())
                    }
            }
        }
    }
}
