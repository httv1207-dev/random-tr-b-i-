package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.PickMode
import com.example.data.local.PickStatus
import com.example.ui.components.AiSparkleBadge
import com.example.ui.components.SUBJECT_PRESETS
import com.example.ui.components.SpotlightPhotoView
import com.example.ui.theme.AppTheme
import com.example.ui.viewmodel.CameraAiPhase
import com.example.ui.viewmodel.CameraPickerViewModel
import java.io.File

private const val TAG = "CameraPickerScreen"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CameraPickerScreen(
    viewModel: CameraPickerViewModel,
    onJumpToRoster: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashEnabled by remember { mutableStateOf(false) }
    var showSubjectSheet by remember { mutableStateOf(false) }
    var customSubjectInput by remember { mutableStateOf("") }
    var imageCaptureRef by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var isCapturing by remember { mutableStateOf(false) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onPhotoUriSelected(context, uri)
        }
    }

    // Haptics during roulette hop & winner reveal
    LaunchedEffect(uiState.tickCounter) {
        if (uiState.tickCounter > 0 && uiState.phase == CameraAiPhase.Roulette) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    LaunchedEffect(uiState.winPulseCounter) {
        if (uiState.winPulseCounter > 0 && uiState.phase == CameraAiPhase.Result) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    // Handle system back when viewing analysis/result photo
    BackHandler(enabled = uiState.phase != CameraAiPhase.Viewfinder) {
        viewModel.returnToViewfinder()
    }

    val isPhotoActive = uiState.phase != CameraAiPhase.Viewfinder && uiState.capturedBitmap != null

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (hasCameraPermission || isPhotoActive) {
                    AppTheme.extended.viewfinderBg
                } else {
                    MaterialTheme.colorScheme.background
                }
            )
    ) {
        AnimatedContent(
            targetState = when {
                isPhotoActive -> "photo"
                hasCameraPermission -> "camera"
                else -> "onboarding"
            },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "camera_stage"
        ) { stage ->
            when (stage) {
                "onboarding" -> {
                    CameraPermissionOnboarding(
                        subject = uiState.subject,
                        onOpenSubjectSheet = {
                            customSubjectInput = uiState.subject
                            showSubjectSheet = true
                        },
                        onRequestPermission = {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        onPickFromGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onJumpToRoster = onJumpToRoster
                    )
                }

                "camera" -> {
                    Box(modifier = Modifier.fillMaxSize()) {
                        LiveCameraPreview(
                            lensFacing = lensFacing,
                            onCameraReady = { camera, capture ->
                                cameraRef = camera
                                imageCaptureRef = capture
                                if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    camera.cameraControl.enableTorch(flashEnabled)
                                }
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Soft corner viewfinder brackets over live camera
                        ViewfinderBracketsOverlay(
                            color = AppTheme.extended.spotlight.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 26.dp, vertical = 120.dp)
                        )

                        // Subtle dark gradient top & bottom for effortless legibility
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.62f), Color.Transparent)
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.80f))
                                    )
                                )
                        )

                        // Top translucent glass controls
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AppTheme.extended.viewfinderGlass,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        customSubjectInput = uiState.subject
                                        showSubjectSheet = true
                                    }
                                    .testTag("subject_selector_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MenuBook,
                                        contentDescription = "Chọn môn học",
                                        tint = AppTheme.extended.spotlight,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Môn: ${uiState.subject}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    GlassIconButton(
                                        icon = if (flashEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                        contentDescription = "Bật tắt đèn flash",
                                        tint = if (flashEnabled) AppTheme.extended.spotlight else Color.White,
                                        onClick = {
                                            flashEnabled = !flashEnabled
                                            cameraRef?.cameraControl?.enableTorch(flashEnabled)
                                        },
                                        modifier = Modifier.testTag("flash_toggle_button")
                                    )
                                }
                                GlassIconButton(
                                    icon = Icons.Rounded.Cameraswitch,
                                    contentDescription = "Đổi camera trước sau",
                                    onClick = {
                                        flashEnabled = false
                                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                            CameraSelector.LENS_FACING_FRONT
                                        } else {
                                            CameraSelector.LENS_FACING_BACK
                                        }
                                    },
                                    modifier = Modifier.testTag("switch_camera_button")
                                )
                            }
                        }

                        // Bottom camera shutter dock
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            // Mode pill toggle
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AppTheme.extended.viewfinderGlass,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ModeSegmentButton(
                                        label = PickMode.CAMERA_FAIR.shortLabel,
                                        selected = uiState.pickMode == PickMode.CAMERA_FAIR,
                                        onClick = { viewModel.setPickMode(PickMode.CAMERA_FAIR) },
                                        modifier = Modifier.testTag("mode_fair_button")
                                    )
                                    ModeSegmentButton(
                                        label = PickMode.CAMERA_BACK_ROW.shortLabel,
                                        selected = uiState.pickMode == PickMode.CAMERA_BACK_ROW,
                                        onClick = { viewModel.setPickMode(PickMode.CAMERA_BACK_ROW) },
                                        modifier = Modifier.testTag("mode_back_row_button")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                // Photo picker (zero storage permission)
                                GlassIconButton(
                                    icon = Icons.Rounded.PhotoLibrary,
                                    contentDescription = stringResource(R.string.pick_from_gallery),
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("gallery_picker_button")
                                )

                                // Main AI shutter button
                                ShutterAiButton(
                                    isCapturing = isCapturing,
                                    onClick = {
                                        val capture = imageCaptureRef ?: return@ShutterAiButton
                                        if (isCapturing) return@ShutterAiButton
                                        isCapturing = true
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        capturePhotoToCache(
                                            context = context,
                                            imageCapture = capture,
                                            onSaved = { path ->
                                                isCapturing = false
                                                viewModel.onPhotoFileCaptured(path)
                                            },
                                            onError = {
                                                isCapturing = false
                                                Log.e(TAG, "Capture error", it)
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("shutter_ai_button")
                                )

                                // Quick jump to Roster
                                GlassIconButton(
                                    icon = Icons.Rounded.Casino,
                                    contentDescription = "Chuyển sang danh sách lớp",
                                    onClick = onJumpToRoster,
                                    modifier = Modifier.testTag("quick_roster_button")
                                )
                            }

                            Text(
                                text = "Chụp cả lớp hoặc nhóm bàn • AI tự tìm & chọn ngẫu nhiên",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                "photo" -> {
                    val bitmap = uiState.capturedBitmap
                    if (bitmap != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(AppTheme.extended.viewfinderBg)
                        ) {
                            // Top bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { viewModel.returnToViewfinder() },
                                    modifier = Modifier.testTag("back_to_camera_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Chụp ảnh khác",
                                        tint = Color.White
                                    )
                                }

                                if (uiState.detectedStudents.isNotEmpty()) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = AppTheme.extended.viewfinderGlass,
                                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                                    ) {
                                        Text(
                                            text = "Đã thấy ${uiState.detectedStudents.size} bạn • Còn ${uiState.remainingCount}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                        )
                                    }
                                } else {
                                    Text(
                                        text = if (uiState.phase == CameraAiPhase.Analyzing) {
                                            "AI đang quan sát..."
                                        } else {
                                            "Trả Bài AI"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("change_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PhotoLibrary,
                                        contentDescription = "Chọn ảnh khác",
                                        tint = Color.White
                                    )
                                }
                            }

                            // Spotlight photo frame
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(horizontal = 12.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(Color.Black.copy(alpha = 0.35f))
                            ) {
                                SpotlightPhotoView(
                                    bitmap = bitmap,
                                    students = uiState.detectedStudents,
                                    highlightedStudentId = uiState.highlightedStudentId,
                                    calledIds = uiState.calledStudentIds,
                                    isScanningAi = uiState.phase == CameraAiPhase.Analyzing,
                                    isRouletteSpinning = uiState.phase == CameraAiPhase.Roulette,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Floating status pill while analyzing or spinning
                                if (uiState.phase == CameraAiPhase.Analyzing || uiState.phase == CameraAiPhase.Roulette) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = AppTheme.extended.viewfinderGlass,
                                        border = BorderStroke(1.dp, AppTheme.extended.spotlight.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = AppTheme.extended.spotlight
                                            )
                                            Text(
                                                text = if (uiState.phase == CameraAiPhase.Analyzing) {
                                                    "AI đang nhận diện từng bạn trong ảnh..."
                                                } else {
                                                    "Đang quay Spotlight ngẫu nhiên..."
                                                },
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Result / Empty / Error panel
                            AnimatedVisibility(
                                visible = uiState.phase is CameraAiPhase.Result ||
                                    uiState.phase is CameraAiPhase.EmptyDetection ||
                                    uiState.phase is CameraAiPhase.Error,
                                enter = slideInVertically { it / 2 } + fadeIn(),
                                exit = slideOutVertically { it / 2 } + fadeOut()
                            ) {
                                when (val phase = uiState.phase) {
                                    is CameraAiPhase.Result -> {
                                        val winner = uiState.selectedStudent
                                        if (winner != null) {
                                            WinnerSpotlightPanel(
                                                studentLabel = winner.label,
                                                description = winner.description,
                                                rowZone = winner.rowZone,
                                                callout = winner.callout,
                                                question = winner.question,
                                                subject = uiState.subject,
                                                selectedStatus = uiState.lastSavedStatus,
                                                remainingCount = uiState.remainingCount,
                                                totalCount = uiState.detectedStudents.size,
                                                infoBanner = uiState.infoBanner,
                                                onStatusSelected = { viewModel.updateWinnerStatus(it) },
                                                onPickAnother = { viewModel.spinNextFromSamePhoto() },
                                                onRetake = { viewModel.returnToViewfinder() }
                                            )
                                        }
                                    }

                                    is CameraAiPhase.EmptyDetection -> {
                                        CameraMessagePanel(
                                            icon = Icons.Rounded.SearchOff,
                                            title = "Chưa tìm thấy học sinh trong ảnh",
                                            message = phase.summary,
                                            primaryLabel = "Chụp ảnh khác",
                                            onPrimary = { viewModel.returnToViewfinder() },
                                            secondaryLabel = "Chọn từ thư viện",
                                            onSecondary = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            }
                                        )
                                    }

                                    is CameraAiPhase.Error -> {
                                        CameraMessagePanel(
                                            icon = Icons.Rounded.ErrorOutline,
                                            title = "Chưa thể hoàn tất phân tích AI",
                                            message = phase.message,
                                            primaryLabel = "Thử phân tích lại",
                                            onPrimary = { viewModel.retryAnalysis() },
                                            secondaryLabel = "Chụp ảnh mới",
                                            onSecondary = { viewModel.returnToViewfinder() },
                                            isError = true
                                        )
                                    }

                                    else -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSubjectSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSubjectSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "Chọn môn học để AI gợi ý câu hỏi",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SUBJECT_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = uiState.subject == preset,
                            onClick = {
                                viewModel.setSubject(preset)
                                showSubjectSheet = false
                            },
                            label = { Text(preset) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = customSubjectInput,
                    onValueChange = { customSubjectInput = it },
                    label = { Text("Hoặc nhập chủ đề / bài học cụ thể") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_subject_input")
                )
                Button(
                    onClick = {
                        if (customSubjectInput.isNotBlank()) {
                            viewModel.setSubject(customSubjectInput)
                        }
                        showSubjectSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_subject_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Lưu môn học")
                }
            }
        }
    }
}

@Composable
private fun CameraPermissionOnboarding(
    subject: String,
    onOpenSubjectSheet: () -> Unit,
    onRequestPermission: () -> Unit,
    onPickFromGallery: () -> Unit,
    onJumpToRoster: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Trả Bài AI",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Chọn ngẫu nhiên bằng Camera & AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenSubjectSheet)
                            .testTag("onboarding_subject_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = "Chọn môn",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = subject,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_classroom_guide),
                        contentDescription = "Minh họa camera AI chọn ngẫu nhiên học sinh trong lớp",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                AiSparkleBadge(text = "Hỗ trợ Spotlight Camera AI")

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.camera_permission_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.camera_permission_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Button(
                    onClick = onRequestPermission,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("grant_camera_permission_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.camera_permission_cta),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onPickFromGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("onboarding_gallery_button"),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.pick_from_gallery),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                TextButton(
                    onClick = onJumpToRoster,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("onboarding_roster_link")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Hoặc quay ngẫu nhiên theo danh sách tên")
                }
            }
        }
    }
}

@Composable
private fun LiveCameraPreview(
    lensFacing: Int,
    onCameraReady: (Camera, ImageCapture) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lensFacing, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        cameraProviderFuture.addListener({
            try {
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()
                cameraProvider.unbindAll()
                val camera = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    selector,
                    preview,
                    imageCapture
                )
                onCameraReady(camera, imageCapture)
            } catch (e: Exception) {
                Log.e(TAG, "CameraX bind failed", e)
            }
        }, executor)

        onDispose {
            try {
                val provider = cameraProviderFuture.get()
                provider.unbindAll()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun ViewfinderBracketsOverlay(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 3.dp.toPx()
        val len = 30.dp.toPx()
        val w = size.width
        val h = size.height
        // TL
        drawLine(color, Offset(0f, 0f), Offset(len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, 0f), Offset(0f, len), stroke, StrokeCap.Round)
        // TR
        drawLine(color, Offset(w, 0f), Offset(w - len, 0f), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, 0f), Offset(w, len), stroke, StrokeCap.Round)
        // BL
        drawLine(color, Offset(0f, h), Offset(len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(0f, h), Offset(0f, h - len), stroke, StrokeCap.Round)
        // BR
        drawLine(color, Offset(w, h), Offset(w - len, h), stroke, StrokeCap.Round)
        drawLine(color, Offset(w, h), Offset(w, h - len), stroke, StrokeCap.Round)
    }
}

@Composable
private fun GlassIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Color.White
) {
    Surface(
        shape = CircleShape,
        color = AppTheme.extended.viewfinderGlass,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun ModeSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) AppTheme.extended.spotlight else Color.Transparent,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color(0xFF2B1B00) else Color.White.copy(alpha = 0.85f),
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ShutterAiButton(
    isCapturing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gold = AppTheme.extended.spotlight
    Box(
        modifier = modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(width = 4.dp, color = gold, shape = CircleShape)
            .padding(6.dp)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(enabled = !isCapturing, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (isCapturing) {
            CircularProgressIndicator(
                modifier = Modifier.size(26.dp),
                strokeWidth = 3.dp,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = "Chụp ảnh và để AI chọn ngẫu nhiên",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WinnerSpotlightPanel(
    studentLabel: String,
    description: String,
    rowZone: String,
    callout: String,
    question: String,
    subject: String,
    selectedStatus: PickStatus,
    remainingCount: Int,
    totalCount: Int,
    infoBanner: String?,
    onStatusSelected: (PickStatus) -> Unit,
    onPickAnother: () -> Unit,
    onRetake: () -> Unit
) {
    val rowLabel = when (rowZone) {
        "FRONT" -> "Bàn đầu"
        "BACK" -> "Bàn cuối"
        else -> "Giữa lớp"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 310.dp)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!infoBanner.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = infoBanner,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AiSparkleBadge(text = "NGƯỜI ĐƯỢC CHỌN!")
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = rowLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = studentLabel,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (callout.isNotBlank()) {
                Text(
                    text = "“$callout”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (question.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "Gợi ý hỏi nhanh ($subject)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = question,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Quick grading status chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QuickGradeChip(
                    label = "Đạt",
                    icon = Icons.Rounded.CheckCircle,
                    selected = selectedStatus == PickStatus.PASSED,
                    activeBg = AppTheme.extended.passGreenContainer,
                    activeFg = AppTheme.extended.passGreen,
                    onClick = { onStatusSelected(PickStatus.PASSED) }
                )
                QuickGradeChip(
                    label = "Cần ôn",
                    icon = Icons.Rounded.Refresh,
                    selected = selectedStatus == PickStatus.REVIEW,
                    activeBg = AppTheme.extended.reviewAmberContainer,
                    activeFg = AppTheme.extended.reviewAmber,
                    onClick = { onStatusSelected(PickStatus.REVIEW) }
                )
                QuickGradeChip(
                    label = "Vắng",
                    icon = Icons.Rounded.PersonOff,
                    selected = selectedStatus == PickStatus.ABSENT,
                    activeBg = AppTheme.extended.absentSlateContainer,
                    activeFg = AppTheme.extended.absentSlate,
                    onClick = { onStatusSelected(PickStatus.ABSENT) }
                )
            }

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("retake_photo_button"),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CameraAlt,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chụp lại")
                }

                Button(
                    onClick = onPickAnother,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_another_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (remainingCount > 0) {
                            "Gọi tiếp ($remainingCount/$totalCount)"
                        } else {
                            "Quay lại từ đầu"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickGradeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    activeBg: Color,
    activeFg: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = activeBg,
            selectedLabelColor = activeFg,
            selectedLeadingIconColor = activeFg
        )
    )
}

@Composable
private fun CameraMessagePanel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
    isError: Boolean = false
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onSecondary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(secondaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = onPrimary,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private fun capturePhotoToCache(
    context: Context,
    imageCapture: ImageCapture,
    onSaved: (String) -> Unit,
    onError: (ImageCaptureException) -> Unit
) {
    val file = File(context.cacheDir, "classroom_${System.currentTimeMillis()}.jpg")
    val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()
    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onSaved(file.absolutePath)
            }

            override fun onError(exception: ImageCaptureException) {
                onError(exception)
            }
        }
    )
}
