package com.example.commonlistsclient.ui.lists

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

/** Сколько строк превью влезает в квадратную карточку при шрифте 1.3×. */
private const val PREVIEW_LINES = 4

/** Заголовок группы «Без категории» в превью. */
private const val UNCATEGORIZED_TITLE = "Без категории"

/**
 * Строка превью. [isHeader] отличает категорию от пункта: заголовки рисуются
 * мельче и цветом акцента, пункты — обычным текстом с маркером.
 * [indent] включается только у пунктов внутри группы; если категорий в списке
 * нет, пункты идут без отступа.
 */
data class PreviewLine(
    val text: String,
    val isHeader: Boolean,
    val indent: Boolean = false,
)

/** Карточка списка: сам список и до [PREVIEW_LINES] строк превью. */
data class ListCard(
    val list: ListEntity,
    val preview: List<PreviewLine>,
)

sealed interface ListsUiState {
    data object Loading : ListsUiState
    data object Empty : ListsUiState
    data class Content(val cards: List<ListCard>) : ListsUiState
}

class ListsViewModel(private val repository: ListRepository) : ViewModel() {

    val uiState: StateFlow<ListsUiState> = combine(
        repository.observeLists(),
        repository.observeAllCategories(),
        repository.observeAllItems(),
    ) { lists, categories, items ->
        if (lists.isEmpty()) {
            ListsUiState.Empty
        } else {
            ListsUiState.Content(buildCards(lists, categories, items))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ListsUiState.Loading,
    )

    fun createList(title: String) {
        viewModelScope.launch { repository.createList(title) }
    }

    /**
     * Превью: категория заголовком, под ней первый её пункт; в конце — «Без категории»
     * с пунктами, у которых категории нет (или она удалена).
     *
     * Место в карточке конечно, поэтому «Без категории» резервируется заранее:
     * иначе она вытеснялась бы категориями и до неё никогда не доходило.
     */
    private fun buildCards(
        lists: List<ListEntity>,
        categories: List<CategoryEntity>,
        items: List<ItemEntity>,
    ): List<ListCard> {
        val categoriesByList = categories.groupBy { it.listId }
        val itemsByList = items.groupBy { it.listId }

        return lists.map { list ->
            val listCategories = categoriesByList[list.id].orEmpty()
            val listItems = itemsByList[list.id].orEmpty()
            val knownIds = listCategories.mapTo(HashSet()) { it.id }
            val uncategorized = listItems.filter { item -> item.categoryId?.let { it in knownIds } != true }

            val uncategorizedLines = buildList {
                if (uncategorized.isNotEmpty() && listCategories.isNotEmpty()) {
                    add(PreviewLine(text = UNCATEGORIZED_TITLE, isHeader = true))
                    uncategorized.firstOrNull()?.let {
                        add(PreviewLine(text = it.text, isHeader = false, indent = true))
                    }
                }
            }

            val categoryBudget = (PREVIEW_LINES - uncategorizedLines.size).coerceAtLeast(0)
            val categoryLines = buildList {
                for (category in listCategories) {
                    if (size >= categoryBudget) break
                    add(PreviewLine(text = category.title, isHeader = true))
                    val firstItem = listItems.firstOrNull { it.categoryId == category.id }
                    if (firstItem != null && size < categoryBudget) {
                        add(PreviewLine(text = firstItem.text, isHeader = false, indent = true))
                    }
                }
            }

            val preview = if (listCategories.isEmpty()) {
                // Категорий нет — показываем просто первые пункты, без отступа.
                uncategorized
                    .take(PREVIEW_LINES)
                    .map { PreviewLine(text = it.text, isHeader = false, indent = false) }
            } else {
                (categoryLines + uncategorizedLines).take(PREVIEW_LINES)
            }

            ListCard(list = list, preview = preview)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as CommonListsApplication
                ListsViewModel(app.container.listRepository)
            }
        }
    }
}
