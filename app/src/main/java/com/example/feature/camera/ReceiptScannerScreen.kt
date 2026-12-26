package com.example.feature.camera

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.ai.RdAiParsedDraft
import com.example.core.ai.RdAiUiState
import com.example.core.ai.ReceiptImageMath
import com.example.core.design.RdAiThinkingBubble
import com.example.core.domain.WorkspaceSnapshot
import com.example.feature.ai.RdAiConsentCard
import com.example.feature.ai.RdAiDraftCard
import com.example.ui.theme.ForestInk
import com.example.ui.theme.RdLime
import com.example.ui.theme.RdMint
import com.example.ui.theme.RdNegative
import com.example.ui.theme.RdNegativeContainer
import com.example.ui.theme.RdPaper
import com.example.ui.theme.RdWarning
import com.example.ui.theme.RdWarningContainer
import java.io.File

private const val TAG = "ReceiptScanner"

/**
 * Real CameraX receipt scanner paired with zero-permission Android Photo Picker fallback.
 * Captured receipts are resized in memory, reviewed by the user BEFORE scanning,
 * and parsed into editable drafts (never auto-posted to the ledger).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerScreen(
    aiState: RdAiUiState,
    snapshot: WorkspaceSnapshot?,
    isDemoMode: Boolean,
    consentAccepted: Boolean,
    shareAggregateSummary: Boolean,
    redactedPayloadPreview: String,
    onAcceptConsent: (Boolean) -> Unit,
    onScanBitmap: (Bitmap) -> Unit,
    onUpdateDraft: (RdAiParsedDraft) -> Unit,
    onSaveDraft: (RdAiParsedDraft) -> Unit,
    onDismissDraft: (String) -> Unit,
    onClearResults: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var captureError by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) {
            captureError = "Izin kamera belum aktif. Kamu tetap dapat memilih foto struk dari galeri."
        } else {
            captureError = null
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val decoded = decodeResizedBitmapFromUri(context, uri)
            if (decoded != null) {
                captureError = null
                onClearResults()
                capturedBitmap = decoded
            } else {
                captureError = "Foto tidak dapat dibuka. Silakan pilih gambar lain."
            }
        }
    }

    fun launchGallery() {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    // 1) Review captured/picked receipt & parsed draft cards
    val previewBmp = capturedBitmap
    if (previewBmp != null) {
        Scaffold(
            containerColor = RdPaper,
            topBar = {
                TopAppBar(
                    title = { Text("Tinjau Foto Struk") },
                    navigationIcon = {
                        IconButton(onClick = {
                            capturedBitmap = null
                            onClearResults()
                        }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Ambil ulang foto")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 8.dp,
                    bottom = innerPadding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Image(
                        bitmap = previewBmp.asImageBitmap(),
                        contentDescription = "Pratinjau foto struk",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black.copy(alpha = 0.06f))
                    )
                }

                if (!consentAccepted) {
                    item {
                        RdAiConsentCard(
                            shareSummaryDefault = shareAggregateSummary,
                            redactedPayloadPreview = redactedPayloadPreview,
                            onAccept = onAcceptConsent
                        )
                    }
                } else {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    capturedBitmap = null
                                    onClearResults()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ulangi")
                            }
                            Button(
                                onClick = { onScanBitmap(previewBmp) },
                                enabled = !aiState.isGenerating,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(48.dp)
                                    .testTag("scanner_read_receipt_button")
                            ) {
                                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (aiState.drafts.isEmpty()) "Baca Struk" else "Baca Ulang")
                            }
                        }
                    }
                }

                if (aiState.isGenerating) {
                    item {
                        RdAiThinkingBubble(statusText = "Membaca detail foto struk…")
                    }
                }

                if (aiState.errorMessage != null) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RdNegativeContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = RdNegative)
                                Text(aiState.errorMessage, style = MaterialTheme.typography.bodySmall, color = ForestInk)
                            }
                        }
                    }
                }

                if (!aiState.draftSummary.isNullOrBlank()) {
                    item {
                        Text(
                            text = aiState.draftSummary,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = ForestInk
                        )
                    }
                }

                if (aiState.draftWarnings.isNotEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = RdWarningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Perlu diperiksa kembali:", style = MaterialTheme.typography.labelLarge, color = RdWarning)
                                aiState.draftWarnings.forEach { w ->
                                    Text("• $w", style = MaterialTheme.typography.bodySmall, color = ForestInk)
                                }
                            }
                        }
                    }
                }

                items(aiState.drafts, key = { it.id }) { draft ->
                    RdAiDraftCard(
                        draft = draft,
                        snapshot = snapshot,
                        isDemoMode = isDemoMode,
                        onChange = onUpdateDraft,
                        onSave = onSaveDraft,
                        onDismiss = { onDismissDraft(draft.id) }
                    )
                }
            }
        }
        return
    }

    // 2) Live CameraX viewfinder when permission granted
    if (hasCameraPermission) {
        LiveCameraXViewfinder(
            captureError = captureError,
            onBack = onBack,
            onPickGallery = { launchGallery() },
            onCaptured = { bmp ->
                captureError = null
                onClearResults()
                capturedBitmap = bmp
            },
            onError = { msg -> captureError = msg }
        )
        return
    }

    // 3) Permission request / zero-permission gallery fallback screen
    Scaffold(
        containerColor = RdPaper,
        topBar = {
            TopAppBar(
                title = { Text("Scan Struk") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = RdPaper)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .background(RdLime.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.CameraAlt,
                    contentDescription = null,
                    tint = ForestInk,
                    modifier = Modifier.size(38.dp)
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Foto struk atau pilih dari galeri",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = ForestInk,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Kamera hanya aktif saat layar ini dibuka. Hasil pemindaian berupa draf yang dapat kamu periksa sebelum disimpan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (captureError != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = captureError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = RdNegative,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("scanner_grant_camera_button")
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Buka Kamera")
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { launchGallery() },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("scanner_pick_gallery_button")
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Pilih Foto dari Galeri")
            }
        }
    }
}

@Composable
private fun LiveCameraXViewfinder(
    captureError: String?,
    onBack: () -> Unit,
    onPickGallery: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var torchEnabled by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var provider: ProcessCameraProvider? = null
        cameraProviderFuture.addListener({
            runCatching {
                provider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                provider?.unbindAll()
                val camera = provider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture
                )
                boundCamera = camera
            }.onFailure { e ->
                Log.e(TAG, "CameraX bind failed", e)
                onError("Kamera belum siap di perangkat ini. Kamu bisa pilih foto dari galeri.")
            }
        }, executor)

        onDispose {
            runCatching { provider?.unbindAll() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle framing guide box for receipt alignment
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.80f)
                .height(340.dp)
                .border(2.dp, RdLime.copy(alpha = 0.78f), RoundedCornerShape(18.dp))
        )

        // Top controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilledIconButton(
                onClick = onBack,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.Black.copy(alpha = 0.45f),
                    contentColor = Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Tutup kamera")
            }

            Text(
                text = "Arahkan ke Struk",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )

            FilledIconButton(
                onClick = {
                    val cam = boundCamera
                    if (cam != null && cam.cameraInfo.hasFlashUnit()) {
                        torchEnabled = !torchEnabled
                        cam.cameraControl.enableTorch(torchEnabled)
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (torchEnabled) RdLime else Color.Black.copy(alpha = 0.45f),
                    contentColor = if (torchEnabled) ForestInk else Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                    contentDescription = if (torchEnabled) "Matikan lampu" else "Nyalakan lampu"
                )
            }
        }

        if (captureError != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = RdNegativeContainer,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 68.dp, start = 20.dp, end = 20.dp)
            ) {
                Text(
                    text = captureError,
                    style = MaterialTheme.typography.bodySmall,
                    color = RdNegative,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom shutter bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.42f))
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            FilledIconButton(
                onClick = onPickGallery,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = Color.White.copy(alpha = 0.2f),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .size(48.dp)
                    .testTag("camera_gallery_button")
            ) {
                Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pilih foto dari galeri")
            }

            Button(
                onClick = {
                    if (isCapturing) return@Button
                    isCapturing = true
                    val tempFile = File(context.cacheDir, "receipt_tmp_${System.currentTimeMillis()}.jpg")
                    val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
                    imageCapture.takePicture(
                        outputOptions,
                        ContextCompat.getMainExecutor(context),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                val bmp = decodeAndRotateTempFile(tempFile)
                                runCatching { tempFile.delete() }
                                isCapturing = false
                                if (bmp != null) {
                                    onCaptured(bmp)
                                } else {
                                    onError("Gagal memproses foto struk. Coba ulangi.")
                                }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                runCatching { tempFile.delete() }
                                isCapturing = false
                                Log.e(TAG, "Capture failed", exception)
                                onError("Gagal mengambil foto: ${exception.message ?: "kesalahan kamera"}")
                            }
                        }
                    )
                },
                enabled = !isCapturing,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RdLime,
                    contentColor = ForestInk
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .size(72.dp)
                    .border(4.dp, Color.White, CircleShape)
                    .testTag("camera_shutter_button")
            ) {
                Icon(Icons.Filled.CameraAlt, contentDescription = "Ambil foto struk", modifier = Modifier.size(30.dp))
            }

            Spacer(Modifier.size(48.dp))
        }
    }
}

private fun decodeAndRotateTempFile(file: File): Bitmap? = runCatching {
    val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
    val exif = runCatching { ExifInterface(file.absolutePath) }.getOrNull()
    val orientation = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ?: ExifInterface.ORIENTATION_NORMAL
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }
    val rotated = if (degrees != 0f) {
        val matrix = Matrix().apply { postRotate(degrees) }
        Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    } else raw
    val (tw, th) = ReceiptImageMath.computeScaledSize(rotated.width, rotated.height, 1280)
    if (tw != rotated.width || th != rotated.height) Bitmap.createScaledBitmap(rotated, tw, th, true) else rotated
}.getOrNull()

private fun decodeResizedBitmapFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
    val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } ?: return null
    val (tw, th) = ReceiptImageMath.computeScaledSize(raw.width, raw.height, 1280)
    if (tw != raw.width || th != raw.height) Bitmap.createScaledBitmap(raw, tw, th, true) else raw
}.getOrNull()
