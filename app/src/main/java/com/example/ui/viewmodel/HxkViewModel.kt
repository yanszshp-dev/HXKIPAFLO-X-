package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.HxkipafloxApp
import com.example.data.local.AccessCodeEntity
import com.example.data.local.ActiveSession
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.AppSettingsState
import com.example.data.local.DailyUsageEntity
import com.example.data.local.FloatingNoteEntity
import com.example.data.local.UserRole
import com.example.data.remote.GlobalChatMessage
import com.example.data.repository.AuthResult
import com.example.data.repository.HxkRepository
import com.example.service.FloatingBubbleService
import com.example.util.ApkUpdateWorker
import com.example.util.NotificationHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

sealed class AuthUiState {
    data object Splash : AuthUiState()
    data object LoginRequired : AuthUiState()
    data class Authenticated(val session: ActiveSession) : AuthUiState()
}

data class LoginFormState(
    val codeInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val cooldownSeconds: Int = 0
)

data class ChatAiUiState(
    val isSending: Boolean = false,
    val pendingFileName: String? = null,
    val pendingExtractedText: String? = null,
    val pendingImageBase64: String? = null,
    val lastPrompt: String = "",
    val lastAttachmentName: String? = null,
    val lastExtractedText: String? = null,
    val lastImageBase64: String? = null
)

sealed interface GlobalMessagesStreamState {
    data object Loading : GlobalMessagesStreamState
    data class Success(val messages: List<GlobalChatMessage>) : GlobalMessagesStreamState
    data class Error(val message: String) : GlobalMessagesStreamState
}

data class GlobalChatComposerState(
    val isSending: Boolean = false,
    val pendingImageBase64: String? = null
)

class HxkViewModel @JvmOverloads constructor(
    application: Application
) : AndroidViewModel(application) {
    val repository: HxkRepository = (application as HxkipafloxApp).repository

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Splash)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _loginState = MutableStateFlow(LoginFormState())
    val loginState: StateFlow<LoginFormState> = _loginState.asStateFlow()

    private val _currentAccount = MutableStateFlow<AccessCodeEntity?>(null)
    val currentAccount: StateFlow<AccessCodeEntity?> = _currentAccount.asStateFlow()

    private val _chatAiState = MutableStateFlow(ChatAiUiState())
    val chatAiState: StateFlow<ChatAiUiState> = _chatAiState.asStateFlow()

    private val _globalComposerState = MutableStateFlow(GlobalChatComposerState())
    val globalComposerState: StateFlow<GlobalChatComposerState> = _globalComposerState.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private var lastKnownGlobalMsgId: String? = null
    private var lastCachedGlobalMessages: List<GlobalChatMessage> = emptyList()

    val globalMessagesState: StateFlow<GlobalMessagesStreamState> = repository.observeGlobalChat()
        .map { result ->
            result.fold(
                onSuccess = { list ->
                    val latest = list.lastOrNull()
                    if (lastKnownGlobalMsgId != null && latest != null && latest.id != lastKnownGlobalMsgId && !latest.isMine) {
                        NotificationHelper.notifyGlobalChatMessage(
                            getApplication(),
                            latest.senderName,
                            latest.text.ifBlank { "[foto]" }
                        )
                    }
                    if (latest != null) lastKnownGlobalMsgId = latest.id
                    lastCachedGlobalMessages = list
                    GlobalMessagesStreamState.Success(list)
                },
                onFailure = { error ->
                    if (lastCachedGlobalMessages.isNotEmpty()) {
                        GlobalMessagesStreamState.Success(lastCachedGlobalMessages)
                    } else {
                        GlobalMessagesStreamState.Error(
                            (error.localizedMessage ?: "gagal memuat chat global").lowercase()
                        )
                    }
                }
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = GlobalMessagesStreamState.Loading
        )

    val settingsState: StateFlow<AppSettingsState> = repository.settingsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettingsState()
    )

    val accessCodes: StateFlow<List<AccessCodeEntity>> = repository.accessCodesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val aiMessages: StateFlow<List<AiMessageEntity>> = repository.aiMessagesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogsFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val weeklyUsage: StateFlow<List<DailyUsageEntity>> = repository.weeklyUsageFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val totalWeeklyUsage: StateFlow<Int> = repository.totalWeeklyUsageFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        0
    )

    val floatingNotes: StateFlow<List<FloatingNoteEntity>> = repository.floatingNotesFlow.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private var cooldownJob: Job? = null

    init {
        viewModelScope.launch {
            repository.initialize()
            delay(1300)
            val session = repository.checkExistingSession()
            if (session != null) {
                _currentAccount.value = repository.getAccessCodeDetails(session.code)
                _authState.value = AuthUiState.Authenticated(session)
                syncFloatingServiceIfEnabled()
            } else {
                _authState.value = AuthUiState.LoginRequired
                checkInitialCooldown()
            }
        }
        startIdleWatcher()
    }

    private fun startIdleWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000L)
                if (_authState.value is AuthUiState.Authenticated) {
                    val active = repository.checkExistingSession()
                    if (active == null) {
                        stopFloatingServiceInternal()
                        _currentAccount.value = null
                        _authState.value = AuthUiState.LoginRequired
                        _statusToast.value = "sesi otomatis logout (idle > 15 menit)"
                    }
                }
            }
        }
    }

    private fun checkInitialCooldown() {
        val rem = repository.sessionManager.getCooldownRemainingMs()
        if (rem > 0L) {
            startCooldownCountdown(((rem / 1000L) + 1).toInt())
        }
    }

    fun onCodeInputChanged(value: String) {
        val cleaned = value.filter { it.isLetterOrDigit() }.take(8).uppercase()
        _loginState.update { it.copy(codeInput = cleaned, errorMessage = null) }
    }

    fun submitLogin() {
        val input = _loginState.value.codeInput
        if (_loginState.value.isLoading || _loginState.value.cooldownSeconds > 0) return

        viewModelScope.launch {
            _loginState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.loginWithCode(input)) {
                is AuthResult.Success -> {
                    _loginState.value = LoginFormState()
                    _currentAccount.value = repository.getAccessCodeDetails(res.session.code)
                    _authState.value = AuthUiState.Authenticated(res.session)
                    syncFloatingServiceIfEnabled()
                }
                is AuthResult.Error -> {
                    _loginState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = res.message.lowercase(),
                            cooldownSeconds = res.cooldownSeconds
                        )
                    }
                    if (res.cooldownSeconds > 0) {
                        startCooldownCountdown(res.cooldownSeconds)
                    }
                }
            }
        }
    }

    private fun startCooldownCountdown(seconds: Int) {
        cooldownJob?.cancel()
        cooldownJob = viewModelScope.launch {
            var remaining = seconds
            while (remaining > 0) {
                _loginState.update { it.copy(cooldownSeconds = remaining) }
                delay(1000L)
                remaining--
            }
            _loginState.update { it.copy(cooldownSeconds = 0, errorMessage = null) }
        }
    }

    fun touchUserActivity() {
        repository.sessionManager.touchActivity()
    }

    fun logout() {
        viewModelScope.launch {
            stopFloatingServiceInternal()
            repository.prefs.setFloatingEnabled(false)
            repository.logout()
            _currentAccount.value = null
            _authState.value = AuthUiState.LoginRequired
        }
    }

    fun clearToast() {
        _statusToast.value = null
    }

    fun showToast(msg: String) {
        _statusToast.value = msg.lowercase()
    }

    // --- Dashboard / Floating Panel ---

    fun toggleFloatingPanel(enable: Boolean): Boolean {
        val ctx = getApplication<Application>()
        if (enable && !Settings.canDrawOverlays(ctx)) {
            _statusToast.value = "izin tampil di atas aplikasi (overlay) wajib diaktifkan"
            return false
        }
        viewModelScope.launch {
            repository.prefs.setFloatingEnabled(enable)
            val intent = Intent(ctx, FloatingBubbleService::class.java)
            if (enable) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(intent)
                } else {
                    ctx.startService(intent)
                }
                repository.logActivity("floating bubble", "panel bubble diaktifkan", "overlay")
            } else {
                ctx.stopService(intent)
                repository.logActivity("floating bubble", "panel bubble dimatikan", "overlay")
            }
        }
        return true
    }

    private suspend fun syncFloatingServiceIfEnabled() {
        val ctx = getApplication<Application>()
        val cfg = repository.prefs.settingsFlow.first()
        if (cfg.floatingEnabled && Settings.canDrawOverlays(ctx)) {
            val intent = Intent(ctx, FloatingBubbleService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        }
    }

    private fun stopFloatingServiceInternal() {
        val ctx = getApplication<Application>()
        ctx.stopService(Intent(ctx, FloatingBubbleService::class.java))
    }

    // --- Chat AI ---

    fun attachDocumentUri(uri: Uri) {
        viewModelScope.launch {
            val extracted = repository.extractFile(uri)
            _chatAiState.update {
                it.copy(
                    pendingFileName = extracted.fileName,
                    pendingExtractedText = extracted.extractedText
                )
            }
            _statusToast.value = "file ${extracted.fileName} siap dianalisa"
        }
    }

    fun attachImageUri(uri: Uri) {
        viewModelScope.launch {
            val b64 = repository.encodeImage(uri)
            if (b64 != null) {
                _chatAiState.update { it.copy(pendingImageBase64 = b64) }
                _statusToast.value = "foto terlampir"
            } else {
                _statusToast.value = "gagal membaca foto"
            }
        }
    }

    fun attachCapturedBitmapBase64(base64: String) {
        _chatAiState.update { it.copy(pendingImageBase64 = base64) }
        _statusToast.value = "foto kamera terlampir"
    }

    fun clearPendingAiAttachments() {
        _chatAiState.update {
            it.copy(
                pendingFileName = null,
                pendingExtractedText = null,
                pendingImageBase64 = null
            )
        }
    }

    fun sendAiMessage(prompt: String) {
        val current = _chatAiState.value
        if (current.isSending) return
        if (prompt.isBlank() && current.pendingExtractedText == null && current.pendingImageBase64 == null) return

        val fileName = current.pendingFileName
        val extractedText = current.pendingExtractedText
        val imageB64 = current.pendingImageBase64

        viewModelScope.launch {
            _chatAiState.update {
                it.copy(
                    isSending = true,
                    pendingFileName = null,
                    pendingExtractedText = null,
                    pendingImageBase64 = null,
                    lastPrompt = prompt,
                    lastAttachmentName = fileName,
                    lastExtractedText = extractedText,
                    lastImageBase64 = imageB64
                )
            }
            repository.sendAiPrompt(
                prompt = prompt,
                attachmentName = fileName,
                extractedText = extractedText,
                imageBase64 = imageB64
            )
            _chatAiState.update { it.copy(isSending = false) }
        }
    }

    fun retryLastAiMessage(errorMsgId: Long) {
        val last = _chatAiState.value
        viewModelScope.launch {
            repository.deleteAiMessage(errorMsgId)
            _chatAiState.update { it.copy(isSending = true) }
            repository.sendAiPrompt(
                prompt = last.lastPrompt,
                attachmentName = last.lastAttachmentName,
                extractedText = last.lastExtractedText,
                imageBase64 = last.lastImageBase64
            )
            _chatAiState.update { it.copy(isSending = false) }
        }
    }

    fun markChatOnboardingDone() {
        viewModelScope.launch { repository.prefs.setChatOnboardingDone(true) }
    }

    fun clearAiChat() {
        viewModelScope.launch { repository.clearAiHistory() }
    }

    // --- Chat Global (Embedded RTDB tanpa Login Google) ---

    fun refreshGlobalChat() {
        repository.triggerGlobalChatRefresh()
    }

    fun attachGlobalChatImage(uri: Uri) {
        viewModelScope.launch {
            val b64 = repository.encodeImage(uri)
            if (b64 != null) {
                _globalComposerState.update { it.copy(pendingImageBase64 = b64) }
            } else {
                _statusToast.value = "gagal memproses gambar"
            }
        }
    }

    fun clearGlobalPendingImage() {
        _globalComposerState.update { it.copy(pendingImageBase64 = null) }
    }

    fun sendGlobalMessage(text: String) {
        val session = (_authState.value as? AuthUiState.Authenticated)?.session ?: return
        val pendingImg = _globalComposerState.value.pendingImageBase64
        if (text.isBlank() && pendingImg == null) return

        viewModelScope.launch {
            _globalComposerState.update { it.copy(isSending = true, pendingImageBase64 = null) }
            val res = repository.sendGlobalChat(
                senderName = session.displayName,
                senderRole = session.role,
                text = text,
                imageBase64 = pendingImg
            )
            _globalComposerState.update { it.copy(isSending = false) }
            res.onFailure { err ->
                _statusToast.value = err.localizedMessage?.lowercase() ?: "gagal kirim pesan global"
            }
        }
    }

    // --- Settings & Config ---

    fun updateSelectedModel(model: String) {
        viewModelScope.launch {
            repository.prefs.setSelectedModel(model)
            _statusToast.value = "model aktif: $model"
        }
    }

    fun updateAiConfig(baseUrl: String, customApiKey: String) {
        viewModelScope.launch {
            repository.prefs.setAiBaseUrl(baseUrl)
            repository.sessionManager.setCustomApiKey(customApiKey)
            _statusToast.value = "konfigurasi endpoint ai tersimpan"
        }
    }

    fun updateOverlayAlpha(alpha: Float) {
        viewModelScope.launch {
            repository.prefs.setOverlayAlpha(alpha)
        }
    }

    fun updateOverlayBackground(uri: Uri, isVideo: Boolean) {
        val ctx = getApplication<Application>()
        runCatching {
            ctx.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        viewModelScope.launch {
            repository.prefs.setOverlayBackground(uri.toString(), isVideo)
            _statusToast.value = if (isVideo) "video background bubble diperbarui" else "foto background bubble diperbarui"
        }
    }

    fun resetOverlayBackground() {
        viewModelScope.launch {
            repository.prefs.setOverlayBackground("", false)
            _statusToast.value = "background bubble direset ke glass default"
        }
    }

    fun toggleDeviceBinding(enabled: Boolean) {
        viewModelScope.launch {
            repository.prefs.setDeviceBindingEnabled(enabled)
        }
    }

    suspend fun exportConfigJson(): String = repository.prefs.exportConfigJson()

    fun importConfigJson(rawJson: String) {
        viewModelScope.launch {
            repository.prefs.importConfigJson(rawJson)
                .onSuccess { _statusToast.value = "config.json berhasil diimpor" }
                .onFailure { _statusToast.value = "format config.json tidak valid" }
        }
    }

    fun checkUpdateNow() {
        ApkUpdateWorker.triggerImmediate(getApplication())
        _statusToast.value = "pengecekan update background dijalankan"
    }

    // --- Admin Panel ---

    fun createAccessCode(
        targetRole: UserRole,
        manualCode: String,
        validDays: Int,
        maxUses: Int,
        displayName: String
    ) {
        val session = (_authState.value as? AuthUiState.Authenticated)?.session ?: return
        viewModelScope.launch {
            repository.createAccessCode(
                creatorCode = session.code,
                creatorRole = session.role,
                targetRole = targetRole,
                manualCode = manualCode,
                validDays = validDays,
                maxUses = maxUses,
                displayName = displayName
            ).onSuccess {
                _statusToast.value = "kode ${it.code.lowercase()} (${it.status.lowercase()}) dibuat"
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage?.lowercase() ?: "gagal membuat kode"
            }
        }
    }

    fun approveCode(code: String) {
        viewModelScope.launch {
            repository.approveCode(code)
            _statusToast.value = "kode ${code.lowercase()} di-approve"
        }
    }

    fun revokeCode(code: String) {
        viewModelScope.launch {
            repository.revokeCode(code)
            _statusToast.value = "kode ${code.lowercase()} di-revoke"
        }
    }

    fun extendCode(code: String, days: Int = 30) {
        viewModelScope.launch {
            repository.extendCodeDays(code, days)
            _statusToast.value = "kode ${code.lowercase()} ditambah +$days hari"
        }
    }

    fun deleteCode(code: String) {
        viewModelScope.launch {
            repository.deleteCode(code)
            _statusToast.value = "kode ${code.lowercase()} dihapus"
        }
    }

    fun pushForceUpdate(version: Int, apkUrl: String, checkUrl: String) {
        viewModelScope.launch {
            repository.triggerForceUpdate(version, apkUrl, checkUrl)
            _statusToast.value = "force update v$version dipicu ke background worker"
        }
    }
}
