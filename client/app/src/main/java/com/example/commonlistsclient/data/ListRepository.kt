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

    fun observeCategories(listId: String): Flow<List<CategoryEntity>> = categoryDao.observeByList(listId)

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

    private fun newId(): String = UUID.randomUUID().toString()

    private fun now(): Long = System.currentTimeMillis()
}
