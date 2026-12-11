package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ocr.ExtractedReceiptData
import com.example.ui.AiChatMessage
import com.example.ui.VezoraUiState
import com.example.ui.components.GoldPrimaryButton
import com.example.ui.components.VezoraCard
import com.example.ui.theme.LocalVezoraColors
import com.example.util.DateUtils
import com.example.util.MoneyUtils
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerScreen(
    state: VezoraUiState,
    extractedReceipt: ExtractedReceiptData?,
    isScanning: Boolean,
    onScanUri: (Uri) -> Unit,
    onScanFile: (File) -> Unit,
    onClearReceipt: () -> Unit,
    onConfirmScannedExpense: (merchant: String, amountCentavos: Long, dateMillis: Long, imagePath: String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val vezoraColors = LocalVezoraColors.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var showCameraPreview by remember { mutableStateOf(false) }

    val cameraPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
        if (granted) showCameraPreview = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onScanUri(uri)
    }

    val imageCapture = remember { ImageCapture.Builder().build() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Receipt Scanner", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    GoldPrimaryButton(
                        text = if (showCameraPreview) "Hide Camera" else "Camera Scan",
                        icon = Icons.Default.CameraAlt,
                        modifier = Modifier.weight(1f).testTag("scan_camera_button"),
                        onClick = {
                            if (hasCameraPermission) {
                                showCameraPreview = !showCameraPreview
                            } else {
                                cameraPermLauncher.launch(Manifest.permission.CAMERA)
                            }
                        }
                    )
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("scan_gallery_button")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pick Photo")
                    }
                }
            }

            if (showCameraPreview && hasCameraPermission) {
                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth()) {
                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        provider.unbindAll()
                                        provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture
                                        )
                                    } catch (e: Exception) {
                                        Log.e("VezoraCamera", "Camera bind failed", e)
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Spacer(Modifier.height(10.dp))
                        GoldPrimaryButton(
                            text = "Capture & Extract Receipt",
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                                val outFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                imageCapture.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            showCameraPreview = false
                                            onScanFile(outFile)
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            Log.e("VezoraCamera", "Capture failed", exception)
                                        }
                                    }
                                )
                            }
                        )
                    }
                }
            }

            if (isScanning) {
                item {
                    VezoraCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = vezoraColors.goldPrimary)
                            Text("Running on-device receipt text recognition...")
                        }
                    }
                }
            }

            extractedReceipt?.let { receipt ->
                item {
                    ScannedReceiptReviewCard(
                        receipt = receipt,
                        onDiscard = onClearReceipt,
                        onSave = { merchant, amt, dateMillis ->
                            onConfirmScannedExpense(merchant, amt, dateMillis, receipt.localImagePath)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScannedReceiptReviewCard(
    receipt: ExtractedReceiptData,
    onDiscard: () -> Unit,
    onSave: (String, Long, Long) -> Unit
) {
    var merchant by remember(receipt) { mutableStateOf(receipt.merchantName) }
    var amountText by remember(receipt) {
        mutableStateOf(receipt.amountCentavos?.let { MoneyUtils.formatEditableAmount(it) } ?: "")
    }
    val dateMillis = receipt.dateMillis ?: System.currentTimeMillis()
    var error by remember { mutableStateOf<String?>(null) }

    VezoraCard(modifier = Modifier.fillMaxWidth(), highlightGoldBorder = true) {
        Text("Extracted Receipt Fields", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("Merchant") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; error = null },
            label = { Text("Amount (₱ PHP)") },
            prefix = { Text("₱ ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
        Text("Detected Date: ${DateUtils.formatDate(dateMillis)}", style = MaterialTheme.typography.bodyMedium)
        error?.let { Text(it, color = LocalVezoraColors.current.expense) }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDiscard, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Clear") }
            GoldPrimaryButton(
                text = "Confirm Expense",
                modifier = Modifier.weight(1f),
                onClick = {
                    val centavos = MoneyUtils.parseToCentavos(amountText)
                    if (centavos == null || centavos <= 0L) {
                        error = "Confirm a valid positive ₱ amount."
                        return@GoldPrimaryButton
                    }
                    onSave(merchant.trim().ifEmpty { "Scanned Receipt" }, centavos, dateMillis)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiMoneyAssistantScreen(
    state: VezoraUiState,
    messages: List<AiChatMessage>,
    onSendMessage: (question: String, useCloudGemini: Boolean) -> Unit,
    onBack: () -> Unit
) {
    val vezoraColors = LocalVezoraColors.current
    var useCloudGemini by remember { mutableStateOf(false) }
    var inputText by remember { mutableStateOf("") }

    val quickPrompts = listOf(
        "Summarize my spending this month",
        "Check my budgets",
        "How are my savings goals?",
        "Check upcoming bills"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Money Assistant", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Mode selector + transparent disclosure
            VezoraCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (useCloudGemini) "Cloud Gemini AI Mode" else "Offline Ledger Analyst",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (useCloudGemini) {
                                "Optional Cloud Gemini AI (free app access; external cloud services carry service/rate limits). Sends anonymized ₱ summary."
                            } else {
                                "100% offline deterministic analysis from your Room ledger. Zero internet required."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = useCloudGemini,
                        onCheckedChange = { enabled -> useCloudGemini = enabled },
                        modifier = Modifier.testTag("ai_cloud_toggle")
                    )
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(quickPrompts) { prompt ->
                    AssistChip(
                        onClick = { onSendMessage(prompt, useCloudGemini) },
                        label = { Text(prompt) }
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        VezoraCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Ask about your cash flow, category spending, budget alerts, ₱ savings milestones, or affordability.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (msg.isUser) vezoraColors.goldPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = msg.text,
                                        color = if (msg.isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!msg.isUser) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = if (msg.isCloudAi) "Cloud Gemini" else "On-Device",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = vezoraColors.goldPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask VEZORA about your finances...") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input")
                )
                IconButton(
                    onClick = {
                        val q = inputText.trim()
                        if (q.isNotEmpty()) {
                            onSendMessage(q, useCloudGemini)
                            inputText = ""
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("ai_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send prompt", tint = vezoraColors.goldPrimary)
                }
            }
        }
    }
}
