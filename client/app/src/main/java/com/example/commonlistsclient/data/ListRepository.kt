package com.example.commonlistsclient.data

import com.example.commonlistsclient.data.local.CategoryDao
import com.example.commonlistsclient.data.local.CategoryEntity
import com.example.commonlistsclient.data.local.ItemDao
import com.example.commonlistsclient.data.local.ItemEntity
import com.example.commonlistsclient.data.local.ListDao
import com.example.commonlistsclient.data.local.ListEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ListRepository(
    private val listDao: ListDao,
    private val categoryDao: CategoryDao,
    private val itemDao: ItemDao,
) {

    fun observeLists(): Flow<List<ListEntity>> = listDao.observeAll()

    fun observeList(listId: String): Flow<ListEntity?> = listDao.observeOne(listId)

    fun observeCategories(listId: String): Flow<List<CategoryEntity>> = categoryDao.observeByList(listId)

    fun observeAllCategories(): Flow<List<CategoryEntity>> = categoryDao.observeAll()

    fun observeAllItems(): Flow<List<ItemEntity>> = itemDao.observeAll()

    fun observeItems(listId: String): Flow<List<ItemEntity>> = itemDao.observeByList(listId)

    suspend fun createList(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        listDao.upsert(
            ListEntity(
                id = newId(),
                title = clean,
                position = listDao.nextPosition(),
                updatedAt = now(),
            ),
        )
    }

    suspend fun addCategory(listId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        categoryDao.upsert(
            CategoryEntity(
                id = newId(),
                listId = listId,
                title = clean,
                position = categoryDao.nextPosition(listId),
                updatedAt = now(),
            ),
        )
    }

    suspend fun addItem(listId: String, categoryId: String?, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        itemDao.upsert(
            ItemEntity(
                id = newId(),
                listId = listId,
                categoryId = categoryId,
                text = clean,
                position = itemDao.nextPosition(listId, categoryId),
                updatedAt = now(),
            ),
        )
    }

    suspend fun toggleItem(itemId: String, checked: Boolean) {
        itemDao.setChecked(itemId, checked, now())
    }

    suspend fun deleteItem(itemId: String) {
        itemDao.markDeleted(itemId, now())
    }

    suspend fun deleteCategory(categoryId: String) {
        val timestamp = now()
        categoryDao.markDeleted(categoryId, timestamp)
        itemDao.clearCategory(categoryId, timestamp)
    }

    /**
     * Удаление списка помечает и его содержимое: иначе категории и пункты останутся
     * в базе живыми, хотя добраться до них будет неоткуда.
     */
    suspend fun deleteList(listId: String) {
        val timestamp = now()
        listDao.markDeleted(listId, timestamp)
        categoryDao.markAllDeletedForList(listId, timestamp)
        itemDao.markAllDeletedForList(listId, timestamp)
    }

    suspend fun updateListPosition(listId: String, position: Int) {
        listDao.updatePosition(listId, position, now())
    }

    /** Полная перенумерация: 0, 1000, 2000… Нужна, когда зазор между соседями исчерпан. */
    suspend fun renumberLists(orderedIds: List<String>) {
        val timestamp = now()
        orderedIds.forEachIndexed { index, listId ->
            listDao.updatePosition(listId, index * POSITION_STEP, timestamp)
        }
    }

    /**
     * Перенос пункта в группу: меняется категория и заново нумеруется целевая группа.
     * Позиции в исходной группе не трогаем — дырки в нумерации безвредны.
     */
    suspend fun moveItem(itemId: String, categoryId: String?, orderedInGroup: List<String>) {
        val timestamp = now()
        itemDao.moveToCategory(itemId, categoryId, timestamp)
        orderedInGroup.forEachIndexed { index, id ->
            itemDao.updatePosition(id, index * POSITION_STEP, timestamp)
        }
    }

    suspend fun renumberCategories(orderedIds: List<String>) {
        val timestamp = now()
        orderedIds.forEachIndexed { index, id ->
            categoryDao.updatePosition(id, index * POSITION_STEP, timestamp)
        }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    private fun now(): Long = System.currentTimeMillis()

    companion object {
        /** Шаг между позициями. Должен совпадать с выражением в [ListDao.nextPosition]. */
        const val POSITION_STEP = 1000
    }
}
