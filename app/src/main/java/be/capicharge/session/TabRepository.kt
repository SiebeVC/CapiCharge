package be.capicharge.session

/** A tab as stored: what's needed to bring it back after a disconnect or reboot (§8.4). */
data class SavedTab(val id: Long, val url: String, val title: String, val scrollY: Int)

/** The open tabs in order, and which one is active. */
data class SavedTabs(val tabs: List<SavedTab>, val activeId: Long?) {
    companion object {
        val EMPTY = SavedTabs(emptyList(), null)
    }
}

/**
 * Stores the open tabs (P5.1). The tab controller owns the live tabs and saves them as one
 * snapshot; this class keeps the stored list consistent: positions follow the list order and
 * exactly one tab is active.
 */
class TabRepository(private val dao: TabDao) {

    suspend fun load(): SavedTabs {
        val rows = dao.getAll().sortedBy { it.position }
        if (rows.isEmpty()) return SavedTabs.EMPTY
        val active = rows.firstOrNull { it.isActive } ?: rows.first()
        return SavedTabs(rows.map { SavedTab(it.id, it.url, it.title, it.scrollY) }, active.id)
    }

    suspend fun save(snapshot: SavedTabs) {
        val activeId = snapshot.activeId?.takeIf { id -> snapshot.tabs.any { it.id == id } }
            ?: snapshot.tabs.firstOrNull()?.id
        dao.replaceAll(
            snapshot.tabs.mapIndexed { index, tab ->
                TabEntity(tab.id, tab.url, tab.title, position = index, isActive = tab.id == activeId, scrollY = tab.scrollY)
            },
        )
    }

    suspend fun clear() = dao.deleteAll()
}

/** Where tabs go and which tab is active after one closes. Pure, so it's unit tested. */
object TabOrder {

    /** Index for a new tab: right after [openerIndex] (a link's new window), else at the end. */
    fun insertIndex(size: Int, openerIndex: Int?): Int =
        if (openerIndex != null && openerIndex in 0 until size) openerIndex + 1 else size

    /**
     * Index of the active tab after the tab at [closedIndex] closed, in the list without it, or
     * -1 when no tab is left. Closing the active tab activates the one to its right, or the
     * last tab when it was the rightmost.
     */
    fun activeAfterClose(closedIndex: Int, activeIndex: Int, sizeAfter: Int): Int = when {
        sizeAfter == 0 -> -1
        closedIndex == activeIndex -> closedIndex.coerceAtMost(sizeAfter - 1)
        closedIndex < activeIndex -> activeIndex - 1
        else -> activeIndex
    }

    /** First index of the [fit] tabs shown in the tab strip, chosen so the active tab is among them. */
    fun stripStart(size: Int, activeIndex: Int, fit: Int): Int {
        if (fit <= 0 || size <= fit) return 0
        return (activeIndex - fit / 2).coerceIn(0, size - fit)
    }
}
