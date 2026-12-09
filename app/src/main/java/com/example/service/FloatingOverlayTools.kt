package com.example.service

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettingsState
import com.example.data.local.FloatingNoteEntity
import com.example.data.repository.HxkRepository
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import kotlinx.coroutines.launch

data class CropResultUiState(
    val isLoading: Boolean = false,
    val mode: CropCaptureMode = CropCaptureMode.TEXT,
    val extractedText: String = "",
    val imageBase64: String? = null,
    val answer: String = "",
    val error: String = ""
)

@Composable
fun FloatingAutoJawabTool(
    repository: HxkRepository,
    autoScanOn: Boolean,
    currentQuestion: String?,
    queuedCount: Int,
    answerText: String,
    isAnswering: Boolean,
    onToggleAutoScan: (Boolean) -> Unit,
    onAnswerCurrent: (String) -> Unit,
    onSkipCurrent: () -> Unit
) {
    val context = LocalContext.current
    val serviceConnected by ScreenScannerBridge.isServiceConnected.collectAsState()
    val a11yEnabled = serviceConnected || ScreenScannerBridge.isAccessibilityEnabledInSettings(context)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("auto jawab soal".lc(), style = MaterialTheme.typography.labelLarge, color = Obsidian)
                Text(
                    text = if (autoScanOn) "scan layar aktif terus menerus".lc() else "mode scan nonaktif".lc(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateGray
                )
            }
            Switch(
                checked = autoScanOn,
                onCheckedChange = { wantOn ->
                    if (wantOn && !a11yEnabled) {
                        ScreenScannerBridge.openAccessibilitySettings(context)
                    } else {
                        onToggleAutoScan(wantOn)
                    }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = Obsidian,
                    uncheckedThumbColor = Obsidian,
                    uncheckedTrackColor = FrostedSurface
                )
            )
        }

        if (!a11yEnabled) {
            Button(
                onClick = { ScreenScannerBridge.openAccessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Obsidian, contentColor = PureWhite)
            ) {
                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("aktifkan izin aksesibilitas".lc())
            }
        } else if (!autoScanOn) {
            Text(
                "nyalakan toggle di atas untuk mulai memindai soal di layar (panel ini otomatis diabaikan saat scan).".lc(),
                style = MaterialTheme.typography.bodySmall,
                color = SlateGray
            )
        } else {
            if (currentQuestion == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PureWhite)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Obsidian, strokeWidth = 2.dp)
                    Text(
                        "memindai layar untuk mencari soal baru...".lc(),
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateGray
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PureWhite)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MonochromeBadge(text = "soal terdeteksi (1/$queuedCount)", filled = true)
                        IconButton(onClick = onSkipCurrent, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "soal berikutnya", tint = Obsidian, modifier = Modifier.size(16.dp))
                        }
                    }
                    Text(currentQuestion.lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
                    Button(
                        onClick = { onAnswerCurrent(currentQuestion) },
                        enabled = !isAnswering,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Obsidian, contentColor = PureWhite)
                    ) {
                        Text(if (isAnswering) "menjawab...".lc() else "jawab".lc())
                    }
                }
            }

            if (answerText.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(PureWhite)
                        .border(1.dp, Obsidian, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MonochromeBadge(text = "jawaban ai", filled = false)
                    Text(answerText.lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
                }
            }
        }
    }
}

@Composable
fun FloatingCropLayarTool(
    cropResult: CropResultUiState,
    onStartCropOverlay: (CropCaptureMode) -> Unit
) {
    val context = LocalContext.current
    val serviceConnected by ScreenScannerBridge.isServiceConnected.collectAsState()
    val a11yEnabled = serviceConnected || ScreenScannerBridge.isAccessibilityEnabledInSettings(context)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("crop layar (text / gambar)".lc(), style = MaterialTheme.typography.labelLarge, color = Obsidian)

        if (!a11yEnabled) {
            Button(
                onClick = { ScreenScannerBridge.openAccessibilitySettings(context) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = Obsidian, contentColor = PureWhite)
            ) {
                Icon(Icons.Rounded.AccessibilityNew, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text("aktifkan aksesibilitas dulu".lc())
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = { onStartCropOverlay(CropCaptureMode.TEXT) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Obsidian, contentColor = PureWhite)
            ) {
                Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("crop text".lc())
            }
            Button(
                onClick = { onStartCropOverlay(CropCaptureMode.IMAGE) },
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(containerColor = Charcoal, contentColor = PureWhite)
            ) {
                Icon(Icons.Rounded.Crop, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("crop gambar".lc())
            }
        }

        if (cropResult.isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Obsidian, strokeWidth = 2.dp)
                Text("memproses hasil crop & menjawab...".lc(), style = MaterialTheme.typography.bodySmall, color = SlateGray)
            }
        }
        if (cropResult.error.isNotBlank()) {
            Text(cropResult.error.lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
        }
        if (!cropResult.imageBase64.isNullOrBlank()) {
            val bmp = remember(cropResult.imageBase64) {
                runCatching {
                    val bytes = Base64.decode(cropResult.imageBase64, Base64.DEFAULT)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }.getOrNull()
            }
            if (bmp != null) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "hasil screenshot crop",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 110.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                )
            }
        }
        if (cropResult.extractedText.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PureWhite)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MonochromeBadge(text = "teks ter-crop", filled = false)
                Text(cropResult.extractedText.lc(), style = MaterialTheme.typography.bodySmall, color = SlateGray)
            }
        }
        if (cropResult.answer.isNotBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(PureWhite)
                    .border(1.dp, Obsidian, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                MonochromeBadge(text = "jawaban ai", filled = true)
                Text(cropResult.answer.lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
            }
        }
    }
}

@Composable
fun FloatingNotesTool(
    notes: List<FloatingNoteEntity>,
    repository: HxkRepository
) {
    val scope = rememberCoroutineScope()
    var showForm by remember { mutableStateOf(false) }
    var titleInput by remember { mutableStateOf("") }
    var contentInput by remember { mutableStateOf("") }
    var expandedNoteId by remember { mutableStateOf<Long?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("catatan (${notes.size})".lc(), style = MaterialTheme.typography.labelLarge, color = Obsidian)
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showForm = !showForm },
                color = Obsidian,
                shape = RoundedCornerShape(10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        if (showForm) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = null,
                        tint = PureWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(if (showForm) "tutup" else "tambah", style = MaterialTheme.typography.labelSmall, color = PureWhite)
                }
            }
        }

        if (showForm) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(PureWhite)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    placeholder = { Text("judul catatan...".lc(), style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedTextField(
                    value = contentInput,
                    onValueChange = { contentInput = it },
                    placeholder = { Text("isi catatan...".lc(), style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Button(
                    onClick = {
                        if (titleInput.isBlank() && contentInput.isBlank()) return@Button
                        val t = titleInput
                        val c = contentInput
                        titleInput = ""
                        contentInput = ""
                        showForm = false
                        scope.launch { repository.addFloatingNote(t, c) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Obsidian, contentColor = PureWhite)
                ) {
                    Text("simpan catatan".lc())
                }
            }
        }

        if (notes.isEmpty()) {
            Text(
                "belum ada catatan. tekan + tambah untuk membuat banyak catatan.".lc(),
                style = MaterialTheme.typography.bodySmall,
                color = SlateGray
            )
        } else {
            notes.forEach { note ->
                val isExpanded = expandedNoteId == note.id
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(PureWhite)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(10.dp))
                        .clickable { expandedNoteId = if (isExpanded) null else note.id }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = note.title.ifBlank { "tanpa judul" }.lc(),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = Obsidian,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { scope.launch { repository.deleteFloatingNote(note.id) } },
                            modifier = Modifier.size(22.dp)
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = "hapus", tint = SlateGray, modifier = Modifier.size(14.dp))
                        }
                    }
                    if (note.content.isNotBlank()) {
                        Text(
                            text = note.content.lc(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Charcoal,
                            maxLines = if (isExpanded) 20 else 2
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingAiBoxCard(
    settings: AppSettingsState,
    repository: HxkRepository,
    stealthAlpha: Float,
    onDragDelta: (Float, Float) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val messages by repository.aiMessagesFlow.collectAsState(initial = emptyList())
    val listState = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Box(
        modifier = Modifier
            .width(320.dp)
            .height(355.dp)
            .alpha(stealthAlpha)
            .shadow(16.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xF5FFFFFF))
            .border(1.dp, Obsidian, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Draggable rectangular title bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Obsidian)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            onDragDelta(drag.x, drag.y)
                        }
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PureWhite, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        Text("ai floating".lc(), style = MaterialTheme.typography.labelLarge, color = PureWhite)
                        Text(settings.selectedModel.lc(), style = MaterialTheme.typography.labelSmall, color = Color(0xFFD4D4D8))
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "tutup ai floating", tint = PureWhite, modifier = Modifier.size(16.dp))
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(FrostedSurface),
                contentPadding = PaddingValues(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            "ketik pertanyaan di bawah untuk chat ai melayang.".lc(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                    }
                }
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "user"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                        verticalAlignment = Alignment.Top
                    ) {
                        if (!isUser) {
                            Image(
                                painter = painterResource(id = R.drawable.img_avatar_kepala),
                                contentDescription = null,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(PureWhite)
                                    .border(1.dp, Obsidian, CircleShape)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isUser) Obsidian else PureWhite)
                                .border(1.dp, if (isUser) Obsidian else HairlineBorder, RoundedCornerShape(12.dp))
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = msg.content.lc(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isUser) PureWhite else Obsidian
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PureWhite)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("tanya ai...".lc(), style = MaterialTheme.typography.bodySmall) },
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Obsidian,
                        unfocusedBorderColor = HairlineBorder,
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = FrostedSurface,
                        cursorColor = Obsidian
                    )
                )
                IconButton(
                    onClick = {
                        if (query.isBlank() || isSending) return@IconButton
                        val prompt = query
                        query = ""
                        isSending = true
                        scope.launch {
                            repository.sendAiPrompt(prompt)
                            isSending = false
                        }
                    },
                    enabled = !isSending,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Obsidian)
                ) {
                    if (isSending) {
                        CircularProgressIndicator(modifier = Modifier.size(15.dp), color = PureWhite, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "kirim", tint = PureWhite, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun FloatingCalculatorTool() {
    var display by remember { mutableStateOf("0") }
    var firstOperand by remember { mutableStateOf<Double?>(null) }
    var pendingOp by remember { mutableStateOf<String?>(null) }
    var resetOnNextDigit by remember { mutableStateOf(false) }

    fun pressDigit(d: String) {
        display = if (display == "0" || resetOnNextDigit) {
            resetOnNextDigit = false
            d
        } else {
            display + d
        }
    }

    fun evaluate() {
        val a = firstOperand ?: return
        val b = display.toDoubleOrNull() ?: return
        val result = when (pendingOp) {
            "+" -> a + b
            "-" -> a - b
            "×" -> a * b
            "÷" -> if (b == 0.0) Double.NaN else a / b
            else -> b
        }
        display = if (result.isNaN()) "error"
        else if (result % 1.0 == 0.0) result.toLong().toString()
        else "%.4f".format(result).trimEnd('0').trimEnd('.')
        firstOperand = null
        pendingOp = null
        resetOnNextDigit = true
    }

    fun pressOp(op: String) {
        firstOperand = display.toDoubleOrNull()
        pendingOp = op
        resetOnNextDigit = true
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(PureWhite)
                .border(1.dp, HairlineBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(display, style = MaterialTheme.typography.titleLarge, color = Obsidian)
        }
        val rows = listOf(
            listOf("7", "8", "9", "÷"),
            listOf("4", "5", "6", "×"),
            listOf("1", "2", "3", "-"),
            listOf("c", "0", "=", "+")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                row.forEach { key ->
                    val isOp = key in listOf("÷", "×", "-", "+", "=", "c")
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                when (key) {
                                    "c" -> {
                                        display = "0"
                                        firstOperand = null
                                        pendingOp = null
                                    }
                                    "=" -> evaluate()
                                    "+", "-", "×", "÷" -> pressOp(key)
                                    else -> pressDigit(key)
                                }
                            },
                        color = if (isOp) Obsidian else PureWhite,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = key,
                                color = if (isOp) PureWhite else Obsidian,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
