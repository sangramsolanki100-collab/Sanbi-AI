package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R

private const val TAG = "VisionScannerDialog"

@Composable
fun VisionScannerDialog(
    hasCameraPermission: Boolean,
    onRequestCameraPermission: () -> Unit,
    onImageCaptured: (Bitmap) -> Unit,
    onGalleryImagePicked: (Uri) -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onGalleryImagePicked(uri)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colorScheme.background)
        ) {
            if (hasCameraPermission) {
                CameraPreviewStage(
                    onImageCaptured = onImageCaptured,
                    onPickGallery = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDismiss = onDismiss
                )
            } else {
                CameraPermissionGate(
                    onGrantCamera = onRequestCameraPermission,
                    onPickGallery = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onDismiss = onDismiss
                )
            }
        }
    }
}

@Composable
private fun CameraPreviewStage(
    onImageCaptured: (Bitmap) -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colorScheme = MaterialTheme.colorScheme
    var useFrontCamera by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(useFrontCamera, lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var boundProvider: ProcessCameraProvider? = null

        val listener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                boundProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                cameraRef = provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                cameraRef?.cameraControl?.enableTorch(torchEnabled && !useFrontCamera)
                cameraError = null
            }.onFailure { e ->
                Log.e(TAG, "Failed to start CameraX preview", e)
                cameraError = "Camera hardware unavailable. Use Pick Photo instead."
            }
        }
        providerFuture.addListener(listener, executor)

        onDispose {
            runCatching {
                cameraRef?.cameraControl?.enableTorch(false)
                boundProvider?.unbindAll()
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        ScannerReticleOverlay(
            accent = colorScheme.primary,
            modifier = Modifier.fillMaxSize()
        )

        // Top HUD bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(colorScheme.background.copy(alpha = 0.86f), Color.Transparent)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("vision_close_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_vision_close),
                    tint = colorScheme.onSurface
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.vision_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.primary
                )
                Text(
                    text = cameraError ?: stringResource(R.string.vision_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            IconButton(
                onClick = {
                    torchEnabled = !torchEnabled
                    cameraRef?.cameraControl?.enableTorch(torchEnabled && !useFrontCamera)
                },
                enabled = !useFrontCamera,
                modifier = Modifier.testTag("vision_flash_button")
            ) {
                Icon(
                    imageVector = if (torchEnabled && !useFrontCamera) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    contentDescription = stringResource(R.string.cd_vision_flash),
                    tint = if (torchEnabled && !useFrontCamera) colorScheme.secondary else colorScheme.onSurface
                )
            }
        }

        // Bottom shutter controls
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, colorScheme.background.copy(alpha = 0.92f))
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, colorScheme.outline)
            ) {
                IconButton(
                    onClick = onPickGallery,
                    modifier = Modifier.testTag("vision_gallery_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = stringResource(R.string.cd_vision_gallery),
                        tint = colorScheme.onSurface
                    )
                }
            }

            val captureCd = stringResource(R.string.cd_vision_capture)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(3.dp, colorScheme.primary, CircleShape)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .background(if (isCapturing) colorScheme.secondary else colorScheme.primary)
                    .testTag("vision_capture_button")
                    .semantics { contentDescription = captureCd }
                    .clickable(enabled = !isCapturing && cameraError == null, role = Role.Button) {
                        isCapturing = true
                        val mainExecutor = ContextCompat.getMainExecutor(context)
                        imageCapture.takePicture(
                            mainExecutor,
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bitmap = runCatching {
                                        val raw = image.toBitmap()
                                        val rotation = image.imageInfo.rotationDegrees.toFloat()
                                        if (rotation != 0f) {
                                            val matrix = Matrix().apply { postRotate(rotation) }
                                            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                                        } else {
                                            raw
                                        }
                                    }.getOrNull()
                                    image.close()
                                    isCapturing = false
                                    if (bitmap != null) {
                                        onImageCaptured(bitmap)
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    Log.e(TAG, "Capture failed", exception)
                                    isCapturing = false
                                    cameraError = "Capture failed. Try again or pick a photo."
                                }
                            }
                        )
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, colorScheme.outline)
            ) {
                IconButton(
                    onClick = {
                        torchEnabled = false
                        useFrontCamera = !useFrontCamera
                    },
                    modifier = Modifier.testTag("vision_flip_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.cd_vision_flip),
                        tint = colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannerReticleOverlay(accent: Color, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "reticle")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sweep"
    )

    Canvas(modifier = modifier) {
        val boxSize = size.minDimension * 0.68f
        val left = (size.width - boxSize) / 2f
        val top = (size.height - boxSize) / 2f
        val right = left + boxSize
        val bottom = top + boxSize
        val corner = boxSize * 0.14f
        val stroke = 2.5.dp.toPx()

        // Corner brackets
        drawLine(accent, Offset(left, top), Offset(left + corner, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, top), Offset(left, top + corner), stroke, StrokeCap.Round)

        drawLine(accent, Offset(right, top), Offset(right - corner, top), stroke, StrokeCap.Round)
        drawLine(accent, Offset(right, top), Offset(right, top + corner), stroke, StrokeCap.Round)

        drawLine(accent, Offset(left, bottom), Offset(left + corner, bottom), stroke, StrokeCap.Round)
        drawLine(accent, Offset(left, bottom), Offset(left, bottom - corner), stroke, StrokeCap.Round)

        drawLine(accent, Offset(right, bottom), Offset(right - corner, bottom), stroke, StrokeCap.Round)
        drawLine(accent, Offset(right, bottom), Offset(right, bottom - corner), stroke, StrokeCap.Round)

        // Scanning laser line
        val lineY = top + (boxSize * sweep)
        drawLine(
            brush = Brush.horizontalGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.85f), Color.Transparent),
                startX = left,
                endX = right
            ),
            start = Offset(left + 8.dp.toPx(), lineY),
            end = Offset(right - 8.dp.toPx(), lineY),
            strokeWidth = 2.dp.toPx()
        )
    }
}

@Composable
private fun CameraPermissionGate(
    onGrantCamera: () -> Unit,
    onPickGallery: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("vision_gate_close")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_vision_close),
                    tint = colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.weight(1f))
        HudPanel(
            modifier = Modifier.fillMaxWidth(),
            borderColor = colorScheme.primary.copy(alpha = 0.45f)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(44.dp)
                )
                Text(
                    text = stringResource(R.string.vision_permission_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.vision_permission_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onGrantCamera,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_grant_camera_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(stringResource(R.string.vision_grant_camera))
                }
                OutlinedButton(
                    onClick = onPickGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_gate_gallery_button"),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colorScheme.outline)
                ) {
                    Text(stringResource(R.string.vision_pick_gallery))
                }
            }
        }
        Spacer(Modifier.weight(1f))
    }
}
