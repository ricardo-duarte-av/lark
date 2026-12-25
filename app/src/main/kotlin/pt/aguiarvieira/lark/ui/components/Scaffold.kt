package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import pt.aguiarvieira.lark.R
import pt.aguiarvieira.lark.ui.LocalNavigator

/** @param topLevel whether it's one of the tabs, which have a large title that shrinks, and no way back */
@Composable
fun LarkScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topLevel: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    BoxWithConstraints(modifier) {
        CompositionLocalProvider(LocalPaneWidth provides maxWidth) {
            ScaffoldContent(title, subtitle, topLevel, actions, content)
        }
    }
}

@Composable
private fun ScaffoldContent(
    title: String,
    subtitle: String?,
    topLevel: Boolean,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior =
        if (topLevel) TopAppBarDefaults.exitUntilCollapsedScrollBehavior() else TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (topLevel) {
                // starts where the content does on large screens
                val inset = Modifier.padding(start = contentMargin() - MinMargin)
                LargeFlexibleTopAppBar(
                    title = { BarText(title, inset) },
                    subtitle = subtitle?.let { { BarText(it, inset) } },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            } else if (subtitle == null) {
                TopAppBar(
                    title = { BarText(title) },
                    navigationIcon = { BackButton() },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            } else {
                TopAppBar(
                    title = { BarText(title) },
                    subtitle = { BarText(subtitle) },
                    navigationIcon = { BackButton() },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            }
        },
        content = content,
    )
}

@Composable
private fun BarText(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun BackButton() {
    val navigator = LocalNavigator.current
    ActionButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back), navigator::back)
}

@Composable
fun ActionButton(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes(), modifier = modifier) {
        Icon(icon, contentDescription = description)
    }
}

private val MaxContentWidth = 640.dp
private val MinMargin = 12.dp
private val WideBreakpoint = 600.dp

/** The width of a screen, without the navigation next to it. */
private val LocalPaneWidth = compositionLocalOf { 0.dp }

@Composable
fun isWideWindow(): Boolean =
    with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } >= WideBreakpoint

@Composable
private fun contentMargin(): Dp = ((LocalPaneWidth.current - MaxContentWidth) / 2).coerceAtLeast(MinMargin)

/** Adds the margins of a list, which keep lines readable on large screens. */
@Composable
fun PaddingValues.withMargins(): PaddingValues {
    val direction = LocalLayoutDirection.current
    val margin = contentMargin()
    return PaddingValues(
        start = calculateStartPadding(direction) + margin,
        end = calculateEndPadding(direction) + margin,
        top = calculateTopPadding() + 4.dp,
        bottom = calculateBottomPadding() + 16.dp,
    )
}
