package pt.aguiarvieira.lark.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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

/** @param topLevel whether it's one of the tabs, which have a larger title and no way back */
@Composable
fun LarkScaffold(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    topLevel: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val titleText = @Composable { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    val subtitleText: (@Composable () -> Unit)? =
        subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            if (topLevel) {
                LargeFlexibleTopAppBar(
                    title = titleText,
                    subtitle = subtitleText,
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                )
            } else {
                MediumFlexibleTopAppBar(
                    title = titleText,
                    subtitle = subtitleText,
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
private val WideBreakpoint = 600.dp

@Composable
private fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }

@Composable
fun isWideWindow(): Boolean = windowWidth() >= WideBreakpoint

/** Adds the margins of a list, which keep lines readable on large screens. */
@Composable
fun PaddingValues.withMargins(): PaddingValues {
    val direction = LocalLayoutDirection.current
    val margin = ((windowWidth() - MaxContentWidth) / 2).coerceAtLeast(12.dp)
    return PaddingValues(
        start = calculateStartPadding(direction) + margin,
        end = calculateEndPadding(direction) + margin,
        top = calculateTopPadding() + 4.dp,
        bottom = calculateBottomPadding() + 16.dp,
    )
}
