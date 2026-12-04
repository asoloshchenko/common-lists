package com.example.commonlistsclient.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {

    /** Все живые категории всех списков — для превью на экране списков. */
    @Query("SELECT * FROM categories WHERE deleted = 0 ORDER BY listId, position ASC, title ASC")
    fun observeAll(): Flow<List<CategoryEntity>>

    /** Порядок групп задаётся полем position, а не алфавитом. */
    @Query("SELECT * FROM categories WHERE listId = :listId AND deleted = 0 ORDER BY position ASC, title ASC")
    fun observeByList(listId: String): Flow<List<CategoryEntity>>

    @Upsert
    suspend fun upsert(category: CategoryEntity)

    @Query("SELECT COALESCE(MAX(position), 0) + 1000 FROM categories WHERE listId = :listId")
    suspend fun nextPosition(listId: String): Int

    @Query("UPDATE categories SET position = :position, updatedAt = :updatedAt WHERE id = :categoryId")
    suspend fun updatePosition(categoryId: String, position: Int, updatedAt: Long)

    @Query("UPDATE categories SET deleted = 1, updatedAt = :updatedAt WHERE id = :categoryId")
    suspend fun markDeleted(categoryId: String, updatedAt: Long)

    @Query("UPDATE categories SET deleted = 1, updatedAt = :updatedAt WHERE listId = :listId AND deleted = 0")
    suspend fun markAllDeletedForList(listId: String, updatedAt: Long)
}
