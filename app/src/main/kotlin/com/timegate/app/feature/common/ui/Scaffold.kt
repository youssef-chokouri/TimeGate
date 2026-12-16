package com.timegate.app.feature.common.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.timegate.app.R
import com.timegate.app.ui.theme.Space
import com.timegate.app.ui.theme.Tg

private val EDGE = Space.edge
private val BOTTOM_SPACE = 32.dp

/**
 * A One UI style page: a big title that shrinks into the top bar on scroll, then a list of cards.
 * [subtitle] is a small muted line under the title, in line with it. [spacing] is the gap between list items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TgPage(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    spacing: Dp = 8.dp,
    content: LazyListScope.() -> Unit
) {
    val background = MaterialTheme.colorScheme.background
    val colors = TopAppBarDefaults.topAppBarColors(
        containerColor = background,
        scrolledContainerColor = Tg.colors.card
    )
    // One compact bar on every page: a big title area only adds empty space above the content.
    val scroll = TopAppBarDefaults.pinnedScrollBehavior()
    val style = if (onBack == null) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = background,
        topBar = {
            TopAppBar(
                title = { Text(title, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(R.drawable.ic_back), stringResource(R.string.action_back))
                        }
                    }
                },
                actions = actions,
                colors = colors,
                scrollBehavior = scroll
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = EDGE,
                end = EDGE,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + BOTTOM_SPACE
            ),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            if (subtitle != null) {
                item {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Tg.colors.muted,
                        modifier = Modifier.padding(bottom = Space.s)
                    )
                }
            }
            content()
        }
    }
}

/** Small muted heading above a group of cards. */
@Composable
fun SectionLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = Tg.colors.muted,
        modifier = Modifier.padding(start = Space.xs, top = Space.m, bottom = Space.xs)
    )
}
