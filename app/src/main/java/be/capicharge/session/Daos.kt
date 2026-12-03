package be.capicharge.session

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY position")
    suspend fun getAll(): List<TabEntity>

    @Upsert
    suspend fun upsertAll(tabs: List<TabEntity>)

    @Query("DELETE FROM tabs WHERE id NOT IN (:keep)")
    suspend fun deleteAllExcept(keep: List<Long>)

    @Query("DELETE FROM tabs")
    suspend fun deleteAll()

    /** Makes the table hold exactly [tabs]. */
    @Transaction
    suspend fun replaceAll(tabs: List<TabEntity>) {
        if (tabs.isEmpty()) {
            deleteAll()
        } else {
            deleteAllExcept(tabs.map { it.id })
            upsertAll(tabs)
        }
    }
}

@Dao
interface ShortcutDao {
    @Query("SELECT * FROM shortcuts ORDER BY position")
    fun observeAll(): Flow<List<ShortcutEntity>>

    @Query("SELECT * FROM shortcuts ORDER BY position")
    suspend fun getAll(): List<ShortcutEntity>

    @Update
    suspend fun updateAll(shortcuts: List<ShortcutEntity>)

    @Insert
    suspend fun insert(shortcut: ShortcutEntity): Long

    @Update
    suspend fun update(shortcut: ShortcutEntity)

    @Delete
    suspend fun delete(shortcut: ShortcutEntity)
}
