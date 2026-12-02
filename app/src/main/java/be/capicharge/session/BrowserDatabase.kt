package be.capicharge.session

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

/** Tabs and pinned sites (ADR-3). Schemas are exported to `app/schemas/` and committed. */
@Database(entities = [TabEntity::class, ShortcutEntity::class], version = 1, exportSchema = true)
abstract class BrowserDatabase : RoomDatabase() {
    abstract fun tabDao(): TabDao
    abstract fun shortcutDao(): ShortcutDao

    companion object {
        fun create(context: Context): BrowserDatabase =
            Room.databaseBuilder(context, BrowserDatabase::class.java, "browser.db")
                .addCallback(SeedDefaultPins)
                .build()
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
