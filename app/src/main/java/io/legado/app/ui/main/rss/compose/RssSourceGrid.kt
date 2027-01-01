package io.legado.app.ui.main.rss.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.legado.app.ui.widget.components.VerticalScrollbar

/** 网格列数，对齐原 fragment_rss.xml 里 RecyclerView 的 spanCount=4 */
private const val RSS_GRID_COLUMN_COUNT = 4

/** "规则订阅"入口的稳定 key：它与订阅源同处一个网格，但既不过滤也不排序 */
private const val RSS_RULE_SUB_KEY = "rss_rule_subscription"

@Immutable
internal data class RssSourceGroupSection(
    val title: String,
    val sources: List<RssSourceItem>,
)

/**
 * 订阅页的订阅源网格。
 *
 * 普通浏览时按分组展示，分组标题横跨整行并可折叠；搜索时仍然平铺，不做分组。
 * "规则订阅"入口固定在首位，不随搜索、分组或排序变化。
 */
@Composable
internal fun RssSourceGrid(
    modifier: Modifier = Modifier,
    sourceItems: List<RssSourceItem>,
    bottomPaddingPx: Int,
    actions: RssSourceActions,
    grouped: Boolean = false,
    groupSections: List<RssSourceGroupSection> = emptyList(),
) {
    val gridState = rememberLazyGridState()
    val density = LocalDensity.current
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }
    // 底栏浮在内容之上：末行由单元格自身的 16dp 内边距与底栏隔开，这里只补底栏高度
    val bottomPadding = remember(bottomPaddingPx, density) {
        with(density) { bottomPaddingPx.toDp() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(RSS_GRID_COLUMN_COUNT),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding),
        ) {
            item(key = RSS_RULE_SUB_KEY) {
                RssRuleSubEntry(onClick = actions.onOpenRuleSub)
            }
            if (grouped && groupSections.isNotEmpty()) {
                groupSections.forEach { section ->
                    val collapsed = collapsedGroups[section.title] == true
                    item(
                        key = "rss_group_header:${section.title}",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        RssGroupHeader(
                            title = section.title,
                            count = section.sources.size,
                            expanded = !collapsed,
                            onClick = {
                                collapsedGroups[section.title] = !collapsed
                            },
                        )
                    }
                    if (!collapsed) {
                        items(
                            items = section.sources,
                            key = { "rss_group_item:${section.title}:${it.sourceUrl}" },
                        ) { sourceItem ->
                            RssSourceGridItem(
                                sourceItem = sourceItem,
                                actions = actions,
                            )
                        }
                    }
                }
            } else {
                items(items = sourceItems, key = { it.sourceUrl }) { sourceItem ->
                    RssSourceGridItem(
                        sourceItem = sourceItem,
                        actions = actions,
                    )
                }
            }
        }
        VerticalScrollbar(
            state = gridState,
            bottomInset = bottomPadding,
            modifier = Modifier.align(Alignment.CenterEnd),
        )
    }
}

@Composable
private fun RssGroupHeader(
    title: String,
    count: Int,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 8.dp, top = 8.dp, end = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(start = 4.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = count.toString(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall,
        )
    }
}
