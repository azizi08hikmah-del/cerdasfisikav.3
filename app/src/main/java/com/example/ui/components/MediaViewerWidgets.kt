package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.example.sync.GoogleDriveMediaManager
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

fun copyPickedMediaToInternalStorage(context: Context, sourceUri: Uri, extension: String): String? {
    return try {
        val dir = File(context.filesDir, "media_uploads").apply { mkdirs() }
        val uniqueSuffix = UUID.randomUUID().toString().replace("-", "").take(8)
        val destFile = File(dir, "media_${System.currentTimeMillis()}_$uniqueSuffix.$extension")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            destFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: return null
        Uri.fromFile(destFile).toString()
    } catch (_: Exception) {
        null
    }
}

fun openExternalUrl(context: Context, url: String) {
    val trimmed = url.trim()
    if (trimmed.isEmpty()) return
    val normalized = if (trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("file://")) {
        trimmed
    } else {
        "https://$trimmed"
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalized))
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}

/**
 * Full-width, natural-aspect-ratio image display with click-to-zoom fullscreen dialog.
 * Supports local `file://` URIs and remote URLs including Google Drive share links (with fallback URLs).
 */
@Composable
fun ZoomableMediaImage(
    imageUri: String,
    contentDescription: String,
    title: String = contentDescription,
    modifier: Modifier = Modifier,
    showZoomHint: Boolean = true,
    tagName: String = "zoomable_media_image"
) {
    if (imageUri.isBlank()) return
    val context = LocalContext.current
    val candidates = remember(imageUri, context) {
        GoogleDriveMediaManager.buildImageCandidateUrls(imageUri, context)
    }
    if (candidates.isEmpty()) return

    var candidateIndex by remember(imageUri) { mutableIntStateOf(0) }
    var showFullscreen by remember { mutableStateOf(false) }
    val activeUrl = candidates.getOrElse(candidateIndex) { candidates.first() }

    if (showFullscreen) {
        FullscreenZoomImageDialog(
            imageCandidates = candidates,
            initialIndex = candidateIndex,
            title = title,
            onDismiss = { showFullscreen = false }
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .wrapContentHeight()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .clickable { showFullscreen = true }
            .testTag(tagName)
    ) {
        SubcomposeAsyncImage(
            model = ImageRequest.Builder(context)
                .data(activeUrl)
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.FillWidth,
            onError = {
                if (candidateIndex + 1 < candidates.size) {
                    candidateIndex++
                }
            },
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp)
                }
            },
            error = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BrokenImage,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Gambar tidak dapat dimuat. Pastikan koneksi internet aktif atau sinkronkan ulang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
        )

        if (showZoomHint) {
            Surface(
                color = Color.Black.copy(alpha = 0.58f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Perbesar",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun FullscreenZoomImageDialog(
    imageCandidates: List<String>,
    initialIndex: Int = 0,
    title: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var candidateIdx by remember(imageCandidates) { mutableIntStateOf(initialIndex.coerceIn(0, (imageCandidates.size - 1).coerceAtLeast(0))) }
    val activeUrl = imageCandidates.getOrElse(candidateIdx) { imageCandidates.firstOrNull().orEmpty() }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1f || containerSize.width == 0 || containerSize.height == 0) {
            return Offset.Zero
        }
        val maxX = (containerSize.width * (targetScale - 1f)) / 2f
        val maxY = (containerSize.height * (targetScale - 1f)) / 2f
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { containerSize = it }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = nextScale
                            offset = if (nextScale > 1f) {
                                clampOffset(offset + pan, nextScale)
                            } else {
                                Offset.Zero
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(activeUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "Tampilan diperbesar: $title",
                    contentScale = ContentScale.Fit,
                    onError = {
                        if (candidateIdx + 1 < imageCandidates.size) {
                            candidateIdx++
                        }
                    },
                    loading = {
                        CircularProgressIndicator(color = Color.White)
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                )
            }

            // Top bar with title & close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Cubit atau ketuk 2x untuk memperbesar (${(scale * 100).roundToInt()}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }
                FilledTonalIconButton(
                    onClick = onDismiss,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("zoom_image_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Tutup tampilan diperbesar")
                }
            }

            // Bottom zoom controls (accessible on mouse/emulator & touch)
            Surface(
                color = Color.Black.copy(alpha = 0.68f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            val next = (scale - 0.5f).coerceAtLeast(1f)
                            scale = next
                            offset = clampOffset(offset, next)
                        },
                        enabled = scale > 1f,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Perkecil gambar")
                    }
                    Text(
                        text = "${(scale * 100).roundToInt()}%",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    FilledTonalIconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        enabled = scale != 1f || offset != Offset.Zero,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset ukuran gambar")
                    }
                    FilledTonalIconButton(
                        onClick = {
                            val next = (scale + 0.5f).coerceAtMost(5f)
                            scale = next
                        },
                        enabled = scale < 5f,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Perbesar gambar")
                    }
                }
            }
        }
    }
}

@Composable
fun MaterialImageCard(imageUri: String, title: String, modifier: Modifier = Modifier) {
    if (imageUri.isBlank()) return
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZoomableMediaImage(
                imageUri = imageUri,
                contentDescription = "Gambar materi $title",
                title = title,
                showZoomHint = true,
                tagName = "material_image_clickable"
            )
            Text(
                text = "Ketuk gambar untuk memperbesar",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun MaterialVideoCard(videoUri: String, modifier: Modifier = Modifier) {
    if (videoUri.isBlank()) return
    val context = LocalContext.current
    val normalizedVideo = remember(videoUri) { GoogleDriveMediaManager.normalizeVideoShareUrl(videoUri) }
    val isDirectMedia = videoUri.startsWith("file://") ||
        videoUri.endsWith(".mp4", ignoreCase = true) ||
        videoUri.endsWith(".webm", ignoreCase = true)
    var showInlinePlayer by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(
                    text = "Video Pembelajaran Fisika",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = if (isDirectMedia) "Video lokal/MP4 siap diputar langsung di aplikasi." else "Tautan video pembelajaran: $normalizedVideo",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isDirectMedia && showInlinePlayer) {
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoURI(Uri.parse(videoUri))
                            setOnPreparedListener { start() }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .clip(MaterialTheme.shapes.medium)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (isDirectMedia) {
                    Button(
                        onClick = { showInlinePlayer = !showInlinePlayer },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (showInlinePlayer) "Sembunyikan Pemutar" else "Putar Video")
                    }
                } else {
                    OutlinedButton(
                        onClick = { openExternalUrl(context, normalizedVideo) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Buka Tautan Video")
                    }
                }
            }
        }
    }
}

@Composable
fun SimulationLinkCard(simulationUrl: String, modifier: Modifier = Modifier) {
    if (simulationUrl.isBlank()) return
    val context = LocalContext.current
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Science, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                Text(
                    text = "Simulasi Virtual Interaktif (PhET / Web)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = simulationUrl,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                maxLines = 2
            )
            Button(
                onClick = { openExternalUrl(context, simulationUrl) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Link Simulasi")
            }
        }
    }
}

/**
 * Renders a question answer option that may contain text (with LaTeX), an image, or both.
 */
@Composable
fun OptionContentView(
    rawOption: String,
    prefix: String,
    textStyle: androidx.compose.ui.text.TextStyle,
    textColor: Color,
    modifier: Modifier = Modifier,
    optionLabelForZoom: String = prefix.trim().ifBlank { "Opsi Jawaban" }
) {
    val parsed = remember(rawOption) { com.example.data.QuestionOptionCodec.decode(rawOption) }
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (parsed.hasText) {
            MathText(
                text = "$prefix${parsed.text}",
                style = textStyle,
                color = textColor
            )
        } else if (prefix.isNotBlank()) {
            Text(
                text = prefix.trimEnd(),
                style = textStyle,
                fontWeight = FontWeight.SemiBold,
                color = textColor
            )
        }
        if (parsed.hasImage) {
            ZoomableMediaImage(
                imageUri = parsed.imageUri,
                contentDescription = "Gambar $optionLabelForZoom",
                title = optionLabelForZoom,
                showZoomHint = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

