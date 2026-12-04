package com.example.commonlistsclient.ui.listdetail

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.commonlistsclient.data.local.CategoryEntity
import com.example.commonlistsclient.data.local.ItemEntity
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListDetailScreen(
    listId: String,
    onBack: () -> Unit,
    viewModel: ListDetailViewModel = viewModel(factory = ListDetailViewModel.factory(listId)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val content = state as? ListDetailUiState.Content
    val categories = content?.rows?.mapNotNull { (it as? DetailRow.Header)?.category }.orEmpty()

    var showItemDialog by rememberSaveable { mutableStateOf(false) }
    var showCategoryDialog by rememberSaveable { mutableStateOf(false) }
    var suppressTapUntil by remember { mutableStateOf(0L) }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        viewModel.moveRow(from.index, to.index)
    }
    val haptics = LocalHapticFeedback.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (val current = state) {
                            ListDetailUiState.Loading -> "Список"
                            ListDetailUiState.NotFound -> "Список не найден"
                            is ListDetailUiState.Content -> current.list.title
                        },
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Назад",
                        )
                    }
                },
                actions = {
                    if (content != null) {
                        TextButton(onClick = { showCategoryDialog = true }) {
                            Text("Категория")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (content != null) {
                FloatingActionButton(onClick = { showItemDialog = true }) {
                    Text("+", style = MaterialTheme.typography.headlineSmall)
                }
            }
        },
    ) { innerPadding ->
        when (val current = state) {
            ListDetailUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            ListDetailUiState.NotFound -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Список не найден", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Возможно, его удалили на другом устройстве.",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            is ListDetailUiState.Content -> {
                if (current.rows.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(innerPadding),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Пунктов пока нет", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Нажми «+», чтобы добавить первый",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 8.dp, start = 32.dp, end = 32.dp),
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().padding(innerPadding),
                        contentPadding = PaddingValues(bottom = 88.dp),
                    ) {
                        // «Без категории» видна, но для библиотеки её не существует:
                        // это обычный item, а не ReorderableItem, поэтому она не участвует
                        // в перестановке и служит верхней границей.
                        if (current.isCategoryDragging) {
                            item(key = "pinned-uncategorized") {
                                GroupHeaderRow(
                                    title = "Без категории",
                                    canDrag = false,
                                    dragModifier = Modifier,
                                    onDelete = null,
                                )
                            }
                        }

                        items(current.rows, key = { it.key }) { row ->
                            ReorderableItem(state = reorderState, key = row.key) {
                                when (row) {
                                    is DetailRow.Header -> GroupHeaderRow(
                                        title = row.category?.title ?: "Без категории",
                                        canDrag = row.category != null,
                                        dragModifier = Modifier.longPressDraggableHandle(
                                            onDragStarted = {
                                                val categoryId = row.category?.id
                                                if (categoryId != null) {
                                                    suppressTapUntil =
                                                        System.currentTimeMillis() + TAP_SUPPRESS_MS
                                                    viewModel.startCategoryDrag(categoryId)
                                                    haptics.performHapticFeedback(
                                                        HapticFeedbackType.LongPress,
                                                    )
                                                }
                                            },
                                            onDragStopped = { viewModel.finishDrag() },
                                        ),
                                        onDelete = row.category?.let { category ->
                                            { viewModel.deleteCategory(category.id) }
                                        },
                                    )

                                    is DetailRow.Item -> ItemRow(
                                        item = row.item,
                                        dragModifier = Modifier.longPressDraggableHandle(
                                            onDragStarted = {
                                                suppressTapUntil =
                                                    System.currentTimeMillis() + TAP_SUPPRESS_MS
                                                viewModel.startItemDrag(row.item.id)
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.LongPress,
                                                )
                                            },
                                            onDragStopped = { viewModel.finishDrag() },
                                        ),
                                        onToggle = { checked ->
                                            if (System.currentTimeMillis() >= suppressTapUntil) {
                                                viewModel.toggleItem(row.item.id, checked)
                                            }
                                        },
                                        onDelete = { viewModel.deleteItem(row.item.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showItemDialog && content != null) {
        AddItemDialog(
            categories = categories,
            onDismiss = { showItemDialog = false },
            onConfirm = { text, categoryId ->
                viewModel.addItem(text, categoryId)
                showItemDialog = false
            },
        )
    }

    if (showCategoryDialog) {
        AddCategoryDialog(
            onDismiss = { showCategoryDialog = false },
            onConfirm = { title ->
                viewModel.addCategory(title)
                showCategoryDialog = false
            },
        )
    }
}

/** Сколько миллисекунд после перетаскивания игнорировать касание. */
private const val TAP_SUPPRESS_MS = 400L

@Composable
private fun GroupHeaderRow(
    title: String,
    canDrag: Boolean,
    dragModifier: Modifier,
    onDelete: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f).then(if (canDrag) dragModifier else Modifier),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
        if (onDelete != null) {
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Удалить категорию «$title»")
            }
        }
    }
}

@Composable
private fun ItemRow(
    item: ItemEntity,
    dragModifier: Modifier,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = item.checked,
            onCheckedChange = onToggle,
        )
        Text(
            text = item.text,
            modifier = Modifier
                .weight(1f)
                .then(dragModifier)
                .padding(vertical = 12.dp),
            style = MaterialTheme.typography.bodyLarge,
            textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            color = if (item.checked) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
        )
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.Delete, contentDescription = "Удалить пункт")
        }
    }
}

@Composable
private fun AddItemDialog(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirm: (text: String, categoryId: String?) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var categoryId by rememberSaveable { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }

    val selectedTitle = categories.firstOrNull { it.id == categoryId }?.title ?: "Без категории"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый пункт") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Что купить или сделать") },
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                Box {
                    TextButton(onClick = { expanded = true }) {
                        Text("Категория: $selectedTitle")
                    }
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Без категории") },
                            onClick = {
                                categoryId = ""
                                expanded = false
                            },
                        )
                        categories.forEach { category ->
                            DropdownMenuItem(
                                text = { Text(category.title) },
                                onClick = {
                                    categoryId = category.id
                                    expanded = false
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(text, categoryId.ifBlank { null }) },
                enabled = text.isNotBlank(),
            ) { Text("Добавить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новая категория") },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Название категории") },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(title) },
                enabled = title.isNotBlank(),
            ) { Text("Создать") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        },
    )
}
