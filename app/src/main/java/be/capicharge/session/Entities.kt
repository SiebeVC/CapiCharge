package be.capicharge.session

import androidx.room.Entity
import androidx.room.PrimaryKey

/** An open tab (§8.4). Restored when the car reconnects. */
@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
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
