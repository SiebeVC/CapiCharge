package be.capicharge.session

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Updates keep data (P6.7, QS-2). For every schema version exported to `app/schemas/`, an old
 * database is built from that schema with a row of data, then opened with the app's own
 * [BrowserDatabase.create] / [TabDatabase.create], as after installing a newer APK. Room fails
 * the open when a migration is missing or leaves a schema that doesn't match the entities.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun everyBrowserDatabaseVersionKeepsThePins() {
        for (version in versions(BrowserDatabase::class.java.name)) {
            oldDatabase(BrowserDatabase::class.java.name, version, BrowserDatabase.FILE) { db ->
                db.execSQL("INSERT INTO shortcuts (id, label, url, position) VALUES (7, 'Sporza', 'https://sporza.be', 0)")
            }
            val database = BrowserDatabase.create(context)
            try {
                val pins = runBlocking { database.shortcutDao().getAll() }
                assertEquals("pins after updating from version $version", listOf("Sporza"), pins.map { it.label })
                assertEquals("https://sporza.be", pins.single().url)
            } finally {
                database.close()
                context.deleteDatabase(BrowserDatabase.FILE)
            }
        }
    }

    @Test
    fun everyTabDatabaseVersionKeepsTheTabs() {
        for (version in versions(TabDatabase::class.java.name)) {
            oldDatabase(TabDatabase::class.java.name, version, TabDatabase.FILE) { db ->
                db.execSQL(
                    "INSERT INTO tabs (id, url, title, position, isActive, scrollY) " +
                        "VALUES (3, 'https://vrt.be/vrtmax/', 'VRT MAX', 0, 1, 420)",
                )
            }
            val database = TabDatabase.create(context)
            try {
                val tabs = runBlocking { database.tabDao().getAll() }
                assertEquals("tabs after updating from version $version", listOf("https://vrt.be/vrtmax/"), tabs.map { it.url })
                assertEquals(420, tabs.single().scrollY)
            } finally {
                database.close()
                context.deleteDatabase(TabDatabase.FILE)
            }
        }
    }

    @Test
    fun schemasAreExported() {
        assertTrue(versions(BrowserDatabase::class.java.name).isNotEmpty())
        assertTrue(versions(TabDatabase::class.java.name).isNotEmpty())
    }

    /** The exported versions; Gradle runs unit tests in the module folder. */
    private fun versions(schema: String): List<Int> =
        File("schemas/$schema").listFiles().orEmpty().mapNotNull { it.nameWithoutExtension.toIntOrNull() }.sorted()

    /** Writes [file] as Room left it at [version], using the exported schema, then lets [fill] add data. */
    private fun oldDatabase(schema: String, version: Int, file: String, fill: (SQLiteDatabase) -> Unit) {
        val json = JSONObject(File("schemas/$schema/$version.json").readText()).getJSONObject("database")
        context.deleteDatabase(file)
        val path = context.getDatabasePath(file).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val entities = json.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices")
                for (j in 0 until (indices?.length() ?: 0)) {
                    db.execSQL(indices!!.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = json.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.version = version
            fill(db)
        }
    }
}
