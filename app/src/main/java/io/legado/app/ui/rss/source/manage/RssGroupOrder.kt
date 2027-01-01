package io.legado.app.ui.rss.source.manage

import io.legado.app.help.config.AppConfig
import io.legado.app.utils.cnCompare

/**
 * 订阅源分组的手动排序。
 *
 * 分组本身来自 RssSource.sourceGroup（逗号分隔），这里只保存分组名的显示顺序；
 * 删除或改名分组时同步维护，新增分组追加到末尾。
 */
object RssGroupOrder {
    fun normalize(groups: Collection<String>): List<String> {
        val known = groups.toSet()
        val ordered = LinkedHashSet<String>()
        AppConfig.rssGroupOrder.forEach { if (it in known) ordered.add(it) }
        groups.filter { it !in ordered }
            .sortedWith { a, b -> a.cnCompare(b) }
            .forEach { ordered.add(it) }
        return ordered.toList()
    }

    fun save(order: List<String>) {
        AppConfig.rssGroupOrder = order
    }

    fun append(group: String) {
        if (group.isBlank()) return
        val order = AppConfig.rssGroupOrder.toMutableList()
        if (group !in order) order.add(group)
        save(order)
    }

    fun rename(oldGroup: String, newGroup: String?) {
        val order = AppConfig.rssGroupOrder.toMutableList()
        if (oldGroup !in order) {
            if (!newGroup.isNullOrBlank()) order.add(newGroup)
        } else if (newGroup.isNullOrBlank()) {
            order.removeAll { it == oldGroup }
        } else {
            val oldIndex = order.indexOf(oldGroup)
            order.removeAll { it == oldGroup || it == newGroup }
            order.add(oldIndex.coerceAtMost(order.size), newGroup)
        }
        save(order)
    }

    fun remove(group: String) {
        save(AppConfig.rssGroupOrder.filterNot { it == group })
    }
}
