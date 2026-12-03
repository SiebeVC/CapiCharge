package be.capicharge.session

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * An open tab (§8.4), in [TabDatabase]. Restored when the car reconnects. Ids are handed out by
 * the tab controller, so the table is written as one snapshot.
 */
@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val id: Long,
    val url: String,
    val title: String,
    val position: Int,
    val isActive: Boolean,
    val scrollY: Int = 0,
)

/** A pinned site (user shortcut), shown on Home and in the tab overview. */
@Entity(tableName = "shortcuts")
data class ShortcutEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val url: String,
    val position: Int,
    val faviconPath: String? = null,
)
