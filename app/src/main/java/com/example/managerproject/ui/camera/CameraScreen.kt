package com.example.managerproject.ui.camera

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FlashAuto
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.FlipCameraAndroid
import androidx.compose.material.icons.filled.NoPhotography
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.managerproject.data.photos.PhotoStorage
import java.io.File

/**
 * Camera screen (CameraX).
 *
 * 1. Asks for the CAMERA permission (runtime permission, Android 6+).
 * 2. Shows the live preview (PreviewView) and takes a photo (ImageCapture use case).
 * 3. Shows the photo for review: "Retake" or "Use photo".
 * [onPhotoTaken] receives the absolute path of the saved JPEG.
 */
@Composable
fun CameraScreen(
    onPhotoTaken: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }
    var hasPermission by remember { mutableStateOf(context.hasCameraPermission()) }
    // false until the system dialog has been answered once (so we do not show the "denied" text too early)
    var askedOnce by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasPermission = granted
        askedOnce = true
    }

    // Ask automatically the first time the screen opens
    LaunchedEffect(Unit) {
        if (hasCameraHardware && !hasPermission && !askedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // The user may grant the permission in the system Settings and come back: check again on resume
    LifecycleResumeEffect(Unit) {
        hasPermission = context.hasCameraPermission()
        onPauseOrDispose { }
    }

    Surface(Modifier.fillMaxSize(), color = Color.Black, contentColor = Color.White) {
        when {
            !hasCameraHardware -> MessageScreen(
                title = "No camera",
                text = "This device has no camera, so photos cannot be taken.",
                onBack = onBack,
            )
            hasPermission -> CameraContent(onPhotoTaken = onPhotoTaken, onBack = onBack)
            askedOnce -> MessageScreen(
                title = "Camera permission needed",
                text = "Allow access to the camera to take photos for your cards. " +
                    "If you chose \"Don't allow\" twice, enable it in the app settings.",
                onBack = onBack,
                primaryLabel = "Allow camera",
                onPrimary = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                secondaryLabel = "Open app settings",
                onSecondary = { context.openAppSettings() },
            )
            else -> Unit // the system permission dialog is on screen
        }
    }
}

// ---------- Preview + capture ----------

@Composable
private fun CameraContent(onPhotoTaken: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var flashMode by rememberSaveable { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    /** Path of the photo that is being reviewed (null = live preview). */
    var capturedPath by rememberSaveable { mutableStateOf<String?>(null) }

    // LifecycleCameraController = CameraX's high-level API: it creates the Preview and
    // ImageCapture use cases and starts / stops the camera with the screen's lifecycle.
    val controller = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            imageCaptureMode = ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
            // About Full HD is plenty for a card photo and keeps files small (~0.5 MB)
            imageCaptureResolutionSelector = ResolutionSelector.Builder()
                .setResolutionStrategy(
                    ResolutionStrategy(Size(1920, 1080), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER),
                )
                .build()
        }
    }

    DisposableEffect(lifecycleOwner) {
        controller.bindToLifecycle(lifecycleOwner)
        // Once the camera is ready we can ask which lenses exist
        controller.initializationFuture.addListener(
            { hasFrontCamera = runCatching { controller.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) }.getOrDefault(false) },
            ContextCompat.getMainExecutor(context),
        )
        onDispose { controller.unbind() }
    }
    LaunchedEffect(useFrontCamera) {
        controller.cameraSelector =
            if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
    }
    LaunchedEffect(flashMode) { controller.imageCaptureFlashMode = flashMode }

    fun takePhoto() {
        if (isCapturing) return
        isCapturing = true
        val file = PhotoStorage.newPhotoFile(context)
        controller.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    isCapturing = false
                    capturedPath = file.absolutePath
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    file.delete()
                    Toast.makeText(context, "Could not take the photo", Toast.LENGTH_SHORT).show()
                }
            },
        )
    }

    /** Throw away the reviewed photo and go back to the live preview. */
    fun retake() {
        PhotoStorage.delete(capturedPath)
        capturedPath = null
    }

    // Back while reviewing = Retake, not leave the screen
    BackHandler(enabled = capturedPath != null) { retake() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val landscape = maxWidth > maxHeight
        val reviewPath = capturedPath

        if (reviewPath == null) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        this.controller = controller
                    }
                },
                modifier = Modifier.fillMaxSize().testTag("camera_preview"),
            )
        } else {
            AsyncImage(
                model = File(reviewPath),
                contentDescription = "Photo preview",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Top bar: back (+ flash when previewing)
        Row(
            Modifier.align(Alignment.TopStart).safeDrawingPadding().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(onClick = { if (reviewPath != null) retake(); onBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
        }

        // Controls: bottom in portrait, right side in landscape (closer to the thumbs)
        val controlsAlignment = if (landscape) Alignment.CenterEnd else Alignment.BottomCenter
        Box(Modifier.align(controlsAlignment).safeDrawingPadding().padding(24.dp)) {
            if (reviewPath == null) {
                CaptureControls(
                    landscape = landscape,
                    isCapturing = isCapturing,
                    flashMode = flashMode,
                    showFlip = hasFrontCamera,
                    onFlash = { flashMode = nextFlashMode(flashMode) },
                    onCapture = ::takePhoto,
                    onFlip = { useFrontCamera = !useFrontCamera },
                )
            } else {
                ReviewControls(
                    landscape = landscape,
                    onRetake = ::retake,
                    onUse = { onPhotoTaken(reviewPath) },
                )
            }
        }
    }
}

@Composable
private fun CaptureControls(
    landscape: Boolean,
    isCapturing: Boolean,
    flashMode: Int,
    showFlip: Boolean,
    onFlash: () -> Unit,
    onCapture: () -> Unit,
    onFlip: () -> Unit,
) {
    val flash: @Composable () -> Unit = {
        RoundIconButton(onClick = onFlash) {
            val (icon, label) = when (flashMode) {
                ImageCapture.FLASH_MODE_ON -> Icons.Filled.FlashOn to "Flash on"
                ImageCapture.FLASH_MODE_AUTO -> Icons.Filled.FlashAuto to "Flash auto"
                else -> Icons.Filled.FlashOff to "Flash off"
            }
            Icon(icon, contentDescription = label)
        }
    }
    val shutter: @Composable () -> Unit = { ShutterButton(isCapturing, onCapture) }
    val flip: @Composable () -> Unit = {
        if (showFlip) {
            RoundIconButton(onClick = onFlip) { Icon(Icons.Filled.FlipCameraAndroid, contentDescription = "Switch camera") }
        } else {
            Spacer(Modifier.size(48.dp))
        }
    }
    if (landscape) {
        Column(verticalArrangement = Arrangement.spacedBy(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            flip(); shutter(); flash()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
            flash(); shutter(); flip()
        }
    }
}

/** Big white round button, like the system camera. Shows a spinner while the photo is saved. */
@Composable
private fun ShutterButton(isCapturing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(76.dp).border(4.dp, Color.White, CircleShape).padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (isCapturing) {
            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(40.dp))
        } else {
            IconButton(
                onClick = onClick,
                modifier = Modifier.fillMaxSize().testTag("shutter_button"),
                colors = IconButtonDefaults.iconButtonColors(containerColor = Color.White, contentColor = Color.Black),
            ) {
                Icon(Icons.Filled.PhotoCamera, contentDescription = "Take photo")
            }
        }
    }
}

@Composable
private fun ReviewControls(landscape: Boolean, onRetake: () -> Unit, onUse: () -> Unit) {
    val retake: @Composable () -> Unit = {
        FilledTonalButton(onClick = onRetake) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Text("  Retake")
        }
    }
    val use: @Composable () -> Unit = {
        Button(onClick = onUse, modifier = Modifier.testTag("use_photo")) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Text("  Use photo")
        }
    }
    if (landscape) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { use(); retake() }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { retake(); use() }
    }
}

@Composable
private fun RoundIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    IconButton(
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = Color.Black.copy(alpha = 0.45f),
            contentColor = Color.White,
        ),
        content = content,
    )
}

// ---------- Permission denied / no camera ----------

@Composable
private fun MessageScreen(
    title: String,
    text: String,
    onBack: () -> Unit,
    primaryLabel: String? = null,
    onPrimary: () -> Unit = {},
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            IconButton(onClick = onBack, modifier = Modifier.padding(8.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(
                Modifier.align(Alignment.Center).widthIn(max = 420.dp).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(
                    Icons.Filled.NoPhotography,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(72.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                        .padding(16.dp),
                )
                Spacer(Modifier.height(24.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(24.dp))
                if (primaryLabel != null) {
                    Button(onClick = onPrimary, modifier = Modifier.testTag("allow_camera")) { Text(primaryLabel) }
                }
                if (secondaryLabel != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
            }
        }
    }
}

// ---------- Helpers ----------

private fun nextFlashMode(mode: Int): Int = when (mode) {
    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
    else -> ImageCapture.FLASH_MODE_OFF
}

private fun Context.hasCameraPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

/** Opens this app's page in the system Settings (to enable a permission denied for good). */
private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
