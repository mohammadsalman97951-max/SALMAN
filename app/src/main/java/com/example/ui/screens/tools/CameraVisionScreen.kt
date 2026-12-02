package com.example.ui.screens.tools

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.service.CameraService
import com.example.ui.components.NebulaCard
import com.example.ui.components.YesminHeaderBar
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.LuminousCyan
import com.example.ui.theme.NebulaBorder
import com.example.ui.theme.NebulaElevated
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AiTaskState

@Composable
fun CameraVisionScreen(
    cameraService: CameraService,
    capturedBitmap: Bitmap?,
    visionState: AiTaskState,
    onBitmapCaptured: (Bitmap?) -> Unit,
    onPickPhotoUri: (android.net.Uri) -> Unit,
    onAnalyzePhoto: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var useFrontCamera by rememberSaveable { mutableStateOf(false) }
    var flashOn by rememberSaveable { mutableStateOf(false) }
    var questionText by rememberSaveable { mutableStateOf("") }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var activeCamera by remember { mutableStateOf<Camera?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onPickPhotoUri(it) }
    }

    val quickVisionPrompts = listOf(
        "What is written in this document? Explain clearly.",
        "Read this vehicle number plate.",
        "Is this document an insurance paper or RC?",
        "Read and summarize this letter in simple English.",
        "Explain this photograph in detail."
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        YesminHeaderBar(
            title = "Camera & Gemini Vision",
            subtitle = "Scan photos, number plates, letters & documents",
            showBack = true,
            onBack = onBack
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                if (capturedBitmap != null) {
                    NebulaCard {
                        Image(
                            bitmap = capturedBitmap.asImageBitmap(),
                            contentDescription = "Captured or selected photo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onBitmapCaptured(null) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Refresh, null, tint = LuminousCyan)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retake Photo", color = TextPrimary)
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.PhotoLibrary, null, tint = ElectricViolet)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Gallery", color = TextPrimary)
                            }
                        }
                    }
                } else if (hasCameraPermission) {
                    NebulaCard {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(270.dp)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            val previewView = remember { PreviewView(context) }

                            DisposableEffect(useFrontCamera, lifecycleOwner) {
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
                                val executor = ContextCompat.getMainExecutor(context)
                                cameraProviderFuture.addListener({
                                    runCatching {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val capture = ImageCapture.Builder()
                                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                            .build()
                                        imageCapture = capture

                                        val selector = if (useFrontCamera) {
                                            CameraSelector.DEFAULT_FRONT_CAMERA
                                        } else {
                                            CameraSelector.DEFAULT_BACK_CAMERA
                                        }

                                        provider.unbindAll()
                                        val cam = provider.bindToLifecycle(
                                            lifecycleOwner,
                                            selector,
                                            preview,
                                            capture
                                        )
                                        activeCamera = cam
                                        cam.cameraControl.enableTorch(flashOn && !useFrontCamera)
                                    }
                                }, executor)

                                onDispose {
                                    runCatching { cameraProviderFuture.get().unbindAll() }
                                }
                            }

                            AndroidView(
                                factory = { previewView },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilledIconButton(
                                onClick = {
                                    flashOn = !flashOn
                                    activeCamera?.cameraControl?.enableTorch(flashOn && !useFrontCamera)
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = NebulaElevated),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (flashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                    contentDescription = "Toggle flashlight",
                                    tint = if (flashOn) LuminousCyan else TextSecondary
                                )
                            }

                            Button(
                                onClick = {
                                    val capture = imageCapture ?: return@Button
                                    capture.takePicture(
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageCapturedCallback() {
                                            override fun onCaptureSuccess(image: ImageProxy) {
                                                val bmp = cameraService.imageProxyToBitmap(image)
                                                if (bmp != null) onBitmapCaptured(bmp)
                                            }

                                            override fun onError(exception: ImageCaptureException) {}
                                        }
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = LuminousCyan),
                                modifier = Modifier.testTag("capture_photo_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, null, tint = ObsidianBlack)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Take Photo", color = ObsidianBlack)
                            }

                            FilledIconButton(
                                onClick = { useFrontCamera = !useFrontCamera },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = NebulaElevated),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Cameraswitch,
                                    contentDescription = "Switch camera",
                                    tint = ElectricViolet
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, null, tint = LuminousCyan)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Choose Photo from Gallery (Photo Picker)", color = TextPrimary)
                        }
                    }
                } else {
                    NebulaCard {
                        Text("Camera Permission", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Grant Camera permission to scan documents, number plates, or photos. You can also choose a photo from Gallery using the Photo Picker without Camera permission.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Enable Camera")
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Choose from Gallery", color = LuminousCyan)
                            }
                        }
                    }
                }
            }

            // Quick Vision Presets & Question
            item {
                NebulaCard {
                    Text("What do you want to ask about this photo?", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickVisionPrompts) { preset ->
                            AssistChip(
                                onClick = {
                                    questionText = preset
                                    onAnalyzePhoto(preset)
                                },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = questionText,
                        onValueChange = { questionText = it },
                        placeholder = { Text("e.g. What is written on this paper? Summarize it.", color = TextMuted) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = LuminousCyan,
                            unfocusedBorderColor = NebulaBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onAnalyzePhoto(questionText) },
                        enabled = capturedBitmap != null && visionState !is AiTaskState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricViolet),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("analyze_vision_button")
                    ) {
                        Icon(Icons.Filled.SmartToy, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Analyze with Gemini Vision")
                    }
                }
            }

            // Result Card
            item {
                when (visionState) {
                    is AiTaskState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(12.dp)) {
                            CircularProgressIndicator(color = LuminousCyan, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Yesmin is reading the image...", color = TextSecondary)
                        }
                    }
                    is AiTaskState.Success -> {
                        NebulaCard(borderColor = LuminousCyan) {
                            Text("Yesmin Vision Result:", style = MaterialTheme.typography.titleMedium, color = LuminousCyan)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(visionState.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        }
                    }
                    is AiTaskState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = CoralError.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, CoralError)
                        ) {
                            Text(visionState.message, color = TextPrimary, modifier = Modifier.padding(12.dp))
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}
