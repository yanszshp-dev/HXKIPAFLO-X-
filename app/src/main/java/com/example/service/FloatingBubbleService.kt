package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ReplyAll
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import coil.compose.AsyncImage
import com.example.HxkipafloxApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppSettingsState
import com.example.data.local.FloatingNoteEntity
import com.example.data.repository.HxkRepository
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HxkipafloxTheme
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.util.FileTextExtractor
import com.example.util.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class OverlayFeature {
    NONE,
    AUTO_JAWAB,
    CROP_LAYAR,
    KALKULATOR,
    CATATAN
}

class FloatingBubbleService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private lateinit var windowManager: WindowManager
    private var overlayView: ComposeView? = null
    private var cropOverlayView: ComposeView? = null
    private lateinit var windowLayoutParams: WindowManager.LayoutParams

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        NotificationHelper.ensureChannels(this)
        startForeground(101, createForegroundNotification())

        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        windowLayoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 260
        }

        val repo = (application as HxkipafloxApp).repository
        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setContent {
                HxkipafloxTheme {
                    FloatingBubbleRoot(
                        repository = repo,
                        onDragDelta = { dx, dy ->
                            windowLayoutParams.x += dx.roundToInt()
                            windowLayoutParams.y += dy.roundToInt()
                            runCatching { windowManager.updateViewLayout(this, windowLayoutParams) }
                        },
                        onFocusableChanged = { needsKeyboard ->
                            val newFlags = if (needsKeyboard) {
                                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            } else {
                                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                            }
                            if (windowLayoutParams.flags != newFlags) {
                                windowLayoutParams.flags = newFlags
                                runCatching { windowManager.updateViewLayout(this, windowLayoutParams) }
                            }
                        },
                        onLaunchCropOverlay = { mode, onCropDone ->
                            showCropOverlay(overlayType, mode, onCropDone)
                        }
                    )
                }
            }
        }

        overlayView = composeView
        runCatching { windowManager.addView(composeView, windowLayoutParams) }
    }

    private fun showCropOverlay(
        overlayType: Int,
        initialMode: CropCaptureMode,
        onCropDone: (Rect?, CropCaptureMode) -> Unit
    ) {
        dismissCropOverlay()
        overlayView?.visibility = View.INVISIBLE

        val cropParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )

        val cropView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingBubbleService)
            setViewTreeViewModelStoreOwner(this@FloatingBubbleService)
            setViewTreeSavedStateRegistryOwner(this@FloatingBubbleService)
            setContent {
                HxkipafloxTheme {
                    FloatingCropOverlayContent(
                        initialMode = initialMode,
                        onCancel = {
                            dismissCropOverlay()
                            overlayView?.visibility = View.VISIBLE
                            onCropDone(null, initialMode)
                        },
                        onConfirmCrop = { rect, chosenMode ->
                            dismissCropOverlay()
                            if (chosenMode == CropCaptureMode.TEXT) {
                                overlayView?.visibility = View.VISIBLE
                            }
                            onCropDone(rect, chosenMode)
                        }
                    )
                }
            }
        }
        cropOverlayView = cropView
        runCatching { windowManager.addView(cropView, cropParams) }
    }

    internal fun setMainOverlayVisible(visible: Boolean) {
        overlayView?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
    }

    private fun dismissCropOverlay() {
        cropOverlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        cropOverlayView = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        ScreenScannerBridge.setAutoScanEnabled(false)
        dismissCropOverlay()
        overlayView?.let {
            runCatching { windowManager.removeView(it) }
        }
        overlayView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createForegroundNotification(): Notification {
        val pi = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, NotificationHelper.CHANNEL_OVERLAY)
            .setSmallIcon(R.drawable.ic_hxk_logo)
            .setContentTitle("hxkipaflox bubble aktif")
            .setContentText("matikan overlay melalui toggle di dashboard.")
            .setOngoing(true)
            .setContentIntent(pi)
            .build()
    }
}

@Composable
private fun FloatingBubbleService.FloatingBubbleRoot(
    repository: HxkRepository,
    onDragDelta: (Float, Float) -> Unit,
    onFocusableChanged: (Boolean) -> Unit,
    onLaunchCropOverlay: (CropCaptureMode, (Rect?, CropCaptureMode) -> Unit) -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by repository.settingsFlow.collectAsState(initial = AppSettingsState())
    val notes by repository.floatingNotesFlow.collectAsState(initial = emptyList())
    val detectedQuestions by ScreenScannerBridge.detectedQuestions.collectAsState()
    val autoScanOn by ScreenScannerBridge.autoScanEnabled.collectAsState()

    var menuExpanded by remember { mutableStateOf(false) }
    var activeFeature by remember { mutableStateOf(OverlayFeature.NONE) }
    var aiFloatingOpen by remember { mutableStateOf(false) }

    // Auto Jawab state: 1 question at a time + handled tracking
    val handledQuestions = remember { mutableStateListOf<String>() }
    var autoAnswerText by remember { mutableStateOf("") }
    var isAnsweringAuto by remember { mutableStateOf(false) }

    // Crop Layar result state
    var cropResult by remember { mutableStateOf(CropResultUiState()) }

    // Continuous background scan loop while Auto Jawab is ON
    LaunchedEffect(autoScanOn) {
        if (!autoScanOn) return@LaunchedEffect
        while (isActive && ScreenScannerBridge.autoScanEnabled.value) {
            ScreenScannerBridge.triggerImmediateScan()
            delay(1500L)
        }
    }

    val pendingQuestions = detectedQuestions.filter { q -> !handledQuestions.contains(q) }
    val currentAutoQuestion = pendingQuestions.firstOrNull()

    val isStealth = settings.stealthMode
    val bubbleSize by animateDpAsState(targetValue = if (isStealth) 36.dp else 62.dp, label = "stealth_bubble_size")
    val avatarSize by animateDpAsState(targetValue = if (isStealth) 30.dp else 56.dp, label = "stealth_avatar_size")
    val panelAlpha = if (isStealth) 0.38f else settings.overlayAlpha.coerceIn(0.35f, 1f)
    val bubbleAlpha = if (isStealth) 0.30f else settings.overlayAlpha.coerceIn(0.35f, 1f)

    val needsInput = aiFloatingOpen || (menuExpanded && activeFeature in setOf(
        OverlayFeature.AUTO_JAWAB,
        OverlayFeature.CROP_LAYAR,
        OverlayFeature.CATATAN
    ))
    DisposableEffect(needsInput) {
        onFocusableChanged(needsInput)
        onDispose { }
    }

    Column(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AnimatedVisibility(
            visible = aiFloatingOpen,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            FloatingAiBoxCard(
                settings = settings,
                repository = repository,
                stealthAlpha = panelAlpha,
                onDragDelta = onDragDelta,
                onClose = { aiFloatingOpen = false }
            )
        }

        AnimatedVisibility(
            visible = menuExpanded && !aiFloatingOpen,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut()
        ) {
            FloatingMenuCard(
                settings = settings,
                panelAlpha = panelAlpha,
                activeFeature = activeFeature,
                notes = notes,
                repository = repository,
                autoScanOn = autoScanOn,
                currentAutoQuestion = currentAutoQuestion,
                queuedQuestionCount = pendingQuestions.size,
                autoAnswerText = autoAnswerText,
                isAnsweringAuto = isAnsweringAuto,
                cropResult = cropResult,
                onToggleAutoScan = { enable ->
                    if (!enable) {
                        handledQuestions.clear()
                        autoAnswerText = ""
                    } else {
                        handledQuestions.clear()
                    }
                    ScreenScannerBridge.setAutoScanEnabled(enable)
                },
                onAnswerAutoQuestion = { q ->
                    if (isAnsweringAuto) return@FloatingMenuCard
                    isAnsweringAuto = true
                    scope.launch {
                        val res = repository.sendOneShotAi(
                            "jawab soal ini secara langsung, tepat, dan singkat (1 jawaban final + penjelasan inti): $q"
                        )
                        autoAnswerText = res.getOrElse { it.localizedMessage ?: "gagal menjawab soal" }.lowercase()
                        if (!handledQuestions.contains(q)) {
                            handledQuestions.add(q)
                        }
                        isAnsweringAuto = false
                        ScreenScannerBridge.triggerImmediateScan()
                    }
                },
                onSkipAutoQuestion = {
                    currentAutoQuestion?.let { q ->
                        if (!handledQuestions.contains(q)) handledQuestions.add(q)
                    }
                    ScreenScannerBridge.triggerImmediateScan()
                },
                onStartCropOverlay = { mode ->
                    onLaunchCropOverlay(mode) { rect, chosenMode ->
                        if (rect == null) {
                            setMainOverlayVisible(true)
                            return@onLaunchCropOverlay
                        }
                        activeFeature = OverlayFeature.CROP_LAYAR
                        menuExpanded = true
                        if (chosenMode == CropCaptureMode.TEXT) {
                            setMainOverlayVisible(true)
                            val extracted = ScreenScannerBridge.extractTextInRect(rect)
                            if (extracted.isBlank()) {
                                cropResult = CropResultUiState(
                                    mode = CropCaptureMode.TEXT,
                                    error = "tidak ada teks terdeteksi di area crop (pastikan izin aksesibilitas aktif atau coba mode crop gambar)."
                                )
                            } else {
                                cropResult = CropResultUiState(
                                    isLoading = true,
                                    mode = CropCaptureMode.TEXT,
                                    extractedText = extracted
                                )
                                scope.launch {
                                    val ans = repository.sendOneShotAi(
                                        "jawab atau selesaikan teks hasil crop layar berikut secara tepat dan singkat:\n$extracted"
                                    )
                                    cropResult = cropResult.copy(
                                        isLoading = false,
                                        answer = ans.getOrElse { it.localizedMessage ?: "error ai" }.lowercase()
                                    )
                                }
                            }
                        } else {
                            cropResult = CropResultUiState(isLoading = true, mode = CropCaptureMode.IMAGE)
                            ScreenScannerBridge.captureCroppedScreenshot(
                                cropRect = rect,
                                onBeforeCapture = { setMainOverlayVisible(false) },
                                onAfterCapture = { setMainOverlayVisible(true) },
                                onResult = { bmpRes ->
                                    bmpRes.onSuccess { bmp ->
                                        val b64 = FileTextExtractor.encodeBitmapToBase64(bmp)
                                        bmp.recycle()
                                        cropResult = CropResultUiState(
                                            isLoading = true,
                                            mode = CropCaptureMode.IMAGE,
                                            imageBase64 = b64
                                        )
                                        scope.launch {
                                            val ans = repository.sendOneShotAi(
                                                prompt = "analisa dan jawab soal atau isi pada gambar hasil crop layar ini secara tegas, singkat, dan akurat.",
                                                imageBase64 = b64
                                            )
                                            cropResult = cropResult.copy(
                                                isLoading = false,
                                                answer = ans.getOrElse { it.localizedMessage ?: "error ai" }.lowercase()
                                            )
                                        }
                                    }.onFailure { err ->
                                        cropResult = CropResultUiState(
                                            isLoading = false,
                                            mode = CropCaptureMode.IMAGE,
                                            error = (err.localizedMessage ?: "gagal screenshot area crop").lowercase()
                                        )
                                    }
                                }
                            )
                        }
                    }
                },
                onOpenAiFloating = {
                    aiFloatingOpen = true
                    menuExpanded = false
                    activeFeature = OverlayFeature.NONE
                },
                onToggleStealth = {
                    scope.launch { repository.prefs.setStealthMode(!settings.stealthMode) }
                },
                onSelectFeature = { feat ->
                    activeFeature = if (activeFeature == feat) OverlayFeature.NONE else feat
                },
                onClosePanel = {
                    activeFeature = OverlayFeature.NONE
                    menuExpanded = false
                }
            )
        }

        // Draggable & Clickable Robot Head Bubble (Shrinks & dims in Mode Samaran)
        Box(
            modifier = Modifier
                .size(bubbleSize)
                .alpha(bubbleAlpha)
                .shadow(if (isStealth) 4.dp else 12.dp, CircleShape)
                .clip(CircleShape)
                .background(PureWhite)
                .border(if (isStealth) 1.dp else 2.dp, Obsidian, CircleShape)
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                }
                .clickable {
                    if (aiFloatingOpen) {
                        aiFloatingOpen = false
                    } else {
                        menuExpanded = !menuExpanded
                        if (!menuExpanded) activeFeature = OverlayFeature.NONE
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            OverlayBackgroundMedia(settings = settings)
            Image(
                painter = painterResource(id = R.drawable.img_avatar_kepala),
                contentDescription = "bubble robot hxkipaflox",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(avatarSize)
                    .clip(CircleShape)
            )
        }
    }
}

@Composable
private fun OverlayBackgroundMedia(settings: AppSettingsState) {
    val uriStr = settings.overlayBgUri
    if (uriStr.isBlank()) return
    val context = LocalContext.current
    if (settings.overlayBgIsVideo) {
        val player = remember(uriStr) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(uriStr)))
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                prepare()
                playWhenReady = true
            }
        }
        DisposableEffect(player) {
            onDispose { player.release() }
        }
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    this.player = player
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        AsyncImage(
            model = Uri.parse(uriStr),
            contentDescription = "overlay background",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun FloatingMenuCard(
    settings: AppSettingsState,
    panelAlpha: Float,
    activeFeature: OverlayFeature,
    notes: List<FloatingNoteEntity>,
    repository: HxkRepository,
    autoScanOn: Boolean,
    currentAutoQuestion: String?,
    queuedQuestionCount: Int,
    autoAnswerText: String,
    isAnsweringAuto: Boolean,
    cropResult: CropResultUiState,
    onToggleAutoScan: (Boolean) -> Unit,
    onAnswerAutoQuestion: (String) -> Unit,
    onSkipAutoQuestion: () -> Unit,
    onStartCropOverlay: (CropCaptureMode) -> Unit,
    onOpenAiFloating: () -> Unit,
    onToggleStealth: () -> Unit,
    onSelectFeature: (OverlayFeature) -> Unit,
    onClosePanel: () -> Unit
) {
    Box(
        modifier = Modifier
            .width(310.dp)
            .animateContentSize()
            .alpha(panelAlpha)
            .shadow(16.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xEEFFFFFF))
            .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
    ) {
        OverlayBackgroundMedia(settings = settings)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color(0xCCFFFFFF))
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Image(
                        painter = painterResource(id = R.drawable.img_avatar_kepala),
                        contentDescription = null,
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (settings.stealthMode) "hxk panel • samaran".lc() else "hxk panel".lc(),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Obsidian
                    )
                }
                IconButton(
                    onClick = onClosePanel,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "tutup menu",
                        tint = Obsidian
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FloatingMenuButton(
                    label = if (autoScanOn) "scan on" else "auto jawab",
                    icon = Icons.Rounded.ReplyAll,
                    selected = activeFeature == OverlayFeature.AUTO_JAWAB || autoScanOn,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFeature(OverlayFeature.AUTO_JAWAB) }
                )
                FloatingMenuButton(
                    label = "crop layar",
                    icon = Icons.Rounded.Crop,
                    selected = activeFeature == OverlayFeature.CROP_LAYAR,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFeature(OverlayFeature.CROP_LAYAR) }
                )
                FloatingMenuButton(
                    label = "kalkulator",
                    icon = Icons.Rounded.Calculate,
                    selected = activeFeature == OverlayFeature.KALKULATOR,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFeature(OverlayFeature.KALKULATOR) }
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FloatingMenuButton(
                    label = "catatan",
                    icon = Icons.Rounded.EditNote,
                    selected = activeFeature == OverlayFeature.CATATAN,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectFeature(OverlayFeature.CATATAN) }
                )
                FloatingMenuButton(
                    label = "ai floating",
                    icon = Icons.Rounded.AutoAwesome,
                    selected = false,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenAiFloating
                )
                FloatingMenuButton(
                    label = "samaran",
                    icon = Icons.Rounded.VisibilityOff,
                    selected = settings.stealthMode,
                    modifier = Modifier.weight(1f),
                    onClick = onToggleStealth
                )
            }

            if (activeFeature != OverlayFeature.NONE) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 285.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(16.dp))
                        .background(FrostedSurface)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(16.dp))
                        .padding(10.dp)
                ) {
                    when (activeFeature) {
                        OverlayFeature.AUTO_JAWAB -> FloatingAutoJawabTool(
                            repository = repository,
                            autoScanOn = autoScanOn,
                            currentQuestion = currentAutoQuestion,
                            queuedCount = queuedQuestionCount,
                            answerText = autoAnswerText,
                            isAnswering = isAnsweringAuto,
                            onToggleAutoScan = onToggleAutoScan,
                            onAnswerCurrent = onAnswerAutoQuestion,
                            onSkipCurrent = onSkipAutoQuestion
                        )
                        OverlayFeature.CROP_LAYAR -> FloatingCropLayarTool(
                            cropResult = cropResult,
                            onStartCropOverlay = onStartCropOverlay
                        )
                        OverlayFeature.KALKULATOR -> FloatingCalculatorTool()
                        OverlayFeature.CATATAN -> FloatingNotesTool(notes, repository)
                        OverlayFeature.NONE -> {}
                    }
                }
            } else {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "matikan bubble hanya melalui toggle dashboard.".lc(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateGray
                )
            }
        }
    }
}

@Composable
private fun FloatingMenuButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Obsidian else PureWhite,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Obsidian else HairlineBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label.lc(),
                tint = if (selected) PureWhite else Obsidian,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = label.lc(),
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) PureWhite else Charcoal,
                maxLines = 1
            )
        }
    }
}
