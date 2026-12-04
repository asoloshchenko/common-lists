package com.example.commonlistsclient.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ListDao {

    /** Flow переизлучает значение при каждом изменении таблицы — UI обновляется сам. */
    @Query("SELECT * FROM lists WHERE deleted = 0 ORDER BY position ASC, title ASC")
    fun observeAll(): Flow<List<ListEntity>>

    /** Заголовок экрана деталей. null — списка нет или он помечен удалённым. */
    @Query("SELECT * FROM lists WHERE id = :listId")
    fun observeOne(listId: String): Flow<ListEntity?>

    @Upsert
    suspend fun upsert(list: ListEntity)

    @Query("UPDATE lists SET deleted = 1, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun markDeleted(listId: String, updatedAt: Long)

    @Query("UPDATE lists SET position = :position, updatedAt = :updatedAt WHERE id = :listId")
    suspend fun updatePosition(listId: String, position: Int, updatedAt: Long)

    /** Шаг 1000 между позициями: вставка посередине меняет одну строку, а не весь порядок. */
    @Query("SELECT COALESCE(MAX(position), 0) + 1000 FROM lists")
    suspend fun nextPosition(): Int
}
