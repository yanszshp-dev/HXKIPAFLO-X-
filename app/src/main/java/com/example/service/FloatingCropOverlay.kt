package com.example.service

import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.lc
import kotlin.math.roundToInt

enum class CropCaptureMode {
    TEXT,
    IMAGE
}

@Composable
fun FloatingCropOverlayContent(
    initialMode: CropCaptureMode,
    onCancel: () -> Unit,
    onConfirmCrop: (screenRect: Rect, mode: CropCaptureMode) -> Unit
) {
    var mode by remember { mutableStateOf(initialMode) }
    var rootScreenOffset by remember { mutableStateOf(Offset.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                rootScreenOffset = coords.positionOnScreen()
            }
    ) {
        val density = LocalDensity.current
        val containerW = with(density) { maxWidth.toPx() }.coerceAtLeast(300f)
        val containerH = with(density) { maxHeight.toPx() }.coerceAtLeast(400f)
        val minBoxSize = with(density) { 84.dp.toPx() }
        val handleSize = 26.dp
        val handleHalfPx = with(density) { (handleSize / 2).toPx() }

        var cropLeft by remember(containerW) { mutableFloatStateOf(containerW * 0.12f) }
        var cropTop by remember(containerH) { mutableFloatStateOf(containerH * 0.22f) }
        var cropRight by remember(containerW) { mutableFloatStateOf(containerW * 0.88f) }
        var cropBottom by remember(containerH) { mutableFloatStateOf(containerH * 0.52f) }

        Canvas(modifier = Modifier.fillMaxSize()) {
            val path = Path().apply {
                fillType = PathFillType.EvenOdd
                addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
                addRect(androidx.compose.ui.geometry.Rect(cropLeft, cropTop, cropRight, cropBottom))
            }
            drawPath(path = path, color = Color(0x88000000))
            drawRect(
                color = PureWhite,
                topLeft = Offset(cropLeft, cropTop),
                size = Size(cropRight - cropLeft, cropBottom - cropTop),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
            )
        }

        // Draggable interior box to reposition crop area freely
        Box(
            modifier = Modifier
                .offset { IntOffset(cropLeft.roundToInt(), cropTop.roundToInt()) }
                .size(
                    width = with(density) { (cropRight - cropLeft).toDp() },
                    height = with(density) { (cropBottom - cropTop).toDp() }
                )
                .pointerInput(containerW, containerH) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        val w = cropRight - cropLeft
                        val h = cropBottom - cropTop
                        val newL = (cropLeft + drag.x).coerceIn(0f, containerW - w)
                        val newT = (cropTop + drag.y).coerceIn(0f, containerH - h)
                        cropLeft = newL
                        cropTop = newT
                        cropRight = newL + w
                        cropBottom = newT + h
                    }
                }
        )

        // Top-Left Handle
        CropCornerHandle(
            x = cropLeft - handleHalfPx,
            y = cropTop - handleHalfPx,
            sizeDp = handleSize,
            onDrag = { dx, dy ->
                cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minBoxSize)
                cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minBoxSize)
            }
        )
        // Top-Right Handle
        CropCornerHandle(
            x = cropRight - handleHalfPx,
            y = cropTop - handleHalfPx,
            sizeDp = handleSize,
            onDrag = { dx, dy ->
                cropRight = (cropRight + dx).coerceIn(cropLeft + minBoxSize, containerW)
                cropTop = (cropTop + dy).coerceIn(0f, cropBottom - minBoxSize)
            }
        )
        // Bottom-Left Handle
        CropCornerHandle(
            x = cropLeft - handleHalfPx,
            y = cropBottom - handleHalfPx,
            sizeDp = handleSize,
            onDrag = { dx, dy ->
                cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - minBoxSize)
                cropBottom = (cropBottom + dy).coerceIn(cropTop + minBoxSize, containerH)
            }
        )
        // Bottom-Right Handle
        CropCornerHandle(
            x = cropRight - handleHalfPx,
            y = cropBottom - handleHalfPx,
            sizeDp = handleSize,
            onDrag = { dx, dy ->
                cropRight = (cropRight + dx).coerceIn(cropLeft + minBoxSize, containerW)
                cropBottom = (cropBottom + dy).coerceIn(cropTop + minBoxSize, containerH)
            }
        )

        // Floating control bar positioned cleanly at bottom center
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 28.dp),
            shape = RoundedCornerShape(22.dp),
            color = Color(0xF2FFFFFF),
            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "geser sudut kotak untuk sesuaikan area crop".lc(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Obsidian
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CropModeChip(
                        label = "crop text",
                        icon = Icons.Rounded.TextFields,
                        selected = mode == CropCaptureMode.TEXT,
                        onClick = { mode = CropCaptureMode.TEXT }
                    )
                    CropModeChip(
                        label = "crop gambar",
                        icon = Icons.Rounded.Image,
                        selected = mode == CropCaptureMode.IMAGE,
                        onClick = { mode = CropCaptureMode.IMAGE }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onCancel),
                        color = PureWhite,
                        border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = Obsidian, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("batal".lc(), style = MaterialTheme.typography.labelMedium, color = Obsidian)
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                val screenRect = Rect(
                                    (rootScreenOffset.x + cropLeft).roundToInt(),
                                    (rootScreenOffset.y + cropTop).roundToInt(),
                                    (rootScreenOffset.x + cropRight).roundToInt(),
                                    (rootScreenOffset.y + cropBottom).roundToInt()
                                )
                                onConfirmCrop(screenRect, mode)
                            },
                        color = Obsidian,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("crop & jawab".lc(), style = MaterialTheme.typography.labelMedium, color = PureWhite)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CropCornerHandle(
    x: Float,
    y: Float,
    sizeDp: androidx.compose.ui.unit.Dp,
    onDrag: (Float, Float) -> Unit
) {
    Box(
        modifier = Modifier
            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
            .size(sizeDp)
            .clip(CircleShape)
            .background(PureWhite)
            .border(2.dp, Obsidian, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures { change, drag ->
                    change.consume()
                    onDrag(drag.x, drag.y)
                }
            }
    )
}

@Composable
private fun CropModeChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) Obsidian else PureWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Obsidian else HairlineBorder),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = if (selected) PureWhite else Obsidian, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(label.lc(), style = MaterialTheme.typography.labelMedium, color = if (selected) PureWhite else Obsidian)
        }
    }
}
