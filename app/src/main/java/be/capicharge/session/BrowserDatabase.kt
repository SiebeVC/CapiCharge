package be.capicharge.session

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/** Tabs and pinned sites (ADR-3). Schemas are exported to `app/schemas/` and committed. */
@Database(entities = [TabEntity::class, ShortcutEntity::class], version = 1, exportSchema = true)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        fun create(context: Context): BrowserDatabase =
            Room.databaseBuilder(context, BrowserDatabase::class.java, "browser.db").build()
    }
}
