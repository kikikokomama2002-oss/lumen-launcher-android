package com.lumen.launcher.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface LauncherDao {
    @Query("SELECT * FROM home_items ORDER BY inDock DESC, pageIndex ASC, cellY ASC, cellX ASC")
    fun observeHomeItems(): Flow<List<HomeItemEntity>>

    @Query("SELECT * FROM home_items")
    suspend fun getHomeItemsOnce(): List<HomeItemEntity>

    @Query("SELECT * FROM folder_children ORDER BY orderIndex ASC")
    fun observeFolderChildren(): Flow<List<FolderChildEntity>>

    @Query("SELECT * FROM folder_children")
    suspend fun getFolderChildrenOnce(): List<FolderChildEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHomeItems(items: List<HomeItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolderChildren(children: List<FolderChildEntity>)

    @Query("DELETE FROM home_items")
    suspend fun clearHomeItems()

    @Query("DELETE FROM folder_children")
    suspend fun clearFolderChildren()

    @Transaction
    suspend fun replaceHomeLayout(items: List<HomeItemEntity>, children: List<FolderChildEntity>) {
        clearHomeItems()
        clearFolderChildren()
        if (items.isNotEmpty()) upsertHomeItems(items)
        if (children.isNotEmpty()) upsertFolderChildren(children)
    }

    @Query("SELECT * FROM app_customizations")
    fun observeAppCustomizations(): Flow<List<AppCustomizationEntity>>

    @Query("SELECT * FROM app_customizations")
    suspend fun getAppCustomizationsOnce(): List<AppCustomizationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppCustomization(entity: AppCustomizationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAppCustomizations(entities: List<AppCustomizationEntity>)

    @Query("DELETE FROM app_customizations")
    suspend fun clearAppCustomizations()

    @Query("SELECT * FROM smart_feed_cards ORDER BY orderIndex ASC")
    fun observeSmartFeedCards(): Flow<List<SmartFeedCardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSmartFeedCards(cards: List<SmartFeedCardEntity>)

    @Query("DELETE FROM smart_feed_cards")
    suspend fun clearSmartFeedCards()
}

@Database(
    entities = [
        HomeItemEntity::class,
        FolderChildEntity::class,
        AppCustomizationEntity::class,
        SmartFeedCardEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class LumenDatabase : RoomDatabase() {
    abstract fun launcherDao(): LauncherDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    "ALTER TABLE home_items ADD COLUMN folderColor TEXT NOT NULL DEFAULT 'WHITE'"
                )
            }
        }

        @Volatile
        private var INSTANCE: LumenDatabase? = null

        fun getInstance(context: Context): LumenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LumenDatabase::class.java,
                    "lumen_launcher.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
