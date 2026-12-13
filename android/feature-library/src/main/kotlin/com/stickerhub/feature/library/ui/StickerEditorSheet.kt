package com.stickerhub.feature.library.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Path as ComposePath

enum class StickerShape(val label: String) {
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    SQUARE("Square"),
    ORIGINAL("Fit")
}

enum class MarkerType(val label: String) {
    PEN("Pen"),
    HIGHLIGHTER("Highlighter"),
    NEON("Neon")
}

enum class TextStyleMode(val label: String) {
    OUTLINED("Outlined"),
    PILL("Pill Badge"),
    PLAIN("Plain")
}

enum class EditorTab(val label: String) {
    PHOTO("Photo"),
    TEXT("Text"),
    DRAW("Marker")
}

data class DrawStroke(
    val points: List<Offset>, // normalized 0..1
    val color: Color,
    val widthNorm: Float,
    val type: MarkerType
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerEditorSheet(
    photoUri: Uri,
    onDismiss: () -> Unit,
    onSaveSticker: (File, String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(EditorTab.PHOTO) }

    // Photo transform & fill
    var shape by remember { mutableStateOf(StickerShape.ROUNDED) }
    var scale by remember { mutableFloatStateOf(1f) }
    var photoRotation by remember { mutableFloatStateOf(0f) }
    var photoOffsetNorm by remember { mutableStateOf(Offset.Zero) }
    var whiteBorder by remember { mutableStateOf(true) }
    var fillColor by remember { mutableStateOf<Color?>(null) }

    // Text overlay (movable + inclinable)
    var overlayText by remember { mutableStateOf("") }
    var textSizeSp by remember { mutableFloatStateOf(24f) }
    var textColor by remember { mutableStateOf(Color.White) }
    var textRotation by remember { mutableFloatStateOf(0f) }
    var textStyleMode by remember { mutableStateOf(TextStyleMode.OUTLINED) }
    var textOffsetNorm by remember { mutableStateOf(Offset(0f, 0.34f)) }

    // Marker / Freehand drawing
    val strokes = remember { mutableStateListOf<DrawStroke>() }
    var activeStrokePoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var markerType by remember { mutableStateOf(MarkerType.PEN) }
    var markerColor by remember { mutableStateOf(StickerHubColors.AccentPrimaryButton) }
    var markerWidthDp by remember { mutableFloatStateOf(8f) }

    var stickerName by remember { mutableStateOf("My Sticker") }
    var previewSize by remember { mutableStateOf(IntSize(1, 1)) }

    val palette = listOf(
        Color.White,
        StickerHubColors.TextPrimary,
        StickerHubColors.AccentPrimaryButton,
        StickerHubColors.AccentSecondary,
        Color(0xFFE09F3E),
        Color(0xFF2E7D5B)
    )

    val previewShape = when (shape) {
        StickerShape.CIRCLE -> CircleShape
        StickerShape.ROUNDED -> RoundedCornerShape(28.dp)
        StickerShape.SQUARE, StickerShape.ORIGINAL -> RectangleShape
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = StickerHubColors.SurfaceCard
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Sticker Studio", style = MaterialTheme.typography.titleMedium)

            // Interactive Preview Canvas
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(StickerHubColors.SurfaceSubtle, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { previewSize = it }
                        .clip(previewShape)
                        .background(fillColor ?: Color.Transparent)
                        .then(
                            if (whiteBorder) Modifier.border(5.dp, Color.White, previewShape)
                            else Modifier
                        )
                        .pointerInput(activeTab, markerType, markerColor, markerWidthDp) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    if (activeTab == EditorTab.DRAW) {
                                        val norm = Offset(
                                            (pos.x / size.width).coerceIn(0f, 1f),
                                            (pos.y / size.height).coerceIn(0f, 1f)
                                        )
                                        activeStrokePoints = listOf(norm)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    when (activeTab) {
                                        EditorTab.PHOTO -> {
                                            photoOffsetNorm = Offset(
                                                (photoOffsetNorm.x + dragAmount.x / size.width).coerceIn(-0.8f, 0.8f),
                                                (photoOffsetNorm.y + dragAmount.y / size.height).coerceIn(-0.8f, 0.8f)
                                            )
                                        }
                                        EditorTab.TEXT -> {
                                            textOffsetNorm = Offset(
                                                (textOffsetNorm.x + dragAmount.x / size.width).coerceIn(-0.45f, 0.45f),
                                                (textOffsetNorm.y + dragAmount.y / size.height).coerceIn(-0.45f, 0.45f)
                                            )
                                        }
                                        EditorTab.DRAW -> {
                                            val norm = Offset(
                                                (change.position.x / size.width).coerceIn(0f, 1f),
                                                (change.position.y / size.height).coerceIn(0f, 1f)
                                            )
                                            activeStrokePoints = activeStrokePoints + norm
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (activeTab == EditorTab.DRAW && activeStrokePoints.isNotEmpty()) {
                                        strokes.add(
                                            DrawStroke(
                                                points = activeStrokePoints,
                                                color = markerColor,
                                                widthNorm = markerWidthDp / 200f,
                                                type = markerType
                                            )
                                        )
                                        activeStrokePoints = emptyList()
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "Sticker preview",
                        contentScale = if (shape == StickerShape.ORIGINAL) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(
                                scaleX = scale,
                                scaleY = scale,
                                rotationZ = photoRotation,
                                translationX = photoOffsetNorm.x * previewSize.width,
                                translationY = photoOffsetNorm.y * previewSize.height
                            )
                    )

                    // Marker strokes overlay
                    ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                        val all = strokes.toList() + if (activeStrokePoints.isNotEmpty()) {
                            listOf(DrawStroke(activeStrokePoints, markerColor, markerWidthDp / 200f, markerType))
                        } else emptyList()
                        for (stroke in all) {
                            if (stroke.points.size < 2) continue
                            val path = ComposePath().apply {
                                moveTo(stroke.points.first().x * size.width, stroke.points.first().y * size.height)
                                stroke.points.drop(1).forEach { pt ->
                                    lineTo(pt.x * size.width, pt.y * size.height)
                                }
                            }
                            val wPx = stroke.widthNorm * size.width
                            when (stroke.type) {
                                MarkerType.PEN -> drawPath(
                                    path,
                                    color = stroke.color,
                                    style = Stroke(width = wPx, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                MarkerType.HIGHLIGHTER -> drawPath(
                                    path,
                                    color = stroke.color.copy(alpha = 0.42f),
                                    style = Stroke(width = wPx * 2.1f, cap = StrokeCap.Butt, join = StrokeJoin.Round)
                                )
                                MarkerType.NEON -> {
                                    drawPath(
                                        path,
                                        color = stroke.color.copy(alpha = 0.35f),
                                        style = Stroke(width = wPx * 2.4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                    drawPath(
                                        path,
                                        color = Color.White,
                                        style = Stroke(width = wPx * 0.65f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                    }

                    if (overlayText.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (textOffsetNorm.x * previewSize.width).roundToInt(),
                                        (textOffsetNorm.y * previewSize.height).roundToInt()
                                    )
                                }
                                .graphicsLayer(rotationZ = textRotation)
                                .then(
                                    if (textStyleMode == TextStyleMode.PILL) {
                                        Modifier
                                            .background(StickerHubColors.TextPrimary.copy(alpha = 0.85f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    } else Modifier
                                )
                        ) {
                            Text(
                                text = overlayText,
                                color = textColor,
                                fontSize = (textSizeSp * 0.65f).sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Text(
                text = when (activeTab) {
                    EditorTab.PHOTO -> "Tip: Drag preview to reposition photo"
                    EditorTab.TEXT -> "Tip: Drag preview to move text anywhere"
                    EditorTab.DRAW -> "Tip: Draw directly on the sticker preview"
                },
                style = MaterialTheme.typography.labelSmall,
                color = StickerHubColors.TextSecondary,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )

            // Editor Mode Tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                EditorTab.entries.forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab.label) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            when (activeTab) {
                EditorTab.PHOTO -> {
                    Text("Cutout Style", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StickerShape.entries.forEach { option ->
                            FilterChip(
                                selected = shape == option,
                                onClick = { shape = option },
                                label = { Text(option.label) }
                            )
                        }
                    }

                    Text("Scale (${String.format("%.1fx", scale)})", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = scale,
                        onValueChange = { scale = it },
                        valueRange = 0.6f..2.5f,
                        colors = SliderDefaults.colors(
                            thumbColor = StickerHubColors.AccentPrimaryButton,
                            activeTrackColor = StickerHubColors.AccentPrimaryButton
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Rotate Photo (${photoRotation.toInt()}°)", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { photoRotation = (photoRotation + 90f) % 360f }) {
                            Text("+90°")
                        }
                    }
                    Slider(
                        value = photoRotation,
                        onValueChange = { photoRotation = it },
                        valueRange = 0f..360f,
                        colors = SliderDefaults.colors(
                            thumbColor = StickerHubColors.AccentPrimaryButton,
                            activeTrackColor = StickerHubColors.AccentPrimaryButton
                        )
                    )

                    Text("Background Fill Color", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            FilterChip(
                                selected = fillColor == null,
                                onClick = { fillColor = null },
                                label = { Text("None") }
                            )
                        }
                        items(palette) { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        BorderStroke(
                                            if (fillColor == swatch) 3.dp else 1.dp,
                                            if (fillColor == swatch) StickerHubColors.AccentPrimaryButton else StickerHubColors.BorderHairline
                                        ),
                                        CircleShape
                                    )
                                    .clickable { fillColor = swatch }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("White Sticker Border", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = whiteBorder, onCheckedChange = { whiteBorder = it })
                    }
                }

                EditorTab.TEXT -> {
                    OutlinedTextField(
                        value = overlayText,
                        onValueChange = { overlayText = it },
                        label = { Text("Sticker Text") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextStyleMode.entries.forEach { mode ->
                            FilterChip(
                                selected = textStyleMode == mode,
                                onClick = { textStyleMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    Text("Text Size (${textSizeSp.toInt()}sp)", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = textSizeSp,
                        onValueChange = { textSizeSp = it },
                        valueRange = 16f..48f,
                        colors = SliderDefaults.colors(
                            thumbColor = StickerHubColors.AccentPrimaryButton,
                            activeTrackColor = StickerHubColors.AccentPrimaryButton
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incline / Tilt (${textRotation.toInt()}°)", style = MaterialTheme.typography.labelLarge)
                        OutlinedButton(onClick = { textRotation = 0f }) { Text("Reset") }
                    }
                    Slider(
                        value = textRotation,
                        onValueChange = { textRotation = it },
                        valueRange = -45f..45f,
                        colors = SliderDefaults.colors(
                            thumbColor = StickerHubColors.AccentPrimaryButton,
                            activeTrackColor = StickerHubColors.AccentPrimaryButton
                        )
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(palette) { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        BorderStroke(
                                            if (textColor == swatch) 3.dp else 1.dp,
                                            if (textColor == swatch) StickerHubColors.AccentPrimaryButton else StickerHubColors.BorderHairline
                                        ),
                                        CircleShape
                                    )
                                    .clickable { textColor = swatch }
                            )
                        }
                    }
                }

                EditorTab.DRAW -> {
                    Text("Marker Type", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MarkerType.entries.forEach { type ->
                            FilterChip(
                                selected = markerType == type,
                                onClick = { markerType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    Text("Brush Size (${markerWidthDp.toInt()}dp)", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = markerWidthDp,
                        onValueChange = { markerWidthDp = it },
                        valueRange = 3f..22f,
                        colors = SliderDefaults.colors(
                            thumbColor = StickerHubColors.AccentPrimaryButton,
                            activeTrackColor = StickerHubColors.AccentPrimaryButton
                        )
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(palette) { swatch ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        BorderStroke(
                                            if (markerColor == swatch) 3.dp else 1.dp,
                                            if (markerColor == swatch) StickerHubColors.AccentPrimaryButton else StickerHubColors.BorderHairline
                                        ),
                                        CircleShape
                                    )
                                    .clickable { markerColor = swatch }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { if (strokes.isNotEmpty()) strokes.removeAt(strokes.lastIndex) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Undo") }
                        OutlinedButton(
                            onClick = { strokes.clear() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Clear") }
                    }
                }
            }

            OutlinedTextField(
                value = stickerName,
                onValueChange = { stickerName = it },
                label = { Text("Sticker Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val outFile = renderStickerPng(
                        context = context,
                        uri = photoUri,
                        shape = shape,
                        scale = scale,
                        photoRotation = photoRotation,
                        photoOffsetNorm = photoOffsetNorm,
                        fillColorArgb = fillColor?.toArgb(),
                        whiteBorder = whiteBorder,
                        strokes = strokes.toList(),
                        overlayText = overlayText,
                        textSizeSp = textSizeSp,
                        textColorArgb = textColor.toArgb(),
                        textRotation = textRotation,
                        textStyleMode = textStyleMode,
                        textOffsetNorm = textOffsetNorm
                    )
                    if (outFile != null) {
                        onSaveSticker(outFile, stickerName.ifBlank { "My Sticker" })
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = StickerHubColors.AccentPrimaryButton,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(StickerHubRadii.Button),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Save to Sticker Library")
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun renderStickerPng(
    context: Context,
    uri: Uri,
    shape: StickerShape,
    scale: Float,
    photoRotation: Float,
    photoOffsetNorm: Offset,
    fillColorArgb: Int?,
    whiteBorder: Boolean,
    strokes: List<DrawStroke>,
    overlayText: String,
    textSizeSp: Float,
    textColorArgb: Int,
    textRotation: Float,
    textStyleMode: TextStyleMode,
    textOffsetNorm: Offset
): File? {
    val size = 512
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
    val sample = maxOf(1, maxOf(boundsOpts.outWidth, boundsOpts.outHeight) / 1024)
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val rawSrc = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        ?: return null
    val exifOrientation = context.contentResolver.openInputStream(uri)?.use {
        ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
    } ?: ExifInterface.ORIENTATION_NORMAL
    val src = applyExifOrientation(rawSrc, exifOrientation)

    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)

    val pad = if (whiteBorder) 14f else 0f
    val rect = RectF(pad, pad, size - pad, size - pad)
    val clipPath = Path().apply {
        when (shape) {
            StickerShape.CIRCLE -> addOval(rect, Path.Direction.CW)
            StickerShape.ROUNDED -> addRoundRect(rect, 72f, 72f, Path.Direction.CW)
            StickerShape.SQUARE, StickerShape.ORIGINAL -> addRect(rect, Path.Direction.CW)
        }
    }

    canvas.save()
    canvas.clipPath(clipPath)

    if (fillColorArgb != null) {
        canvas.drawColor(fillColorArgb)
    }

    val baseScale = if (shape == StickerShape.ORIGINAL) {
        minOf(rect.width() / src.width, rect.height() / src.height)
    } else {
        maxOf(rect.width() / src.width, rect.height() / src.height)
    }
    val finalScale = baseScale * scale
    val matrix = Matrix().apply {
        postTranslate(-src.width / 2f, -src.height / 2f)
        postScale(finalScale, finalScale)
        postRotate(photoRotation)
        postTranslate(size / 2f + photoOffsetNorm.x * size, size / 2f + photoOffsetNorm.y * size)
    }
    canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    src.recycle()

    // Draw marker strokes inside clipped sticker bounds
    for (stroke in strokes) {
        if (stroke.points.size < 2) continue
        val androidPath = Path().apply {
            moveTo(stroke.points.first().x * size, stroke.points.first().y * size)
            stroke.points.drop(1).forEach { lineTo(it.x * size, it.y * size) }
        }
        val wPx = stroke.widthNorm * size
        when (stroke.type) {
            MarkerType.PEN -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = wPx
                    color = stroke.color.toArgb()
                }
                canvas.drawPath(androidPath, p)
            }
            MarkerType.HIGHLIGHTER -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.BUTT
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = wPx * 2.1f
                    color = stroke.color.copy(alpha = 0.42f).toArgb()
                }
                canvas.drawPath(androidPath, p)
            }
            MarkerType.NEON -> {
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = wPx * 2.4f
                    color = stroke.color.toArgb()
                    maskFilter = BlurMaskFilter(wPx * 0.8f, BlurMaskFilter.Blur.NORMAL)
                }
                val core = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    strokeWidth = wPx * 0.65f
                    color = android.graphics.Color.WHITE
                }
                canvas.drawPath(androidPath, glow)
                canvas.drawPath(androidPath, core)
            }
        }
    }

    if (overlayText.isNotBlank()) {
        val pxSize = textSizeSp * 2.2f
        val cx = size / 2f + textOffsetNorm.x * size
        val cy = size / 2f + textOffsetNorm.y * size

        canvas.save()
        canvas.rotate(textRotation, cx, cy)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = pxSize
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = textColorArgb
        }

        val baselineY = cy - (fillPaint.descent() + fillPaint.ascent()) / 2f

        when (textStyleMode) {
            TextStyleMode.PILL -> {
                val tw = fillPaint.measureText(overlayText)
                val pillRect = RectF(
                    cx - tw / 2f - 22f,
                    baselineY + fillPaint.ascent() - 10f,
                    cx + tw / 2f + 22f,
                    baselineY + fillPaint.descent() + 10f
                )
                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(216, 31, 30, 28)
                }
                canvas.drawRoundRect(pillRect, 20f, 20f, pillPaint)
                canvas.drawText(overlayText, cx, baselineY, fillPaint)
            }
            TextStyleMode.OUTLINED -> {
                val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = pxSize
                    textAlign = Paint.Align.CENTER
                    isFakeBoldText = true
                    style = Paint.Style.STROKE
                    strokeWidth = 8f
                    color = android.graphics.Color.BLACK
                }
                canvas.drawText(overlayText, cx, baselineY, strokePaint)
                canvas.drawText(overlayText, cx, baselineY, fillPaint)
            }
            TextStyleMode.PLAIN -> {
                canvas.drawText(overlayText, cx, baselineY, fillPaint)
            }
        }
        canvas.restore()
    }

    canvas.restore()

    if (whiteBorder) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = android.graphics.Color.WHITE
            strokeWidth = 18f
        }
        canvas.drawPath(clipPath, borderPaint)
    }

    val outFile = File(context.cacheDir, "studio_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    out.recycle()
    return outFile
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return bitmap
    }
    val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    if (rotated !== bitmap) bitmap.recycle()
    return rotated
}
