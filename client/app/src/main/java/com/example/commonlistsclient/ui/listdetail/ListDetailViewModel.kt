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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds

private const val UNCATEGORIZED_KEY = "none"

/** Строка «Без категории», нарисованная перед списком категорий во время их переноса. */
private const val PINNED_ROWS = 1

/**
 * Плоский список строк экрана: заголовок группы или пункт.
 * Перетаскивание работает по индексам этого списка, поэтому заголовки в нём
 * такие же строки, как и пункты, — иначе индексы разъедутся.
 */
sealed interface DetailRow {
    val key: String

    data class Header(val category: CategoryEntity?) : DetailRow {
        override val key: String get() = "header-${category?.id ?: UNCATEGORIZED_KEY}"
    }

    data class Item(val item: ItemEntity) : DetailRow {
        override val key: String get() = "item-${item.id}"
    }
}

sealed interface ListDetailUiState {
    data object Loading : ListDetailUiState

    /** Список удалён на другом устройстве или ссылка устарела. */
    data object NotFound : ListDetailUiState

    data class Content(
        val list: ListEntity,
        val rows: List<DetailRow>,
        /** Идёт перенос категории: «Без категории» нарисована отдельно и в списке строк её нет. */
        val isCategoryDragging: Boolean = false,
    ) : ListDetailUiState
}

class ListDetailViewModel(
    private val repository: ListRepository,
    private val listId: String,
) : ViewModel() {

    /** Порядок строк во время жеста: база не успевает ответить за кадр. */
    private val draggedRows = MutableStateFlow<List<DetailRow>?>(null)

    private var draggedItemId: String? = null
    private val draggedCategoryId = MutableStateFlow<String?>(null)

    /** Полный список строк до сворачивания: из него собираем обратно после жеста. */
    private var rowsBeforeCollapse: List<DetailRow>? = null

    val uiState: StateFlow<ListDetailUiState> = combine(
        repository.observeList(listId),
        repository.observeCategories(listId),
        repository.observeItems(listId),
    ) { list: ListEntity?, categories: List<CategoryEntity>, items: List<ItemEntity> ->
        if (list == null || list.deleted) {
            ListDetailUiState.NotFound
        } else {
            ListDetailUiState.Content(list, buildRows(categories, items))
        }
    }.combine(draggedRows) { state, dragged ->
        if (dragged != null && state is ListDetailUiState.Content) {
            ListDetailUiState.Content(state.list, dragged, state.isCategoryDragging)
        } else {
            state
        }
    }.combine(draggedCategoryId) { state, categoryId ->
        if (state is ListDetailUiState.Content) state.copy(isCategoryDragging = categoryId != null) else state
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

    // --- перетаскивание ---------------------------------------------------

    fun startItemDrag(itemId: String) {
        draggedItemId = itemId
        draggedCategoryId.value = null
    }

    /**
     * Категория тащится «аккордеоном»: группы сворачиваются до заголовков.
     * «Без категории» при этом выносится из списка в неподвижную шапку — так
     * категория физически упирается в неё, и её не приходится откатывать.
     */
    /**
     * Категория тащится «аккордеоном»: группы сворачиваются до заголовков.
     * «Без категории» в этот список не попадает вовсе: она не перетаскивается и
     * служит границей. Без неё первая категория просто упирается в верх списка —
     * без запретов и откатов, которые библиотека воспринимает как рывок.
     */
    fun startCategoryDrag(categoryId: String) {
        draggedCategoryId.value = categoryId
        draggedItemId = null

        val rows = currentRows()
        rowsBeforeCollapse = rows
        draggedRows.value = rows
            .filterIsInstance<DetailRow.Header>()
            .filter { it.category != null }
    }

    fun moveRow(from: Int, to: Int) {
        if (draggedCategoryId.value != null) {
            // «Без категории» нарисована отдельной строкой и в draggedRows её нет:
            // индексы библиотеки сдвинуты на единицу, убираем этот сдвиг.
            moveHeaderRow(from - PINNED_ROWS, to - PINNED_ROWS)
        } else {
            moveItemRow(from, to)
        }
    }

    fun finishDrag() {
        val itemId = draggedItemId
        val categoryId = draggedCategoryId.value
        val snapshot = rowsBeforeCollapse

        draggedItemId = null
        rowsBeforeCollapse = null

        viewModelScope.launch {
            when {
                itemId != null -> {
                    draggedRows.value?.let { persistItemMove(it, itemId) }
                }

                categoryId != null -> {
                    val headers = draggedRows.value?.filterIsInstance<DetailRow.Header>().orEmpty()
                    val orderedIds = headers.mapNotNull { it.category?.id }
                    if (snapshot != null && orderedIds.isNotEmpty()) {
                        // Разворачиваем обратно сразу, не дожидаясь ответа базы.
                        draggedRows.value = expandBlocks(snapshot, headers)
                        repository.renumberCategories(orderedIds)

                        // Держим новый порядок, пока база его не подтвердит: иначе экран
                        // на кадр показывает старый, и это выглядит как мерцание.
                        withTimeoutOrNull(1_000.milliseconds) {
                            repository.observeCategories(listId).first { categories ->
                                categories.map { it.id } == orderedIds
                            }
                        }
                    }
                }
            }
            // Снимаем флаг и локальный порядок вместе: иначе на кадр экран успевает
            // показать свёрнутый список уже без прижатой строки.
            draggedCategoryId.value = null
            draggedRows.value = null
        }
    }

    private fun currentRows(): List<DetailRow> =
        draggedRows.value ?: (uiState.value as? ListDetailUiState.Content)?.rows.orEmpty()

    private fun moveItemRow(from: Int, to: Int) {
        val rows = currentRows().toMutableList()
        if (from !in rows.indices || to !in rows.indices || from == to) return
        if (rows[from] !is DetailRow.Item) return

        // Пункт не может оказаться выше первого заголовка: он обязан лежать в группе.
        val firstHeader = rows.indexOfFirst { it is DetailRow.Header }
        val minIndex = if (firstHeader == -1) 0 else firstHeader + 1
        val target = to.coerceIn(minIndex, rows.lastIndex)
        if (target == from) return

        rows.add(target, rows.removeAt(from))
        draggedRows.value = rows
    }

    /**
     * Во время сворачивания в списке только заголовки настоящих категорий,
     * поэтому двигается ровно одна строка и ничем ограничивать её не нужно.
     */
    private fun moveHeaderRow(from: Int, to: Int) {
        val rows = draggedRows.value?.toMutableList() ?: return
        if (from !in rows.indices || to !in rows.indices || from == to) return

        rows.add(to, rows.removeAt(from))
        draggedRows.value = rows
    }
    /**
     * Собирает полный список обратно: «Без категории» остаётся шапкой (её не таскали),
     * остальные блоки идут в новом порядке заголовков.
     */
    private fun expandBlocks(
        snapshot: List<DetailRow>,
        headers: List<DetailRow.Header>,
    ): List<DetailRow> {
        val blocks = buildBlocks(snapshot)
        val uncategorized = blocks.firstOrNull { (it.firstOrNull() as? DetailRow.Header)?.category == null }
            .orEmpty()
        val byCategory = blocks
            .filter { (it.firstOrNull() as? DetailRow.Header)?.category != null }
            .associateBy { ((it.first() as DetailRow.Header).category)!!.id }

        return uncategorized + headers.flatMap { header ->
            header.category?.let { byCategory[it.id] }.orEmpty()
        }
    }

    private fun buildBlocks(rows: List<DetailRow>): List<List<DetailRow>> {
        val blocks = mutableListOf<MutableList<DetailRow>>()
        rows.forEach { row ->
            if (row is DetailRow.Header) {
                blocks.add(mutableListOf(row))
            } else if (blocks.isEmpty()) {
                blocks.add(mutableListOf(row))
            } else {
                blocks.last().add(row)
            }
        }
        return blocks
    }

    /** Целевая группа — ближайший заголовок выше; в ней же пересчитываются позиции. */
    private suspend fun persistItemMove(rows: List<DetailRow>, itemId: String) {
        val index = rows.indexOfFirst { it is DetailRow.Item && it.item.id == itemId }
        if (index == -1) return

        val headerIndex = (index downTo 0).firstOrNull { rows[it] is DetailRow.Header } ?: -1
        val categoryId = (rows.getOrNull(headerIndex) as? DetailRow.Header)?.category?.id

        val start = headerIndex + 1
        var end = rows.size
        for (i in index + 1 until rows.size) {
            if (rows[i] is DetailRow.Header) {
                end = i
                break
            }
        }

        val ordered = (start until end).mapNotNull { (rows[it] as? DetailRow.Item)?.item?.id }
        if (ordered.isEmpty()) return

        repository.moveItem(itemId, categoryId, ordered)
    }

    /**
     * Заголовок «Без категории» показывается всегда, когда категории есть:
     * иначе в него нельзя было бы ничего перетащить.
     */
    private fun buildRows(
        categories: List<CategoryEntity>,
        items: List<ItemEntity>,
    ): List<DetailRow> {
        if (categories.isEmpty()) {
            return items.map { DetailRow.Item(it) }
        }

        val knownIds = categories.mapTo(HashSet()) { it.id }
        val uncategorized = items.filter { item -> item.categoryId?.let { it in knownIds } != true }

        return buildList {
            add(DetailRow.Header(category = null))
            uncategorized.forEach { add(DetailRow.Item(it)) }
            categories.forEach { category ->
                add(DetailRow.Header(category))
                items.filter { it.categoryId == category.id }.forEach { add(DetailRow.Item(it)) }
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
