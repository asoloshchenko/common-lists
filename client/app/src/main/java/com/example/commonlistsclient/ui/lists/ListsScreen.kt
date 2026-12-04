package com.example.commonlistsclient.ui.lists

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

/** Скругление карточки списка. */
private val CardCorner = 20.dp

/** Отступ пункта внутри категории; у пунктов без категорий отступа нет. */
private val ItemIndent = 10.dp

/** Отступ между карточками и от краёв экрана. */
private val GridSpacing = 12.dp

/** Сколько миллисекунд после перетаскивания игнорировать касание. */
private const val TAP_SUPPRESS_MS = 400L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListsScreen(
    onOpenList: (String) -> Unit,
    viewModel: ListsViewModel = viewModel(factory = ListsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val content = state as? ListsUiState.Content

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    var selectedId by rememberSaveable { mutableStateOf("") }
    var pendingDeleteId by rememberSaveable { mutableStateOf("") }

    /** После перетаскивания палец отпускается «в пустоту» — этот тап не должен открывать список. */
    var suppressTapUntil by remember { mutableStateOf(0L) }

    val pendingDelete = content?.cards?.firstOrNull { it.list.id == pendingDeleteId }

    val gridState = rememberLazyGridState()
    val reorderState = rememberReorderableLazyGridState(gridState) { from, to ->
        viewModel.moveCard(from.index, to.index)
    }
    val haptics = LocalHapticFeedback.current

    /** Тап по пустому месту сетки снимает выделение: карточки перехватывают касание сами. */
    val emptySpaceClicks = remember { MutableInteractionSource() }
    val clearSelectionModifier = if (selectedId.isNotEmpty()) {
        Modifier.clickable(
            interactionSource = emptySpaceClicks,
            indication = null,
        ) { selectedId = "" }
    } else {
        Modifier
    }

    BackHandler(enabled = selectedId.isNotEmpty()) { selectedId = "" }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Мои списки") },
                navigationIcon = {
                    if (selectedId.isNotEmpty()) {
                        IconButton(onClick = { selectedId = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Снять выделение")
                        }
                    }
                },
                actions = {
                    if (selectedId.isNotEmpty()) {
                        IconButton(onClick = { pendingDeleteId = selectedId }) {
                            Icon(Icons.Default.Delete, contentDescription = "Удалить список")
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (selectedId.isEmpty()) {
                FloatingActionButton(onClick = { showCreateDialog = true }) {
                    Text("+", style = MaterialTheme.typography.headlineSmall)
                }
            }
        },
    ) { innerPadding ->
        when (val current = state) {
            ListsUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }

            ListsUiState.Empty -> Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Списков пока нет", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Нажми «+», чтобы создать первый",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp, start = 32.dp, end = 32.dp),
                    )
                }
            }

            is ListsUiState.Content -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(clearSelectionModifier),
            ) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(GridSpacing),
                    horizontalArrangement = Arrangement.spacedBy(GridSpacing),
                    verticalArrangement = Arrangement.spacedBy(GridSpacing),
                ) {
                    items(current.cards, key = { it.list.id }) { card ->
                        ReorderableItem(
                            state = reorderState,
                            key = card.list.id,
                        ) { isDragging ->
                            ListCardItem(
                                card = card,
                                isDragging = isDragging,
                                isSelected = card.list.id == selectedId,
                                onClick = {
                                    when {
                                        // палец только что отпустил перетаскивание
                                        System.currentTimeMillis() < suppressTapUntil -> Unit
                                        // касание по карточке при активном выделении его снимает
                                        selectedId.isNotEmpty() -> selectedId = ""
                                        else -> onOpenList(card.list.id)
                                    }
                                },
                                modifier = Modifier.longPressDraggableHandle(
                                    onDragStarted = {
                                        suppressTapUntil = System.currentTimeMillis() + TAP_SUPPRESS_MS
                                        selectedId = card.list.id
                                        viewModel.startDrag(card.list.id)
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDragStopped = {
                                        suppressTapUntil = System.currentTimeMillis() + TAP_SUPPRESS_MS
                                        viewModel.finishDrag()
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Новый список") },
            text = {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createList(title)
                        showCreateDialog = false
                    },
                    enabled = title.isNotBlank(),
                ) { Text("Создать") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Отмена") }
            },
        )
    }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = "" },
            title = { Text("Удалить список?") },
            text = { Text("«${pendingDelete.list.title}» и все его пункты будут удалены.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteList(pendingDelete.list.id)
                        pendingDeleteId = ""
                        selectedId = ""
                    },
                ) { Text("Удалить") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = "" }) { Text("Отмена") }
            },
        )
    }
}

@Composable
private fun ListCardItem(
    card: ListCard,
    isDragging: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .then(modifier)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(CardCorner),
        elevation = CardDefaults.cardElevation(
            defaultElevation = if (isDragging || isSelected) 8.dp else 0.dp,
        ),
        border = if (isSelected || isDragging) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Text(
                text = card.list.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))

            if (card.preview.isEmpty()) {
                Text(
                    text = "Пусто",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                card.preview.forEach { line -> PreviewRow(line) }
            }
        }
    }
}

/**
 * Одна строка превью. Заголовок группы и пункт различаются тремя вещами —
 * текстом, стилем и цветом; условие называется один раз, а не по разу на каждую.
 */
@Composable
private fun PreviewRow(line: PreviewLine) {
    val header = line.isHeader

    Text(
        text = if (header) line.text else "• ${line.text}",
        modifier = Modifier.padding(start = if (line.indent) ItemIndent else 0.dp),
        style = if (header) MaterialTheme.typography.labelSmall else MaterialTheme.typography.bodySmall,
        color = if (header) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}
