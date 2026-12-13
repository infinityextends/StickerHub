package com.stickerhub.feature.library.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.stickerhub.feature.library.theme.StickerHubColors
import com.stickerhub.feature.library.theme.StickerHubRadii
import java.io.File
import java.io.FileOutputStream

enum class StickerShape(val label: String) {
    ROUNDED("Rounded"),
    CIRCLE("Circle"),
    SQUARE("Square"),
    ORIGINAL("Fit")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StickerEditorSheet(
    photoUri: Uri,
    onDismiss: () -> Unit,
    onSaveSticker: (File, String) -> Unit
) {
    val context = LocalContext.current
    var shape by remember { mutableStateOf(StickerShape.ROUNDED) }
    var scale by remember { mutableFloatStateOf(1f) }
    var whiteBorder by remember { mutableStateOf(true) }
    var overlayText by remember { mutableStateOf("") }
    var textSizeSp by remember { mutableFloatStateOf(24f) }
    var textColor by remember { mutableStateOf(Color.White) }
    var stickerName by remember { mutableStateOf("My Sticker") }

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
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Create Sticker", style = MaterialTheme.typography.titleMedium)

            // Live Preview
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .align(Alignment.CenterHorizontally)
                    .background(StickerHubColors.SurfaceSubtle, RoundedCornerShape(16.dp))
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(previewShape)
                        .then(
                            if (whiteBorder) Modifier.border(5.dp, Color.White, previewShape)
                            else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = photoUri,
                        contentDescription = "Sticker preview",
                        contentScale = if (shape == StickerShape.ORIGINAL) ContentScale.Fit else ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer(scaleX = scale, scaleY = scale)
                    )
                    if (overlayText.isNotBlank()) {
                        Text(
                            text = overlayText,
                            color = textColor,
                            fontSize = (textSizeSp * 0.65f).sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp)
                        )
                    }
                }
            }

            // Shape / Conversion Method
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

            // Scale Slider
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

            // White Die-Cut Border Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("White Sticker Border", style = MaterialTheme.typography.bodyMedium)
                Switch(checked = whiteBorder, onCheckedChange = { whiteBorder = it })
            }

            // Text Overlay
            OutlinedTextField(
                value = overlayText,
                onValueChange = { overlayText = it },
                label = { Text("Add Text (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (overlayText.isNotBlank()) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Text Color:", style = MaterialTheme.typography.labelLarge)
                    listOf(
                        Color.White,
                        StickerHubColors.TextPrimary,
                        StickerHubColors.AccentPrimaryButton,
                        StickerHubColors.AccentSecondary
                    ).forEach { swatch ->
                        Box(
                            modifier = Modifier
                                .size(32.dp)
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
                        whiteBorder = whiteBorder,
                        overlayText = overlayText,
                        textSizeSp = textSizeSp,
                        textColorArgb = textColor.toArgb()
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
    whiteBorder: Boolean,
    overlayText: String,
    textSizeSp: Float,
    textColorArgb: Int
): File? {
    val size = 512
    val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
    val sample = maxOf(1, maxOf(boundsOpts.outWidth, boundsOpts.outHeight) / 1024)
    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
    val src = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, decodeOpts) }
        ?: return null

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

    val baseScale = if (shape == StickerShape.ORIGINAL) {
        minOf(rect.width() / src.width, rect.height() / src.height)
    } else {
        maxOf(rect.width() / src.width, rect.height() / src.height)
    }
    val finalScale = baseScale * scale
    val matrix = Matrix().apply {
        postTranslate(-src.width / 2f, -src.height / 2f)
        postScale(finalScale, finalScale)
        postTranslate(size / 2f, size / 2f)
    }
    canvas.drawBitmap(src, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    canvas.restore()
    src.recycle()

    if (whiteBorder) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = android.graphics.Color.WHITE
            strokeWidth = 18f
        }
        canvas.drawPath(clipPath, borderPaint)
    }

    if (overlayText.isNotBlank()) {
        val pxSize = textSizeSp * 2.2f
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = pxSize
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            style = Paint.Style.STROKE
            strokeWidth = 8f
            color = android.graphics.Color.BLACK
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = pxSize
            textAlign = Paint.Align.CENTER
            isFakeBoldText = true
            color = textColorArgb
        }
        val y = size - 44f
        canvas.drawText(overlayText, size / 2f, y, strokePaint)
        canvas.drawText(overlayText, size / 2f, y, fillPaint)
    }

    val outFile = File(context.cacheDir, "studio_${System.currentTimeMillis()}.png")
    FileOutputStream(outFile).use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    out.recycle()
    return outFile
}
