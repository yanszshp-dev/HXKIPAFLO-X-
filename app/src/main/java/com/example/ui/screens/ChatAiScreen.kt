package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.AiMessageEntity
import com.example.data.local.AppSettingsState
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.ui.viewmodel.ChatAiUiState
import com.example.util.FileTextExtractor

@Composable
fun ChatAiScreen(
    messages: List<AiMessageEntity>,
    uiState: ChatAiUiState,
    settings: AppSettingsState,
    onSelectModel: (String) -> Unit,
    onSendPrompt: (String) -> Unit,
    onRetryError: (Long) -> Unit,
    onAttachDocument: (android.net.Uri) -> Unit,
    onAttachImage: (android.net.Uri) -> Unit,
    onAttachCameraBitmapBase64: (String) -> Unit,
    onClearPendingAttachments: () -> Unit,
    onOnboardingDone: () -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var promptText by remember { mutableStateOf("") }
    var modelMenuOpen by remember { mutableStateOf(false) }
    var showOnboardingDialog by remember { mutableStateOf(false) }
    var pendingActionAfterOnboarding by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { onAttachDocument(it) }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onAttachImage(it) }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            onAttachCameraBitmapBase64(FileTextExtractor.encodeBitmapToBase64(bitmap))
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        }
    }

    fun launchActionWithOnboarding(action: String) {
        if (!settings.chatOnboardingDone) {
            pendingActionAfterOnboarding = action
            showOnboardingDialog = true
        } else {
            when (action) {
                "file" -> filePicker.launch(
                    arrayOf(
                        "text/plain",
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                    )
                )
                "photo" -> photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
                "camera" -> {
                    val hasCam = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.CAMERA
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasCam) cameraPreviewLauncher.launch(null)
                    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        }
    }

    if (showOnboardingDialog) {
        AlertDialog(
            onDismissRequest = { showOnboardingDialog = false },
            containerColor = PureWhite,
            title = { Text("izin lampiran & kamera".lc(), color = Obsidian) },
            text = {
                Text(
                    "untuk membaca dokumen (.txt/.pdf/.docx) atau mengirim gambar ke ai, aplikasi memakai android photo picker & pemilih dokumen aman (serta kamera bila anda memotret langsung).".lc(),
                    color = Charcoal
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOnboardingDialog = false
                        onOnboardingDone()
                        val act = pendingActionAfterOnboarding
                        pendingActionAfterOnboarding = null
                        if (act != null) launchActionWithOnboarding(act)
                    }
                ) {
                    Text("lanjutkan".lc(), color = Obsidian)
                }
            },
            dismissButton = {
                TextButton(onClick = { showOnboardingDialog = false }) {
                    Text("batal".lc(), color = SlateGray)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(bottom = 86.dp)
    ) {
        // Model Dropdown Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = FrostedSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { modelMenuOpen = true }
                        .testTag("ai_model_dropdown")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = settings.selectedModel.lc(),
                            style = MaterialTheme.typography.labelLarge,
                            color = Obsidian
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = "pilih model",
                            tint = Obsidian,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = modelMenuOpen,
                    onDismissRequest = { modelMenuOpen = false },
                    modifier = Modifier.background(PureWhite)
                ) {
                    settings.availableModels.forEach { model ->
                        DropdownMenuItem(
                            text = { Text(model.lc(), color = Obsidian) },
                            onClick = {
                                modelMenuOpen = false
                                onSelectModel(model)
                            }
                        )
                    }
                }
            }

            IconButton(onClick = onClearChat) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = "bersihkan chat",
                    tint = SlateGray
                )
            }
        }

        if (uiState.isSending) {
            LinearProgressIndicator(
                color = Obsidian,
                trackColor = FrostedSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(2.dp)
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_avatar_kepala),
                                contentDescription = "avatar ai",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, Obsidian, CircleShape)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "hxk ai siap eksekusi.".lc(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Obsidian
                                )
                                Text(
                                    text = "kirim pertanyaan, file (.txt/.pdf/.docx), atau foto untuk analisa langsung.".lc(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateGray
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                AiChatBubble(
                    message = msg,
                    onRetry = { onRetryError(msg.id) }
                )
            }
        }

        // Pending attachment preview
        if (uiState.pendingFileName != null || uiState.pendingImageBase64 != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FrostedSurface)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        uiState.pendingFileName?.let { append("file: $it  ") }
                        if (uiState.pendingImageBase64 != null) append("foto siap dikirim")
                    }.lc(),
                    style = MaterialTheme.typography.labelMedium,
                    color = Obsidian
                )
                IconButton(onClick = onClearPendingAttachments, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "hapus lampiran", tint = Obsidian, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Composer Bar
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { launchActionWithOnboarding("file") }) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = "lampirkan dokumen", tint = Obsidian)
                }
                IconButton(onClick = { launchActionWithOnboarding("photo") }) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "lampirkan foto", tint = Obsidian)
                }
                IconButton(onClick = { launchActionWithOnboarding("camera") }) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "ambil foto kamera", tint = Obsidian)
                }
                OutlinedTextField(
                    value = promptText,
                    onValueChange = { promptText = it },
                    placeholder = { Text("tanya ai...".lc(), style = MaterialTheme.typography.bodyMedium) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = PureWhite,
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        cursorColor = Obsidian
                    )
                )
                IconButton(
                    onClick = {
                        val toSend = promptText
                        promptText = ""
                        onSendPrompt(toSend)
                    },
                    enabled = !uiState.isSending,
                    modifier = Modifier
                        .testTag("ai_send_button")
                        .clip(CircleShape)
                        .background(Obsidian)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "kirim ke ai",
                        tint = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    message: AiMessageEntity,
    onRetry: () -> Unit
) {
    val isUser = message.role == "user"
    val isError = message.role == "error"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isUser) {
            Image(
                painter = painterResource(id = R.drawable.img_avatar_kepala),
                contentDescription = "avatar ai",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, Obsidian, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 285.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isUser) 20.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 20.dp
                    )
                )
                .background(
                    when {
                        isUser -> Obsidian
                        isError -> FrostedSurface
                        else -> PureWhite
                    }
                )
                .border(
                    width = 1.dp,
                    color = if (isUser) Obsidian else HairlineBorder,
                    shape = RoundedCornerShape(
                        topStart = 20.dp,
                        topEnd = 20.dp,
                        bottomStart = if (isUser) 20.dp else 6.dp,
                        bottomEnd = if (isUser) 6.dp else 20.dp
                    )
                )
                .padding(12.dp)
        ) {
            if (!message.attachmentName.isNullOrBlank()) {
                MonochromeBadge(text = "file: ${message.attachmentName}", filled = !isUser)
                Spacer(Modifier.height(6.dp))
            }
            if (!message.imageBase64.isNullOrBlank()) {
                val bmp = remember(message.imageBase64) {
                    runCatching {
                        val bytes = Base64.decode(message.imageBase64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull()
                }
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "gambar lampiran",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            Text(
                text = message.content.lc(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) PureWhite else Obsidian
            )

            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = message.model.lc(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isUser) Color(0xFFB4B4BC) else SlateGray
                )
                if (isError) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Obsidian)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "retry",
                            tint = PureWhite,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("retry", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                    }
                }
            }
        }

        if (isUser) {
            Spacer(Modifier.width(8.dp))
            Image(
                painter = painterResource(id = R.drawable.img_avatar_kepala),
                contentDescription = "avatar user",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .border(1.dp, HairlineBorder, CircleShape)
            )
        }
    }
}
