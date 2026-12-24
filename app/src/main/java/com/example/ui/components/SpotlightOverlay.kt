package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.DetectedStudent
import com.example.ui.theme.AppTheme
import com.example.ui.theme.SpaceGroteskFontFamily

/**
 * Renders the captured classroom photo with a precision Canvas spotlight overlay.
 * Bounding boxes (0..1000) are mapped directly onto the ContentScale.Fit display rectangle
 * so target frames never drift relative to the actual image.
 */
@Composable
fun SpotlightPhotoView(
    bitmap: Bitmap,
    students: List<DetectedStudent>,
    highlightedStudentId: Int?,
    calledIds: Set<Int>,
    isScanningAi: Boolean,
    isRouletteSpinning: Boolean,
    modifier: Modifier = Modifier
) {
    val spotlightColor = AppTheme.extended.spotlight
    val coralColor = AppTheme.extended.coralSpark
    val scrimColor = AppTheme.extended.viewfinderScrim
    val textMeasurer = rememberTextMeasurer()

    val infiniteTransition = rememberInfiniteTransition(label = "spotlight_fx")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val scanLineProgress by infiniteTransition.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line"
    )

    Box(modifier = modifier) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Ảnh lớp học đang phân tích",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit
        )

        Canvas(modifier = Modifier.fillMaxSize()) {
            val imgWidth = bitmap.width.toFloat().coerceAtLeast(1f)
            val imgHeight = bitmap.height.toFloat().coerceAtLeast(1f)
            val scale = minOf(size.width / imgWidth, size.height / imgHeight)
            val displayedW = imgWidth * scale
            val displayedH = imgHeight * scale
            val offsetX = (size.width - displayedW) / 2f
            val offsetY = (size.height - displayedH) / 2f

            fun mapBox(student: DetectedStudent): Rect {
                val left = offsetX + (student.box.xMin / 1000f) * displayedW
                val top = offsetY + (student.box.yMin / 1000f) * displayedH
                val right = offsetX + (student.box.xMax / 1000f) * displayedW
                val bottom = offsetY + (student.box.yMax / 1000f) * displayedH
                val padX = 6.dp.toPx()
                val padY = 6.dp.toPx()
                return Rect(
                    left = (left - padX).coerceAtLeast(offsetX),
                    top = (top - padY).coerceAtLeast(offsetY),
                    right = (right + padX).coerceAtMost(offsetX + displayedW),
                    bottom = (bottom + padY).coerceAtMost(offsetY + displayedH)
                )
            }

            // AI Laser scanning beam while waiting for Gemini Vision response
            if (isScanningAi) {
                val scanY = offsetY + displayedH * scanLineProgress
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            spotlightColor.copy(alpha = 0.25f),
                            spotlightColor.copy(alpha = 0.05f)
                        ),
                        startY = (scanY - 72.dp.toPx()).coerceAtLeast(offsetY),
                        endY = scanY
                    ),
                    topLeft = Offset(offsetX, (scanY - 72.dp.toPx()).coerceAtLeast(offsetY)),
                    size = Size(displayedW, 72.dp.toPx())
                )
                drawLine(
                    color = spotlightColor,
                    start = Offset(offsetX, scanY),
                    end = Offset(offsetX + displayedW, scanY),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Viewfinder corner brackets around photo
                drawCornerBrackets(
                    rect = Rect(offsetX + 12.dp.toPx(), offsetY + 12.dp.toPx(), offsetX + displayedW - 12.dp.toPx(), offsetY + displayedH - 12.dp.toPx()),
                    color = spotlightColor.copy(alpha = 0.9f),
                    strokeWidth = 3.dp.toPx(),
                    cornerLength = 26.dp.toPx()
                )
                return@Canvas
            }

            val activeStudent = students.firstOrNull { it.id == highlightedStudentId }

            // Dim everything except the highlighted student spotlight cutout
            if (activeStudent != null) {
                val hole = mapBox(activeStudent)
                val corner = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                val maskPath = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(offsetX, offsetY, offsetX + displayedW, offsetY + displayedH))
                    addRoundRect(RoundRect(hole, corner))
                }
                drawPath(
                    path = maskPath,
                    color = if (isRouletteSpinning) scrimColor.copy(alpha = 0.45f) else scrimColor
                )

                // Outer pulsing halo glow
                val glowPad = (4f + pulse * 6f).dp.toPx()
                val glowAlpha = if (isRouletteSpinning) 0.55f else (0.35f + (1f - pulse) * 0.45f)
                drawRoundRect(
                    color = (if (isRouletteSpinning) coralColor else spotlightColor).copy(alpha = glowAlpha),
                    topLeft = Offset(hole.left - glowPad, hole.top - glowPad),
                    size = Size(hole.width + glowPad * 2, hole.height + glowPad * 2),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                    style = Stroke(width = 3.dp.toPx())
                )

                // Main target frame
                drawRoundRect(
                    color = if (isRouletteSpinning) Color.White else spotlightColor,
                    topLeft = Offset(hole.left, hole.top),
                    size = Size(hole.width, hole.height),
                    cornerRadius = corner,
                    style = Stroke(width = 3.5.dp.toPx())
                )

                // Bold corner reticle accents
                drawCornerBrackets(
                    rect = hole,
                    color = if (isRouletteSpinning) coralColor else Color.White,
                    strokeWidth = 4.dp.toPx(),
                    cornerLength = minOf(hole.width, hole.height) * 0.25f
                )

                // Winner number badge above target
                val badgeRadius = 15.dp.toPx()
                val badgeCenter = Offset(hole.left + badgeRadius, (hole.top - 4.dp.toPx()).coerceAtLeast(offsetY + badgeRadius))
                drawCircle(
                    color = if (isRouletteSpinning) coralColor else spotlightColor,
                    radius = badgeRadius,
                    center = badgeCenter
                )
                val badgeLayout = textMeasurer.measure(
                    text = activeStudent.id.toString(),
                    style = TextStyle(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (isRouletteSpinning) Color.White else Color(0xFF1F1400)
                    )
                )
                drawText(
                    textLayoutResult = badgeLayout,
                    topLeft = Offset(
                        badgeCenter.x - badgeLayout.size.width / 2f,
                        badgeCenter.y - badgeLayout.size.height / 2f
                    )
                )
            }

            // Draw subtle numbered badges for all other detected students
            students.forEach { student ->
                if (student.id == highlightedStudentId) return@forEach
                val rect = mapBox(student)
                val isAlreadyCalled = student.id in calledIds
                val pillColor = when {
                    isAlreadyCalled -> Color.Black.copy(alpha = 0.45f)
                    else -> Color.White.copy(alpha = 0.85f)
                }
                val textColor = if (isAlreadyCalled) Color.White.copy(alpha = 0.65f) else Color(0xFF0E4F3D)

                drawRoundRect(
                    color = if (isAlreadyCalled) Color.White.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.5f),
                    topLeft = Offset(rect.left, rect.top),
                    size = Size(rect.width, rect.height),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )

                val center = Offset(rect.left + 11.dp.toPx(), rect.top + 11.dp.toPx())
                drawCircle(color = pillColor, radius = 10.dp.toPx(), center = center)
                val layout = textMeasurer.measure(
                    text = if (isAlreadyCalled) "✓" else student.id.toString(),
                    style = TextStyle(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = textColor
                    )
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(
                        center.x - layout.size.width / 2f,
                        center.y - layout.size.height / 2f
                    )
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawCornerBrackets(
    rect: Rect,
    color: Color,
    strokeWidth: Float,
    cornerLength: Float
) {
    val len = cornerLength.coerceIn(10f, 90f)
    // Top-left
    drawLine(color, Offset(rect.left, rect.top), Offset(rect.left + len, rect.top), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(rect.left, rect.top), Offset(rect.left, rect.top + len), strokeWidth, StrokeCap.Round)
    // Top-right
    drawLine(color, Offset(rect.right, rect.top), Offset(rect.right - len, rect.top), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(rect.right, rect.top), Offset(rect.right, rect.top + len), strokeWidth, StrokeCap.Round)
    // Bottom-left
    drawLine(color, Offset(rect.left, rect.bottom), Offset(rect.left + len, rect.bottom), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(rect.left, rect.bottom), Offset(rect.left, rect.bottom - len), strokeWidth, StrokeCap.Round)
    // Bottom-right
    drawLine(color, Offset(rect.right, rect.bottom), Offset(rect.right - len, rect.bottom), strokeWidth, StrokeCap.Round)
    drawLine(color, Offset(rect.right, rect.bottom), Offset(rect.right, rect.bottom - len), strokeWidth, StrokeCap.Round)
}
