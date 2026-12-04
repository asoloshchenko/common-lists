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

    @Query("SELECT COALESCE(MAX(position), 0) + 1 FROM lists")
    suspend fun nextPosition(): Int
}
