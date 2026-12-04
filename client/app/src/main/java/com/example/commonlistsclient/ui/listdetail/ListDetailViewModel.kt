package com.example.commonlistsclient.ui.listdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.commonlistsclient.CommonListsApplication
import com.example.commonlistsclient.data.ListRepository
import com.example.commonlistsclient.data.local.CategoryEntity
import com.example.commonlistsclient.data.local.ItemEntity
import com.example.commonlistsclient.data.local.ListEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Группа пунктов на экране. category = null — группа «Без категории».
 */
data class ItemGroup(
    val category: CategoryEntity?,
    val items: List<ItemEntity>,
)

sealed interface ListDetailUiState {
    data object Loading : ListDetailUiState

    /** Список удалён на другом устройстве или ссылка устарела. */
    data object NotFound : ListDetailUiState

    data class Content(
        val list: ListEntity,
        val groups: List<ItemGroup>,
    ) : ListDetailUiState
}

class ListDetailViewModel(
    private val repository: ListRepository,
    private val listId: String,
) : ViewModel() {

    val uiState: StateFlow<ListDetailUiState> = combine(
        repository.observeList(listId),
        repository.observeCategories(listId),
        repository.observeItems(listId),
    ) { list: ListEntity?, categories: List<CategoryEntity>, items: List<ItemEntity> ->
        if (list == null || list.deleted) {
            ListDetailUiState.NotFound
        } else {
            ListDetailUiState.Content(list, buildGroups(categories, items))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ListDetailUiState.Loading,
    )

    fun addItem(text: String, categoryId: String?) {
        viewModelScope.launch { repository.addItem(listId, categoryId, text) }
    }

    fun addCategory(title: String) {
        viewModelScope.launch { repository.addCategory(listId, title) }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch { repository.deleteCategory(categoryId) }
    }

    fun toggleItem(itemId: String, checked: Boolean) {
        viewModelScope.launch { repository.toggleItem(itemId, checked) }
    }

    fun deleteItem(itemId: String) {
        viewModelScope.launch { repository.deleteItem(itemId) }
    }

    /**
     * Группы строятся из категорий, а не из пунктов: пустая категория должна быть
     * видна на экране. Пункт, чья категория удалена (или её нет), попадает
     * в «Без категории».
     */
    private fun buildGroups(
        categories: List<CategoryEntity>,
        items: List<ItemEntity>,
    ): List<ItemGroup> {
        val knownIds = categories.mapTo(HashSet()) { it.id }
        val uncategorized = items.filter { item -> item.categoryId?.let { it in knownIds } != true }

        return buildList(categories.size + 1) {
            if (uncategorized.isNotEmpty()) {
                add(ItemGroup(category = null, items = uncategorized))
            }
            categories.forEach { category ->
                add(ItemGroup(category = category, items = items.filter { it.categoryId == category.id }))
            }
        }
    }

    companion object {
        fun factory(listId: String) = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CommonListsApplication
                ListDetailViewModel(app.container.listRepository, listId)
            }
        }
    }
}
