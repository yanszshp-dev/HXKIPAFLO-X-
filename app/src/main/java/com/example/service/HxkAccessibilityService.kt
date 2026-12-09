package com.example.service

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScannedTextNode(
    val text: String,
    val bounds: Rect
)

object ScreenScannerBridge {
    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val _scannedNodes = MutableStateFlow<List<ScannedTextNode>>(emptyList())
    val scannedNodes: StateFlow<List<ScannedTextNode>> = _scannedNodes.asStateFlow()

    private val _detectedQuestions = MutableStateFlow<List<String>>(emptyList())
    val detectedQuestions: StateFlow<List<String>> = _detectedQuestions.asStateFlow()

    private val _activePackage = MutableStateFlow("")
    val activePackage: StateFlow<String> = _activePackage.asStateFlow()

    private val _autoScanEnabled = MutableStateFlow(false)
    val autoScanEnabled: StateFlow<Boolean> = _autoScanEnabled.asStateFlow()

    @Volatile
    internal var activeService: HxkAccessibilityService? = null

    fun setAutoScanEnabled(enabled: Boolean) {
        _autoScanEnabled.value = enabled
        if (enabled) {
            triggerImmediateScan()
        }
    }

    fun triggerImmediateScan() {
        activeService?.scanTargetScreen()
    }

    fun extractTextInRect(cropRect: Rect): String {
        activeService?.scanTargetScreen()
        val nodes = _scannedNodes.value
        val matched = nodes.filter { node ->
            val b = node.bounds
            val centerInside = cropRect.contains(b.centerX(), b.centerY())
            val intersects = Rect.intersects(b, cropRect)
            if (!intersects) return@filter false
            if (centerInside) return@filter true
            val ix = minOf(b.right, cropRect.right) - maxOf(b.left, cropRect.left)
            val iy = minOf(b.bottom, cropRect.bottom) - maxOf(b.top, cropRect.top)
            val interArea = ix.coerceAtLeast(0).toLong() * iy.coerceAtLeast(0).toLong()
            val nodeArea = (b.width().coerceAtLeast(1).toLong() * b.height().coerceAtLeast(1).toLong())
            interArea * 100 >= nodeArea * 35
        }
        return matched
            .sortedWith(compareBy<ScannedTextNode> { it.bounds.top / 20 }.thenBy { it.bounds.left })
            .map { it.text }
            .distinct()
            .joinToString("\n")
    }

    fun captureCroppedScreenshot(
        cropRect: Rect,
        onBeforeCapture: () -> Unit,
        onAfterCapture: () -> Unit,
        onResult: (Result<Bitmap>) -> Unit
    ) {
        val service = activeService
        if (service == null) {
            onResult(
                Result.failure(
                    IllegalStateException("aktifkan izin aksesibilitas di setting untuk crop gambar layar.")
                )
            )
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            onResult(
                Result.failure(
                    IllegalStateException("fitur screenshot crop langsung membutuhkan android 11 ke atas.")
                )
            )
            return
        }

        val mainHandler = Handler(Looper.getMainLooper())
        onBeforeCapture()
        mainHandler.postDelayed({
            try {
                service.takeScreenshot(
                    Display.DEFAULT_DISPLAY,
                    ContextCompat.getMainExecutor(service),
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(screenshot: AccessibilityService.ScreenshotResult) {
                            onAfterCapture()
                            val buffer = screenshot.hardwareBuffer
                            try {
                                val hwBitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                                if (hwBitmap == null) {
                                    onResult(Result.failure(IllegalStateException("gagal membaca buffer layar.")))
                                    return
                                }
                                val softBitmap = hwBitmap.copy(Bitmap.Config.ARGB_8888, false)
                                hwBitmap.recycle()

                                val left = cropRect.left.coerceIn(0, (softBitmap.width - 1).coerceAtLeast(0))
                                val top = cropRect.top.coerceIn(0, (softBitmap.height - 1).coerceAtLeast(0))
                                val right = cropRect.right.coerceIn(left + 1, softBitmap.width)
                                val bottom = cropRect.bottom.coerceIn(top + 1, softBitmap.height)
                                val width = (right - left).coerceAtLeast(1)
                                val height = (bottom - top).coerceAtLeast(1)

                                val cropped = Bitmap.createBitmap(softBitmap, left, top, width, height)
                                if (cropped !== softBitmap) {
                                    softBitmap.recycle()
                                }
                                onResult(Result.success(cropped))
                            } catch (e: Throwable) {
                                onResult(Result.failure(e))
                            } finally {
                                buffer.close()
                            }
                        }

                        override fun onFailure(errorCode: Int) {
                            onAfterCapture()
                            onResult(
                                Result.failure(
                                    IllegalStateException("gagal mengambil screenshot layar (kode $errorCode).")
                                )
                            )
                        }
                    }
                )
            } catch (e: Throwable) {
                onAfterCapture()
                onResult(Result.failure(e))
            }
        }, 160L)
    }

    internal fun updateConnection(connected: Boolean, service: HxkAccessibilityService?) {
        activeService = service
        _isServiceConnected.value = connected
        if (!connected) {
            _scannedNodes.value = emptyList()
            _detectedQuestions.value = emptyList()
        }
    }

    internal fun publishScan(
        packageName: String,
        nodes: List<ScannedTextNode>,
        questions: List<String>
    ) {
        _activePackage.value = packageName
        _scannedNodes.value = nodes
        _detectedQuestions.value = questions
    }

    fun isAccessibilityEnabledInSettings(context: Context): Boolean {
        if (_isServiceConnected.value) return true
        val expected = ComponentName(context, HxkAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expected, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

class HxkAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenScannerBridge.updateConnection(true, this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString().orEmpty()
        if (pkg == applicationContext.packageName) {
            return
        }
        if (ScreenScannerBridge.autoScanEnabled.value) {
            scanTargetScreen()
        }
    }

    override fun onInterrupt() {
        ScreenScannerBridge.updateConnection(false, null)
    }

    override fun onDestroy() {
        ScreenScannerBridge.updateConnection(false, null)
        super.onDestroy()
    }

    fun scanTargetScreen() {
        val selfPackage = applicationContext.packageName
        val nodes = mutableListOf<ScannedTextNode>()
        var targetPkg = ""

        val windowList = runCatching { windows }.getOrNull().orEmpty()
        val targetWindows = windowList.filter { win ->
            val rootPkg = win.root?.packageName?.toString().orEmpty()
            win.root != null &&
                rootPkg.isNotBlank() &&
                rootPkg != selfPackage &&
                rootPkg != "com.android.systemui" &&
                win.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY &&
                win.type != AccessibilityWindowInfo.TYPE_INPUT_METHOD
        }

        if (targetWindows.isNotEmpty()) {
            targetWindows.forEach { win ->
                val root = win.root ?: return@forEach
                if (targetPkg.isBlank()) {
                    targetPkg = root.packageName?.toString().orEmpty()
                }
                collectVisibleTextNodes(root, selfPackage, nodes)
            }
        } else {
            val activeRoot = runCatching { rootInActiveWindow }.getOrNull()
            val rootPkg = activeRoot?.packageName?.toString().orEmpty()
            if (activeRoot != null && rootPkg != selfPackage && rootPkg != "com.android.systemui") {
                targetPkg = rootPkg
                collectVisibleTextNodes(activeRoot, selfPackage, nodes)
            }
        }

        val ordered = nodes
            .sortedWith(compareBy<ScannedTextNode> { it.bounds.top / 20 }.thenBy { it.bounds.left })
            .distinctBy { "${it.text}|${it.bounds.top / 16}" }

        val questions = extractQuestions(ordered)
        ScreenScannerBridge.publishScan(targetPkg, ordered, questions)
    }

    private fun collectVisibleTextNodes(
        node: AccessibilityNodeInfo?,
        selfPackage: String,
        out: MutableList<ScannedTextNode>
    ) {
        if (node == null) return
        val pkg = node.packageName?.toString().orEmpty()
        if (pkg == selfPackage) return
        if (!node.isVisibleToUser) return

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() > 6 && rect.height() > 6) {
            val rawText = node.text?.toString()?.trim().orEmpty()
            val rawDesc = node.contentDescription?.toString()?.trim().orEmpty()
            val text = rawText.ifBlank { rawDesc }
            if (text.length >= 2) {
                out.add(ScannedTextNode(text = text, bounds = rect))
            }
        }

        val count = node.childCount
        for (i in 0 until count) {
            collectVisibleTextNodes(node.getChild(i), selfPackage, out)
        }
    }

    private fun extractQuestions(nodes: List<ScannedTextNode>): List<String> {
        if (nodes.isEmpty()) return emptyList()
        val lines = nodes.map { it.text.trim() }.filter { it.length >= 2 }.distinct()
        val results = mutableListOf<String>()

        val numberedRegex = Regex("^(\\d+[\\.)]|soal\\s*\\d+|pertanyaan\\s*\\d*|q\\d+[:\\.)])\\s+.+", RegexOption.IGNORE_CASE)
        val optionRegex = Regex("^([A-Ea-e][\\.)]|\\([A-Ea-e]\\))\\s+.+")
        val keywordRegex = Regex(
            "\\b(apa|apakah|siapa|siapakah|berapa|berapakah|bagaimana|mengapa|kenapa|kapan|dimana|di mana|tentukan|hitung|hitunglah|jelaskan|sebutkan|manakah|pilihlah|berikut ini|hasil dari|nilai dari|what|which|who|how|calculate|find|solve|determine)\\b",
            RegexOption.IGNORE_CASE
        )

        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val looksLikeQuestion = line.endsWith("?") ||
                numberedRegex.containsMatchIn(line) ||
                (line.length >= 18 && keywordRegex.containsMatchIn(line)) ||
                (line.contains("=") && line.contains("?") || line.contains("..."))

            if (looksLikeQuestion && line.length >= 8) {
                val builder = StringBuilder(line)
                var j = i + 1
                var attachedOptions = 0
                while (j < lines.size && attachedOptions < 5) {
                    val nextLine = lines[j]
                    if (optionRegex.matches(nextLine)) {
                        builder.append("\n").append(nextLine)
                        attachedOptions++
                        j++
                    } else if (nextLine.length in 1..2 && nextLine.uppercase() in listOf("A", "B", "C", "D", "E") && j + 1 < lines.size) {
                        builder.append("\n").append(nextLine).append(". ").append(lines[j + 1])
                        attachedOptions++
                        j += 2
                    } else {
                        break
                    }
                }
                results.add(builder.toString().trim())
                i = j
            } else {
                i++
            }
        }

        return results.distinct()
    }
}
