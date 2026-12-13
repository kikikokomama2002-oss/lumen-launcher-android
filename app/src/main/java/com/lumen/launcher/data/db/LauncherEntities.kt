package com.lumen.launcher.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_items")
data class HomeItemEntity(
    @PrimaryKey val id: String,
    val type: String, // APP, FOLDER, WIDGET, SHORTCUT
    val pageIndex: Int,
    val cellX: Int,
    val cellY: Int,
    val spanX: Int,
    val spanY: Int,
    val inDock: Boolean,
    val dockIndex: Int,
    val componentKey: String?,
    val packageName: String?,
    val className: String?,
    val userSerial: Long,
    val label: String,
    val appWidgetId: Int,
    val shortcutId: String?,
    val placeholderUntilEpochMs: Long?,
    @ColumnInfo(defaultValue = "'WHITE'")
    val folderColor: String = "WHITE"
)

@Entity(tableName = "folder_children")
data class FolderChildEntity(
    @PrimaryKey val id: String,
    val folderId: String,
    val orderIndex: Int,
    val componentKey: String,
    val packageName: String,
    val className: String,
    val userSerial: Long,
    val label: String
)

@Entity(tableName = "app_customizations")
data class AppCustomizationEntity(
    @PrimaryKey val componentKey: String,
    val customLabel: String?,
    val customIconUri: String?,
    val isHidden: Boolean,
    val isLocked: Boolean,
    val lastUsedEpochMs: Long
)

@Entity(tableName = "smart_feed_cards")
data class SmartFeedCardEntity(
    @PrimaryKey val cardType: String,
    val orderIndex: Int,
    val isCollapsed: Boolean,
    val isEnabled: Boolean
)
