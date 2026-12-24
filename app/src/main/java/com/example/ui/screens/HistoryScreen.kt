package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.PickMode
import com.example.data.local.PickRecord
import com.example.data.local.PickStatus
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AppTheme
import com.example.ui.viewmodel.HistoryViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel,
    onJumpToCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showClearDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 700.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Lịch sử gọi bài",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Lưu cục bộ trên thiết bị của bạn",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.totalCount > 0) {
                        IconButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = "Xóa tất cả lịch sử",
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }

            // Summary Bento Stats Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCard(
                        label = "Tổng lượt gọi",
                        value = state.totalCount.toString(),
                        accentBg = MaterialTheme.colorScheme.primaryContainer,
                        accentFg = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Đạt",
                        value = state.passedCount.toString(),
                        accentBg = AppTheme.extended.passGreenContainer,
                        accentFg = AppTheme.extended.passGreen,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        label = "Chọn AI",
                        value = state.aiScanCount.toString(),
                        accentBg = AppTheme.extended.spotlightContainer,
                        accentFg = AppTheme.extended.onSpotlightContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Filter Chips
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.selectedFilter == null,
                        onClick = { viewModel.setFilter(null) },
                        label = { Text("Tất cả (${state.totalCount})") }
                    )
                    PickStatus.entries.forEach { status ->
                        FilterChip(
                            selected = state.selectedFilter == status,
                            onClick = {
                                viewModel.setFilter(
                                    if (state.selectedFilter == status) null else status
                                )
                            },
                            label = { Text(status.labelVi) }
                        )
                    }
                }
            }

            // List or Empty State
            if (state.filteredRecords.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = if (state.totalCount == 0) Icons.Rounded.CameraAlt else Icons.Rounded.History,
                        title = if (state.totalCount == 0) {
                            "Chưa có lượt gọi bài nào"
                        } else {
                            "Không có bản ghi khớp bộ lọc"
                        },
                        subtitle = if (state.totalCount == 0) {
                            "Hãy thử chụp lớp học hoặc quay danh sách ngẫu nhiên để lưu lại kết quả trả bài tại đây."
                        } else {
                            "Hãy chuyển sang bộ lọc khác để xem toàn bộ lịch sử."
                        },
                        actionLabel = if (state.totalCount == 0) "Mở Camera AI" else null,
                        onAction = if (state.totalCount == 0) onJumpToCamera else null
                    )
                }
            } else {
                items(state.filteredRecords, key = { it.id }) { record ->
                    HistoryRecordCard(
                        record = record,
                        onStatusChange = { newStatus ->
                            viewModel.updateStatus(record.id, newStatus)
                        },
                        onDelete = { viewModel.deleteRecord(record.id) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showClearDialog) {
        ConfirmActionDialog(
            title = "Xóa toàn bộ lịch sử?",
            message = "Tất cả ${state.totalCount} bản ghi gọi bài sẽ bị xóa khỏi thiết bị này.",
            confirmText = "Xóa tất cả",
            isDestructive = true,
            onConfirm = {
                viewModel.clearAll()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun MetricCard(
    label: String,
    value: String,
    accentBg: Color,
    accentFg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = accentBg
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = accentFg
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = accentFg.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryRecordCard(
    record: PickRecord,
    onStatusChange: (PickStatus) -> Unit,
    onDelete: () -> Unit
) {
    val currentStatus = PickStatus.fromDb(record.status)
    val mode = PickMode.fromDb(record.mode)
    val formattedTime = remember(record.timestamp) {
        SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault()).format(Date(record.timestamp))
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = record.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (mode != PickMode.ROSTER) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "Chọn bằng AI",
                                tint = AppTheme.extended.spotlight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (record.positionHint.isNotBlank()) {
                        Text(
                            text = record.positionHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                StatusBadge(status = currentStatus)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${record.subject} • ${mode.shortLabel} • $formattedTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa bản ghi",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(PickStatus.PASSED, Icons.Rounded.CheckCircle, AppTheme.extended.passGreenContainer to AppTheme.extended.passGreen),
                    Triple(PickStatus.REVIEW, Icons.Rounded.Refresh, AppTheme.extended.reviewAmberContainer to AppTheme.extended.reviewAmber),
                    Triple(PickStatus.ABSENT, Icons.Rounded.PersonOff, AppTheme.extended.absentSlateContainer to AppTheme.extended.absentSlate)
                ).forEach { (status, icon, colors) ->
                    FilterChip(
                        selected = currentStatus == status,
                        onClick = { onStatusChange(status) },
                        label = { Text(status.labelVi) },
                        leadingIcon = {
                            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colors.first,
                            selectedLabelColor = colors.second,
                            selectedLeadingIconColor = colors.second
                        )
                    )
                }
            }
        }
    }
}
