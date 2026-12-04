package com.example.commonlistsclient.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ItemDao {

    /** Все живые пункты всех списков — для превью на экране списков. Один запрос вместо N. */
    @Query("SELECT * FROM items WHERE deleted = 0 ORDER BY listId, checked ASC, position ASC")
    fun observeAll(): Flow<List<ItemEntity>>

    /** Порядок задаётся только полем position: ручная перестановка и «выполненные вниз» несовместимы. */
    @Query("SELECT * FROM items WHERE listId = :listId AND deleted = 0 ORDER BY position ASC")
    fun observeByList(listId: String): Flow<List<ItemEntity>>

    @Upsert
    suspend fun upsert(item: ItemEntity)

    @Query("UPDATE items SET checked = :checked, updatedAt = :updatedAt WHERE id = :itemId")
    suspend fun setChecked(itemId: String, checked: Boolean, updatedAt: Long)

    @Query("UPDATE items SET deleted = 1, updatedAt = :updatedAt WHERE id = :itemId")
    suspend fun markDeleted(itemId: String, updatedAt: Long)

    /**
     * Удаление категории не уносит пункты с собой: у них обнуляется ссылка,
     * и они переезжают в группу «Без категории».
     */
    @Query("UPDATE items SET categoryId = NULL, updatedAt = :updatedAt WHERE categoryId = :categoryId AND deleted = 0")
    suspend fun clearCategory(categoryId: String, updatedAt: Long)

    @Query("UPDATE items SET deleted = 1, updatedAt = :updatedAt WHERE listId = :listId AND deleted = 0")
    suspend fun markAllDeletedForList(listId: String, updatedAt: Long)

    @Query("UPDATE items SET position = :position, updatedAt = :updatedAt WHERE id = :itemId")
    suspend fun updatePosition(itemId: String, position: Int, updatedAt: Long)

    @Query("UPDATE items SET categoryId = :categoryId, updatedAt = :updatedAt WHERE id = :itemId")
    suspend fun moveToCategory(itemId: String, categoryId: String?, updatedAt: Long)

    @Query("SELECT COALESCE(MAX(position), 0) + 1000 FROM items WHERE listId = :listId AND categoryId IS :categoryId")
    suspend fun nextPosition(listId: String, categoryId: String?): Int
}
