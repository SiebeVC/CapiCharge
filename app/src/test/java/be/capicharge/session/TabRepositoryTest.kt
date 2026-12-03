package be.capicharge.session

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** In-memory stand-in for Room's DAO; Room itself is tested on a device (P7.3). */
private class FakeTabDao : TabDao {
    var rows = emptyList<TabEntity>()

    override suspend fun getAll() = rows.sortedBy { it.position }

    override suspend fun upsertAll(tabs: List<TabEntity>) {
        val byId = tabs.associateBy { it.id }
        rows = rows.map { byId[it.id] ?: it } + tabs.filter { tab -> rows.none { it.id == tab.id } }
    }

    override suspend fun deleteAllExcept(keep: List<Long>) {
        rows = rows.filter { it.id in keep }
    }

    override suspend fun deleteAll() {
        rows = emptyList()
    }
}

class TabRepositoryTest {

    private val dao = FakeTabDao()
    private val repo = TabRepository(dao)

    private fun tab(id: Long, url: String = "https://example.com/$id", scrollY: Int = 0) =
        SavedTab(id, url, "Tab $id", scrollY)

    @Test
    fun emptyDatabaseLoadsNoTabs() = runBlocking {
        val loaded = repo.load()
        assertEquals(emptyList<SavedTab>(), loaded.tabs)
        assertNull(loaded.activeId)
    }

    @Test
    fun savedTabsComeBackInOrderWithActiveTabAndScroll() = runBlocking {
        val tabs = listOf(tab(7), tab(3, scrollY = 1200), tab(5))
        repo.save(SavedTabs(tabs, activeId = 3))

        val loaded = repo.load()
        assertEquals(tabs, loaded.tabs)
        assertEquals(3L, loaded.activeId)
        assertEquals(listOf(0, 1, 2), dao.rows.sortedBy { it.position }.map { it.position })
    }

    @Test
    fun savingAgainUpdatesAndRemovesClosedTabs() = runBlocking {
        repo.save(SavedTabs(listOf(tab(1), tab(2), tab(3)), activeId = 1))
        repo.save(SavedTabs(listOf(tab(3, url = "https://example.com/moved"), tab(1)), activeId = 3))

        val loaded = repo.load()
        assertEquals(listOf(3L, 1L), loaded.tabs.map { it.id })
        assertEquals("https://example.com/moved", loaded.tabs.first().url)
        assertEquals(3L, loaded.activeId)
    }

    @Test
    fun unknownActiveIdFallsBackToFirstTab() = runBlocking {
        repo.save(SavedTabs(listOf(tab(4), tab(9)), activeId = 42))
        assertEquals(4L, repo.load().activeId)
        assertEquals(1, dao.rows.count { it.isActive })
    }

    @Test
    fun storedListWithoutActiveTabActivatesFirst() = runBlocking {
        dao.rows = listOf(
            TabEntity(2, "https://b.example", "B", position = 1, isActive = false),
            TabEntity(1, "https://a.example", "A", position = 0, isActive = false),
        )
        assertEquals(1L, repo.load().activeId)
    }

    @Test
    fun emptyHomeTabIsKept() = runBlocking {
        repo.save(SavedTabs(listOf(tab(1, url = "")), activeId = 1))
        assertEquals("", repo.load().tabs.single().url)
    }

    @Test
    fun clearRemovesEverything() = runBlocking {
        repo.save(SavedTabs(listOf(tab(1), tab(2)), activeId = 2))
        repo.clear()
        assertEquals(SavedTabs.EMPTY, repo.load())
    }
}

class TabOrderTest {

    @Test
    fun newTabGoesAfterOpenerOrAtEnd() {
        assertEquals(2, TabOrder.insertIndex(size = 4, openerIndex = 1))
        assertEquals(4, TabOrder.insertIndex(size = 4, openerIndex = null))
        assertEquals(4, TabOrder.insertIndex(size = 4, openerIndex = 9))
        assertEquals(0, TabOrder.insertIndex(size = 0, openerIndex = null))
    }

    @Test
    fun closingActiveTabActivatesRightNeighbourOrLast() {
        // [a, B, c] close B -> [a, c], c active
        assertEquals(1, TabOrder.activeAfterClose(closedIndex = 1, activeIndex = 1, sizeAfter = 2))
        // [a, b, C] close C -> [a, b], b active
        assertEquals(1, TabOrder.activeAfterClose(closedIndex = 2, activeIndex = 2, sizeAfter = 2))
    }

    @Test
    fun closingOtherTabKeepsActiveTab() {
        // [a, b, C] close a -> [b, C]
        assertEquals(1, TabOrder.activeAfterClose(closedIndex = 0, activeIndex = 2, sizeAfter = 2))
        // [A, b, c] close c -> [A, b]
        assertEquals(0, TabOrder.activeAfterClose(closedIndex = 2, activeIndex = 0, sizeAfter = 2))
    }

    @Test
    fun closingLastTabLeavesNone() {
        assertEquals(-1, TabOrder.activeAfterClose(closedIndex = 0, activeIndex = 0, sizeAfter = 0))
    }

    @Test
    fun stripShowsWindowAroundActiveTab() {
        assertEquals(0, TabOrder.stripStart(size = 3, activeIndex = 2, fit = 5))
        assertEquals(0, TabOrder.stripStart(size = 6, activeIndex = 0, fit = 2))
        assertEquals(3, TabOrder.stripStart(size = 6, activeIndex = 4, fit = 2))
        assertEquals(4, TabOrder.stripStart(size = 6, activeIndex = 5, fit = 2))
        assertEquals(0, TabOrder.stripStart(size = 6, activeIndex = 3, fit = 0))
    }
}
