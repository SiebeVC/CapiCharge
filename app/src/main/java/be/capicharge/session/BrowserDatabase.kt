package be.capicharge.session

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteTable
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Pinned sites (ADR-3). Android backup includes this file (P5.8). Schemas are exported to
 * `app/schemas/` and committed.
 *
 * Version 2 moved the tabs to [TabDatabase], which backup leaves out.
 */
@Database(
    entities = [ShortcutEntity::class],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2, spec = BrowserDatabase.TabsMoved::class)],
)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun shortcutDao(): ShortcutDao

    @DeleteTable(tableName = "tabs")
    class TabsMoved : AutoMigrationSpec

    companion object {
        const val FILE = "browser.db"

        fun create(context: Context): BrowserDatabase =
            Room.databaseBuilder(context, BrowserDatabase::class.java, FILE)
                .addCallback(SeedDefaultPins)
                .build()
    }
}

/**
 * Open tabs (P5.1), in their own file so Android backup can leave them out (P5.8) and "Clear
 * browsing data" can wipe them without touching the pins.
 */
@Database(entities = [TabEntity::class], version = 1, exportSchema = true)
abstract class TabDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao

    companion object {
        const val FILE = "tabs.db"

        fun create(context: Context): TabDatabase =
            Room.databaseBuilder(context, TabDatabase::class.java, FILE).build()
    }
}

/** Default pinned sites, inserted once when the database is created (P3.7). */
val DEFAULT_PINS = listOf(
    "YouTube" to "https://www.youtube.com",
    "Wikipedia" to "https://www.wikipedia.org",
    "VRT MAX" to "https://www.vrt.be/vrtmax/",
    "VTM GO" to "https://www.vtmgo.be",
    "Telenet TV" to "https://www.telenet.tv",
)

private object SeedDefaultPins : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        DEFAULT_PINS.forEachIndexed { position, (label, url) ->
            db.execSQL(
                "INSERT INTO shortcuts (label, url, position) VALUES (?, ?, ?)",
                arrayOf<Any>(label, url, position),
            )
        }
    }
}
