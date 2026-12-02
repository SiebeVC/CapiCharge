package be.capicharge.session

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** In-memory stand-in for Room's DAO; Room itself is tested on a device (P7.3). */
private class FakeShortcutDao : ShortcutDao {
    private val rows = MutableStateFlow<List<ShortcutEntity>>(emptyList())
    private var nextId = 1L

    override fun observeAll(): Flow<List<ShortcutEntity>> = rows.map { list -> list.sortedBy { it.position } }
    override suspend fun getAll() = rows.value.sortedBy { it.position }

    override suspend fun insert(shortcut: ShortcutEntity): Long {
        val id = nextId++
        rows.value = rows.value + shortcut.copy(id = id)
        return id
    }

    override suspend fun update(shortcut: ShortcutEntity) = updateAll(listOf(shortcut))

    override suspend fun updateAll(shortcuts: List<ShortcutEntity>) {
        val byId = shortcuts.associateBy { it.id }
        rows.value = rows.value.map { byId[it.id] ?: it }
    }

    override suspend fun delete(shortcut: ShortcutEntity) {
        rows.value = rows.value.filterNot { it.id == shortcut.id }
    }
}

class ShortcutRepositoryTest {

    private val repo = ShortcutRepository(FakeShortcutDao())

    private suspend fun labels() = repo.pins.first().map { it.label }

    @Test
    fun pinAppendsAndShowsInFlow() = runBlocking {
        repo.pin("https://www.youtube.com", "YouTube")
        repo.pin("https://www.vrt.be/vrtmax/", "VRT MAX")
        assertEquals(listOf("YouTube", "VRT MAX"), labels())
    }

    @Test
    fun pinningTheSamePageTwiceKeepsOne() = runBlocking {
        val a = repo.pin("https://www.youtube.com/", "YouTube")
        val b = repo.pin("http://youtube.com", "Again")
        assertEquals(a, b)
        assertEquals(listOf("YouTube"), labels())
    }

    @Test
    fun emptyLabelUsesHost() = runBlocking {
        repo.pin("https://www.vtmgo.be", " ")
        assertEquals(listOf("vtmgo.be"), labels())
    }

    @Test
    fun toggleUnpinsAndPins() = runBlocking {
        assertTrue(repo.toggle("https://www.wikipedia.org", "Wikipedia"))
        assertFalse(repo.toggle("https://wikipedia.org/", "Wikipedia"))
        assertEquals(emptyList<String>(), labels())
    }

    @Test
    fun renameAndUnpin() = runBlocking {
        val id = repo.pin("https://www.telenet.tv", "Telenet")
        repo.rename(id, "  Telenet TV ")
        assertEquals(listOf("Telenet TV"), labels())
        repo.rename(id, "   ")
        assertEquals(listOf("Telenet TV"), labels())
        repo.unpin(id)
        assertEquals(emptyList<String>(), labels())
    }

    @Test
    fun moveReordersAndRenumbers() = runBlocking {
        listOf("A", "B", "C", "D").forEach { repo.pin("https://$it.example", it) }
        repo.move(0, 2)
        assertEquals(listOf("B", "C", "A", "D"), labels())
        repo.move(3, 0)
        assertEquals(listOf("D", "B", "C", "A"), labels())
        repo.move(0, 9)
        assertEquals(listOf("D", "B", "C", "A"), labels())
    }
}
