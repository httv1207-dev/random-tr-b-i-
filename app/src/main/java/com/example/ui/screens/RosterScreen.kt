package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.PickStatus
import com.example.data.local.StudentEntry
import com.example.ui.components.AiSparkleBadge
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.AppTheme
import com.example.ui.viewmodel.RosterViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RosterScreen(
    viewModel: RosterViewModel,
    modifier: Modifier = Modifier
) {
    val students by viewModel.students.collectAsStateWithLifecycle()
    val pickState by viewModel.pickState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var showAddDialog by remember { mutableStateOf(false) }
    var bulkInput by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val sheetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.scanRosterFromPhotoUri(context, uri)
        }
    }

    val eligibleCount = remember(students) {
        students.count { !it.isCalled && !it.isAbsent }
    }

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
                            text = "Danh sách lớp",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = if (students.isEmpty()) {
                                "Nhập tên hoặc để AI quét sổ điểm danh"
                            } else {
                                "Còn $eligibleCount / ${students.size} bạn chưa gọi"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (students.isNotEmpty()) {
                        IconButton(
                            onClick = { viewModel.resetRound() },
                            modifier = Modifier.testTag("reset_round_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Đặt lại lượt gọi",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Hero AI Roster Scan Banner
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable(enabled = !pickState.isScanningSheet) {
                            sheetPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("scan_roster_banner_card")
                ) {
                    Box(modifier = Modifier.height(142.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_roster_scan_banner),
                            contentDescription = "Quét ảnh sổ điểm danh bằng AI",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xE80A3B2D),
                                            Color(0x990A3B2D),
                                            Color(0x330A3B2D)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            AiSparkleBadge(
                                text = "AI OCR Sổ điểm danh",
                                containerColor = AppTheme.extended.spotlight,
                                contentColor = Color(0xFF2B1A00)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (pickState.isScanningSheet) {
                                        "AI đang đọc tên học sinh..."
                                    } else {
                                        "Quét danh sách từ ảnh"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (pickState.isScanningSheet) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            strokeWidth = 2.dp,
                                            color = AppTheme.extended.spotlight
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.DocumentScanner,
                                            contentDescription = null,
                                            tint = AppTheme.extended.spotlight,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "Chạm để chọn ảnh vở ghi hoặc bảng tên",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Roulette Spinner Card
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    border = if (pickState.winner != null) {
                        BorderStroke(2.dp, AppTheme.extended.spotlight)
                    } else {
                        null
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val displayName = when {
                            pickState.isSpinning -> pickState.tickerName ?: "..."
                            pickState.winner != null -> pickState.winner?.name.orEmpty()
                            else -> "Sẵn sàng quay số"
                        }

                        Text(
                            text = when {
                                pickState.isSpinning -> "ĐANG CHỌN NGẪU NHIÊN..."
                                pickState.winner != null -> "NGƯỜI ĐƯỢC CHỌN!"
                                else -> "Môn đang chọn: ${pickState.subject}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pickState.winner != null || pickState.isSpinning) {
                                AppTheme.extended.onSpotlightContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (pickState.winner != null) {
                                AppTheme.extended.spotlightContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = displayName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (pickState.winner != null) {
                                    AppTheme.extended.onSpotlightContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }

                        // Optional AI callout & warm-up question for picked student
                        AnimatedVisibility(visible = pickState.aiCallout != null || pickState.isLoadingAiNote) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (pickState.isLoadingAiNote) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "AI đang soạn lời gọi & câu hỏi...",
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    } else {
                                        pickState.aiCallout?.let {
                                            Text(
                                                text = "“$it”",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                        pickState.aiQuestion?.let {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Lightbulb,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = it,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Quick grade chips after picking
                        AnimatedVisibility(visible = pickState.winner != null && !pickState.isSpinning) {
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
                                        selected = pickState.lastStatus == status,
                                        onClick = { viewModel.updateWinnerStatus(status) },
                                        label = { Text(status.labelVi) },
                                        leadingIcon = {
                                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (pickState.winner != null && !pickState.isSpinning && pickState.aiCallout == null) {
                                OutlinedButton(
                                    onClick = { viewModel.requestAiCalloutForWinner() },
                                    enabled = !pickState.isLoadingAiNote,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .height(50.dp)
                                        .testTag("ask_ai_question_button"),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Câu hỏi AI")
                                }
                            }

                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.spinRandomStudent()
                                },
                                enabled = !pickState.isSpinning,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("spin_roster_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Casino,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (pickState.winner != null) "Quay bạn tiếp" else "Quay ngẫu nhiên"
                                )
                            }
                        }
                    }
                }
            }

            // Feedback / Error banner
            val statusMessage = pickState.errorMessage ?: pickState.feedbackMessage
            if (statusMessage != null) {
                item {
                    val isError = pickState.errorMessage != null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isError) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isError) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.clearMessages() }) {
                                Text("Đóng")
                            }
                        }
                    }
                }
            }

            // Roster actions header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Thành viên (${students.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (students.isNotEmpty()) {
                            TextButton(
                                onClick = { showClearDialog = true },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.tertiary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("clear_roster_button")
                            ) {
                                Text("Xóa hết")
                            }
                        }
                        Button(
                            onClick = {
                                bulkInput = ""
                                showAddDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("add_student_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Thêm tên")
                        }
                    }
                }
            }

            // Student list or Empty State
            if (students.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "Chưa có tên học sinh nào",
                        subtitle = "Nhấn “Quét danh sách từ ảnh” phía trên để AI đọc hộ từ sổ điểm danh, hoặc thêm thủ công nhanh chóng.",
                        actionLabel = "Thêm danh sách ngay",
                        onAction = {
                            bulkInput = ""
                            showAddDialog = true
                        }
                    )
                }
            } else {
                items(students, key = { it.id }) { student ->
                    StudentRowCard(
                        student = student,
                        onToggleCalled = { viewModel.toggleCalled(student) },
                        onToggleAbsent = { viewModel.toggleAbsent(student) },
                        onDelete = { viewModel.deleteStudent(student) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            icon = {
                Icon(Icons.Rounded.GroupAdd, contentDescription = null)
            },
            title = {
                Text("Thêm học sinh", style = MaterialTheme.typography.titleLarge)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Nhập 1 tên hoặc dán nhiều tên (cách nhau bởi dấu xuống dòng hoặc dấu phẩy).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = bulkInput,
                        onValueChange = { bulkInput = it },
                        placeholder = { Text("Nguyễn Minh Anh\nTrần Gia Bảo\nLê Thảo Vy") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bulk_students_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addBulkStudents(bulkInput)
                        showAddDialog = false
                    },
                    enabled = bulkInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_add_students_button")
                ) {
                    Text("Thêm")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Hủy")
                }
            }
        )
    }

    if (showClearDialog) {
        ConfirmActionDialog(
            title = "Xóa toàn bộ danh sách?",
            message = "Tất cả ${students.size} học sinh trong danh sách cục bộ sẽ bị xóa.",
            confirmText = "Xóa hết",
            isDestructive = true,
            onConfirm = {
                viewModel.clearAllStudents()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }
}

@Composable
private fun StudentRowCard(
    student: StudentEntry,
    onToggleCalled: () -> Unit,
    onToggleAbsent: () -> Unit,
    onDelete: () -> Unit
) {
    val avatarInitial = student.name.trim().split(" ").lastOrNull()?.firstOrNull()?.uppercase() ?: "?"
    val bgColor = when {
        student.isAbsent -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        student.isCalled -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = bgColor,
        tonalElevation = if (student.isCalled || student.isAbsent) 0.dp else 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            student.isAbsent -> AppTheme.extended.absentSlateContainer
                            student.isCalled -> AppTheme.extended.passGreenContainer
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = avatarInitial,
                    style = MaterialTheme.typography.titleSmall,
                    color = when {
                        student.isAbsent -> AppTheme.extended.absentSlate
                        student.isCalled -> AppTheme.extended.passGreen
                        else -> MaterialTheme.colorScheme.primary
                    }
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (student.isAbsent) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textDecoration = if (student.isAbsent) TextDecoration.LineThrough else null,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        student.isAbsent -> "Vắng mặt hôm nay"
                        student.isCalled -> "Đã được gọi trong lượt này"
                        else -> "Chờ gọi"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onToggleCalled) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Đánh dấu đã gọi",
                    tint = if (student.isCalled) {
                        AppTheme.extended.passGreen
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(onClick = onToggleAbsent) {
                Icon(
                    imageVector = Icons.Rounded.PersonOff,
                    contentDescription = "Đánh dấu vắng mặt",
                    tint = if (student.isAbsent) {
                        AppTheme.extended.absentSlate
                    } else {
                        MaterialTheme.colorScheme.outline
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Xóa học sinh",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
