package com.wordflow.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wordflow.data.Word
import com.wordflow.ui.theme.AccentOrange
import com.wordflow.ui.theme.ExpandedBg
import com.wordflow.ui.theme.DisabledButton

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun WordPoolScreen(
    viewModel: WordViewModel,
    onAvatarClick: () -> Unit,
    onExport: (List<Word>) -> Unit,
    onSpeak: (String) -> Unit
) {
    val wordsByTime by viewModel.wordsByTime.collectAsState()
    val wordsByAlpha by viewModel.wordsByAlpha.collectAsState()
    val sortMode by viewModel.sortMode.collectAsState()
    val wordCount by viewModel.wordCount.collectAsState()

    val words = when (sortMode) {
        SortMode.TIME -> wordsByTime
        SortMode.ALPHA -> wordsByAlpha
    }

    var expandedWordId by remember { mutableStateOf<Long?>(null) }
    var showAllDefinitions by remember { mutableStateOf(false) }
    var isSearching by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isMultiSelect by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf(setOf<Long>()) }
    var deleteConfirmIds by remember { mutableStateOf<List<Long>?>(null) }

    val filteredWords = if (searchQuery.isBlank()) words
    else words.filter { it.word.contains(searchQuery, ignoreCase = true) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {

        // 顶部栏
        if (isMultiSelect) {
            MultiSelectTopBar(
                selectedCount = selectedIds.size,
                onSelectAll = { selectedIds = words.map { it.id }.toSet() },
                onCancel = {
                    isMultiSelect = false
                    selectedIds = emptySet()
                }
            )
        } else if (isSearching) {
            SearchTopBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                onCancel = {
                    isSearching = false
                    searchQuery = ""
                }
            )
        } else {
            MainTopBar(
                onAvatarClick = onAvatarClick,
                onSearchClick = { isSearching = true },
                showAllDefinitions = showAllDefinitions,
                onToggleDefinitions = { showAllDefinitions = !showAllDefinitions }
            )
        }

        // 词数统计
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .background(AccentOrange, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$wordCount 词",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // 词列表
        if (filteredWords.isEmpty()) {
            EmptyState()
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f)
            ) {
                items(filteredWords, key = { it.id }) { word ->
                    val isExpanded = showAllDefinitions || expandedWordId == word.id

                    if (isMultiSelect) {
                        MultiSelectWordItem(
                            word = word,
                            isSelected = word.id in selectedIds,
                            onToggle = {
                                selectedIds = if (word.id in selectedIds) {
                                    selectedIds - word.id
                                } else {
                                    selectedIds + word.id
                                }
                            }
                        )
                    } else {
                        WordItem(
                            word = word,
                            isExpanded = isExpanded,
                            onClick = {
                                expandedWordId = if (expandedWordId == word.id) null else word.id
                            },
                            onLongClick = {
                                isMultiSelect = true
                                selectedIds = setOf(word.id)
                            },
                            onDelete = { deleteConfirmIds = listOf(word.id) },
                            onSpeak = { onSpeak(word.word) }
                        )
                    }

                    Divider(
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }
        }

        // 底部导出按钮
        if (isMultiSelect) {
            MultiSelectBottomBar(
                hasSelection = selectedIds.isNotEmpty(),
                onDelete = { deleteConfirmIds = selectedIds.toList() },
                onExport = {
                    val selected = words.filter { it.id in selectedIds }
                    onExport(selected)
                    isMultiSelect = false
                    selectedIds = emptySet()
                }
            )
        } else {
            ExportButton(
                enabled = words.isNotEmpty(),
                onClick = {
                    // 直接导出全部
                    onExport(words)
                },
                onLongClick = {
                    // 长按进入多选模式
                    isMultiSelect = true
                    selectedIds = emptySet()
                }
            )
        }
    }

    // 删除确认对话框
    deleteConfirmIds?.let { ids ->
        DeleteConfirmDialog(
            count = ids.size,
            onConfirm = {
                viewModel.deleteWords(ids)
                selectedIds = selectedIds - ids.toSet()
                if (selectedIds.isEmpty()) isMultiSelect = false
                deleteConfirmIds = null
            },
            onDismiss = { deleteConfirmIds = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainTopBar(
    onAvatarClick: () -> Unit,
    onSearchClick: () -> Unit,
    showAllDefinitions: Boolean,
    onToggleDefinitions: () -> Unit
) {
    TopAppBar(
        title = {
            Text(
                text = "WordFlow",
                style = MaterialTheme.typography.titleLarge
            )
        },
        navigationIcon = {
            IconButton(onClick = onAvatarClick) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.outline),
                    contentAlignment = Alignment.Center
                ) {
                    Text("W", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                }
            }
        },
        actions = {
            IconButton(onClick = onSearchClick) {
                Icon(Icons.Outlined.Search, contentDescription = "搜索")
            }
            IconButton(onClick = onToggleDefinitions) {
                Icon(
                    if (showAllDefinitions) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = "显示/隐藏释义"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onCancel: () -> Unit
) {
    TopAppBar(
        title = {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("搜索单词") },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier.fillMaxWidth()
            )
        },
        actions = {
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MultiSelectTopBar(
    selectedCount: Int,
    onSelectAll: () -> Unit,
    onCancel: () -> Unit
) {
    TopAppBar(
        title = { Text("已选 $selectedCount 个") },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Outlined.SelectAll, contentDescription = "全选")
            }
            TextButton(onClick = onCancel) {
                Text("取消")
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordItem(
    word: Word,
    isExpanded: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDelete: () -> Unit,
    onSpeak: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isExpanded) ExpandedBg else Color.Transparent)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        if (isExpanded) {
            // 展开状态
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = word.word,
                        style = MaterialTheme.typography.bodyLarge,
                        color = AccentOrange,
                        fontWeight = FontWeight.Bold
                    )
                    if (word.phonetic.isNotBlank()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "/${word.phonetic}/",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
                Row {
                    IconButton(onClick = onSpeak, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.VolumeUp,
                            contentDescription = "发音",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = "删除",
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
            if (word.definition.isNotBlank()) {
                Text(
                    text = word.definition,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        } else {
            // 收起状态
            Text(
                text = word.word,
                style = MaterialTheme.typography.bodyLarge,
                color = if (word.exported) {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                } else {
                    MaterialTheme.colorScheme.onBackground
                }
            )
        }
    }
}

@Composable
private fun MultiSelectWordItem(
    word: Word,
    isSelected: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = isSelected, onCheckedChange = { onToggle() })
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = word.word,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "在其他APP中选中英文单词\n即可存入词池",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExportButton(
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {}
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick
                ),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = DisabledButton
            )
        ) {
            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("导出", style = MaterialTheme.typography.labelLarge)
            Text(
                text = "  长按选词",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun MultiSelectBottomBar(
    hasSelection: Boolean,
    onDelete: () -> Unit,
    onExport: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onDelete,
            enabled = hasSelection,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                disabledContainerColor = DisabledButton
            )
        ) {
            Icon(Icons.Outlined.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("删除", style = MaterialTheme.typography.labelLarge)
        }
        Button(
            onClick = onExport,
            enabled = hasSelection,
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                disabledContainerColor = DisabledButton
            )
        ) {
            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("导出", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun DeleteConfirmDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("确认移除") },
        text = {
            Text(
                if (count == 1) "确定移除该词？"
                else "确定移除已选的 $count 个词？"
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("移除", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
