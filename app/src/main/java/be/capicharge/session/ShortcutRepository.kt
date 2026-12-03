package be.capicharge.session

import android.graphics.Bitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Pinned sites (P3.2). The car and the phone both observe [pins], so a change on one shows on
 * the other right away (same process, same Room database).
 */
class ShortcutRepository(
    private val dao: ShortcutDao,
    private val favicons: FaviconStore? = null,
) {
    val pins: Flow<List<PinnedSite>> = dao.observeAll().map { list -> list.map { it.toSite() } }

    suspend fun pin(url: String, label: String): Long {
        val all = dao.getAll()
        all.firstOrNull { Sites.samePage(it.url, url) }?.let { return it.id }
        val name = label.trim().ifEmpty { Sites.displayHost(url) }
        val id = dao.insert(ShortcutEntity(label = name, url = url, position = (all.maxOfOrNull { it.position } ?: -1) + 1))
        favicons?.fetch(url)?.let { path -> setFavicon(id, path) }
        return id
    }

    /** Pins the page, or unpins it when it's already pinned. Returns whether it's pinned now. */
    suspend fun toggle(url: String, label: String): Boolean {
        val existing = dao.getAll().firstOrNull { Sites.samePage(it.url, url) }
        return if (existing != null) {
            dao.delete(existing)
            false
        } else {
            pin(url, label)
            true
        }
    }

    suspend fun unpin(id: Long) {
        dao.getAll().firstOrNull { it.id == id }?.let { dao.delete(it) }
    }

    suspend fun rename(id: Long, label: String) {
        val name = label.trim()
        if (name.isEmpty()) return
        dao.getAll().firstOrNull { it.id == id }?.let { dao.update(it.copy(label = name)) }
    }

    /** Moves the pin at [from] to [to] (list indexes) and renumbers all positions. */
    suspend fun move(from: Int, to: Int) {
        val list = dao.getAll().toMutableList()
        if (from !in list.indices || to !in list.indices || from == to) return
        list.add(to, list.removeAt(from))
        dao.updateAll(list.mapIndexed { index, entity -> entity.copy(position = index) })
    }

    /** Stores an icon received while browsing, for every pin on the same host. */
    suspend fun onIconReceived(pageUrl: String, icon: Bitmap) {
        val host = Sites.host(pageUrl)
        val matching = dao.getAll().filter { Sites.host(it.url) == host && host.isNotEmpty() }
        if (matching.isEmpty()) return
        val path = favicons?.save(pageUrl, icon) ?: return
        dao.updateAll(matching.map { it.copy(faviconPath = path) })
    }

    /** Fetches `/favicon.ico` for pins without an icon, e.g. the default pins (P3.7). */
    suspend fun fetchMissingIcons() {
        val store = favicons ?: return
        // Also pins whose icon file is gone (deleted, or not restored from a backup).
        dao.getAll().filter { pin -> pin.faviconPath.let { it == null || !java.io.File(it).exists() } }.forEach { pin ->
            store.fetch(pin.url)?.let { path -> setFavicon(pin.id, path) }
        }
    }

    private suspend fun setFavicon(id: Long, path: String) {
        dao.getAll().firstOrNull { it.id == id }?.let { dao.update(it.copy(faviconPath = path)) }
    }

    private fun ShortcutEntity.toSite() = PinnedSite(id, label, url, faviconPath)
}
