package com.torbox.manager.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Local-only library data (TorBox has no watchlist/metadata API):
 * favorites, custom categories and an offline snapshot of the last
 * successful library load. Clearly separated from TorBox account data.
 */
@Entity(tableName = "favorites", primaryKeys = ["type", "itemId"])
data class FavoriteEntity(
    val type: String,
    val itemId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String
)

@Entity(tableName = "item_categories", primaryKeys = ["type", "itemId", "categoryId"])
data class ItemCategoryEntity(
    val type: String,
    val itemId: Long,
    val categoryId: Long
)

@Entity(tableName = "library_snapshot")
data class SnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val json: String,
    val updatedAt: Long
)

@Dao
interface LibraryDao {
    @Query("SELECT * FROM favorites")
    fun favorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun favoritesOnce(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE type = :type AND itemId = :itemId")
    suspend fun removeFavorite(type: String, itemId: Long)

    @Query("SELECT * FROM categories ORDER BY name")
    fun categories(): Flow<List<CategoryEntity>>

    @Insert
    suspend fun addCategory(category: CategoryEntity): Long

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: Long)

    @Query("DELETE FROM item_categories WHERE categoryId = :id")
    suspend fun clearCategoryItems(id: Long)

    @Query("SELECT * FROM item_categories")
    fun itemCategories(): Flow<List<ItemCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun assignCategory(link: ItemCategoryEntity)

    @Query("DELETE FROM item_categories WHERE type = :type AND itemId = :itemId AND categoryId = :categoryId")
    suspend fun unassignCategory(type: String, itemId: Long, categoryId: Long)

    @Query("SELECT * FROM library_snapshot WHERE id = 1")
    suspend fun snapshot(): SnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(snapshot: SnapshotEntity)

    @Query("DELETE FROM library_snapshot")
    suspend fun clearSnapshot()
}

@Database(
    entities = [
        FavoriteEntity::class, CategoryEntity::class,
        ItemCategoryEntity::class, SnapshotEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LibraryDb : RoomDatabase() {
    abstract fun dao(): LibraryDao
}
