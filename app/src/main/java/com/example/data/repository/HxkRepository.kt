package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.AccessCodeEntity
import com.example.data.local.ActiveSession
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AiMessageEntity
import com.example.data.local.AppPreferencesManager
import com.example.data.local.AppSettingsState
import com.example.data.local.CodeStatus
import com.example.data.local.DailyUsageEntity
import com.example.data.local.FloatingNoteEntity
import com.example.data.local.HxkDatabase
import com.example.data.local.SecureSessionManager
import com.example.data.local.UserRole
import com.example.data.remote.AiApiClient
import com.example.data.remote.GlobalChatClient
import com.example.data.remote.GlobalChatMessage
import com.example.util.ApkUpdateWorker
import com.example.util.DeviceUtils
import com.example.util.ExtractedFileResult
import com.example.util.FileTextExtractor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.isActive
import java.util.Calendar
import kotlin.coroutines.coroutineContext

sealed class AuthResult {
    data class Success(val session: ActiveSession) : AuthResult()
    data class Error(val message: String, val cooldownSeconds: Int = 0) : AuthResult()
}

class HxkRepository(private val context: Context) {
    private val db = HxkDatabase.getInstance(context)
    val prefs = AppPreferencesManager(context)
    val sessionManager = SecureSessionManager(context)
    private val aiClient = AiApiClient()
    private val globalChatClient = GlobalChatClient(context)
    private val globalChatRefreshTrigger = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    val settingsFlow: Flow<AppSettingsState> = prefs.settingsFlow
    val accessCodesFlow: Flow<List<AccessCodeEntity>> = db.accessCodeDao().observeAll()
    val aiMessagesFlow: Flow<List<AiMessageEntity>> = db.aiMessageDao().observeAll()
    val activityLogsFlow: Flow<List<ActivityLogEntity>> = db.activityLogDao().observeRecent()
    val floatingNotesFlow: Flow<List<FloatingNoteEntity>> = db.floatingNoteDao().observeAll()
    val weeklyUsageFlow: Flow<List<DailyUsageEntity>> = db.dailyUsageDao().observeWeekly()
    val totalWeeklyUsageFlow: Flow<Int> = db.dailyUsageDao().observeTotalWeeklyCount()

    suspend fun initialize() {
        HxkDatabase.seedInitialData(db)
        prefs.initFromAssetsIfNeeded()
        ApkUpdateWorker.schedulePeriodic(context)
    }

    suspend fun checkExistingSession(): ActiveSession? {
        val current = sessionManager.getSession() ?: return null
        val settings = prefs.settingsFlow.first()
        val idleLimitMs = settings.idleTimeoutMinutes * 60_000L
        if (System.currentTimeMillis() - current.lastActiveMs > idleLimitMs) {
            logout("sesi berakhir otomatis karena idle > ${settings.idleTimeoutMinutes} menit")
            return null
        }
        val codeEntity = db.accessCodeDao().getByCode(current.code)
        if (codeEntity == null ||
            codeEntity.status != CodeStatus.APPROVED.name ||
            codeEntity.expiresAt < System.currentTimeMillis()
        ) {
            logout("kode akses tidak lagi aktif")
            return null
        }
        sessionManager.touchActivity()
        return current
    }

    suspend fun loginWithCode(rawInput: String): AuthResult {
        val code = rawInput.trim().uppercase()
        val cooldownMs = sessionManager.getCooldownRemainingMs()
        if (cooldownMs > 0L) {
            return AuthResult.Error(
                message = "terlalu banyak percobaan. tunggu cooldown selesai.",
                cooldownSeconds = ((cooldownMs / 1000L) + 1).toInt()
            )
        }

        if (!Regex("^[A-Za-z0-9]{8}$").matches(code)) {
            val newCooldown = sessionManager.checkAndRecordLoginAttempt()
            return AuthResult.Error(
                message = "format wajib 8 karakter alfanumerik.",
                cooldownSeconds = if (newCooldown > 0) (newCooldown / 1000L).toInt() else 0
            )
        }

        val entity = db.accessCodeDao().getByCode(code)
        if (entity == null) {
            val newCooldown = sessionManager.checkAndRecordLoginAttempt()
            logActivity("login gagal", "kode $code tidak ditemukan", "auth")
            return AuthResult.Error(
                message = "kode akses tidak valid.",
                cooldownSeconds = if (newCooldown > 0) (newCooldown / 1000L).toInt() else 0
            )
        }

        if (entity.status == CodeStatus.PENDING.name) {
            return AuthResult.Error("kode $code masih menunggu persetujuan developer.")
        }
        if (entity.status == CodeStatus.REVOKED.name) {
            return AuthResult.Error("kode $code telah dicabut (revoked).")
        }
        if (System.currentTimeMillis() > entity.expiresAt) {
            return AuthResult.Error("masa aktif kode $code sudah habis.")
        }
        if (entity.usedCount >= entity.maxUses) {
            return AuthResult.Error("batas pemakaian kode $code sudah penuh.")
        }

        val settings = prefs.settingsFlow.first()
        val deviceHash = DeviceUtils.getDeviceIdHash(context)
        if (settings.deviceBindingEnabled && !entity.deviceId.isNullOrBlank() && entity.deviceId != deviceHash) {
            logActivity("device ditolak", "kode $code terikat ke perangkat lain", "auth")
            return AuthResult.Error("kode terikat pada perangkat lain (device binding aktif).")
        }

        val updated = entity.copy(
            usedCount = entity.usedCount + 1,
            deviceId = entity.deviceId ?: deviceHash
        )
        db.accessCodeDao().update(updated)

        val role = runCatching { UserRole.valueOf(entity.role) }.getOrDefault(UserRole.MEMBER)
        sessionManager.resetLoginRateLimit()
        sessionManager.saveSession(entity.code, role, entity.displayName)
        logActivity("login berhasil", "masuk sebagai ${role.name.lowercase()} (${entity.code.lowercase()})", "auth")

        val active = sessionManager.getSession()!!
        return AuthResult.Success(active)
    }

    suspend fun logout(reason: String = "user logout") {
        val prev = sessionManager.getSession()
        sessionManager.clearSession()
        if (prev != null) {
            logActivity("logout", "${prev.code.lowercase()}: $reason", "auth")
        }
    }

    suspend fun getAccessCodeDetails(code: String): AccessCodeEntity? {
        return db.accessCodeDao().getByCode(code)
    }

    suspend fun extractFile(uri: Uri): ExtractedFileResult =
        FileTextExtractor.extractDocumentText(context, uri)

    suspend fun encodeImage(uri: Uri): String? =
        FileTextExtractor.encodeImageToBase64(context, uri)

    suspend fun sendAiPrompt(
        prompt: String,
        attachmentName: String? = null,
        extractedText: String? = null,
        imageBase64: String? = null
    ): Result<String> {
        sessionManager.touchActivity()
        val settings = prefs.settingsFlow.first()
        val apiKey = sessionManager.resolveEffectiveApiKey()

        db.aiMessageDao().insert(
            AiMessageEntity(
                role = "user",
                content = prompt.lowercase(),
                attachmentName = attachmentName,
                imageBase64 = imageBase64,
                model = settings.selectedModel
            )
        )

        val history = db.aiMessageDao().getCachedResponses()
            .reversed()
            .map { it.role to it.content }

        val res = aiClient.sendChatCompletion(
            baseUrl = settings.aiBaseUrl,
            apiKey = apiKey,
            model = settings.selectedModel,
            history = history,
            userPrompt = prompt,
            extractedFileText = extractedText,
            imageBase64 = imageBase64
        )

        res.onSuccess { reply ->
            db.aiMessageDao().insert(
                AiMessageEntity(
                    role = "assistant",
                    content = reply,
                    model = settings.selectedModel
                )
            )
            incrementTodayUsage()
            logActivity("chat ai", "model ${settings.selectedModel} merespons", "ai")
        }.onFailure { err ->
            val cached = db.aiMessageDao().getCachedResponses().firstOrNull()
            val errorMsg = buildString {
                append("gagal terhubung ke ai: ${err.localizedMessage?.lowercase() ?: "timeout"}.")
                if (cached != null) {
                    append("\n[cache offline tersedia]: ${cached.content.take(180)}")
                }
            }
            db.aiMessageDao().insert(
                AiMessageEntity(
                    role = "error",
                    content = errorMsg,
                    model = settings.selectedModel,
                    isOfflineCached = cached != null
                )
            )
            logActivity("error ai", err.localizedMessage?.lowercase() ?: "timeout", "ai")
        }

        return res
    }

    suspend fun sendOneShotAi(prompt: String, imageBase64: String? = null): Result<String> {
        val settings = prefs.settingsFlow.first()
        val apiKey = sessionManager.resolveEffectiveApiKey()
        val res = aiClient.sendChatCompletion(
            baseUrl = settings.aiBaseUrl,
            apiKey = apiKey,
            model = settings.selectedModel,
            history = emptyList(),
            userPrompt = prompt,
            imageBase64 = imageBase64
        )
        if (res.isSuccess) {
            incrementTodayUsage()
            logActivity("floating ai", "eksekusi cepat dari bubble overlay", "overlay")
        }
        return res
    }

    suspend fun deleteAiMessage(id: Long) = db.aiMessageDao().deleteById(id)

    suspend fun clearAiHistory() = db.aiMessageDao().clearAll()

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeGlobalChat(): Flow<Result<List<GlobalChatMessage>>> {
        val urlFlow = settingsFlow.map { it.rtdbUrl }.distinctUntilChanged()
        return urlFlow.flatMapLatest { rtdbUrl ->
            val pollTicks = flow {
                while (coroutineContext.isActive) {
                    emit(Unit)
                    delay(2500L)
                }
            }
            merge(
                pollTicks,
                globalChatRefreshTrigger.onStart { emit(Unit) }
            ).map {
                globalChatClient.fetchMessages(rtdbUrl)
            }
        }
    }

    fun triggerGlobalChatRefresh() {
        globalChatRefreshTrigger.tryEmit(Unit)
    }

    suspend fun sendGlobalChat(
        senderName: String,
        senderRole: UserRole,
        text: String,
        imageBase64: String?
    ): Result<Unit> {
        sessionManager.touchActivity()
        val rtdbUrl = settingsFlow.first().rtdbUrl
        val res = globalChatClient.sendMessage(
            rtdbUrl = rtdbUrl,
            senderName = senderName,
            senderRole = senderRole.name,
            text = text,
            imageBase64 = imageBase64
        )
        if (res.isSuccess) {
            incrementTodayUsage()
            logActivity("chat global", "pesan dikirim oleh ${senderName.lowercase()}", "chat")
            globalChatRefreshTrigger.tryEmit(Unit)
        }
        return res
    }

    suspend fun createAccessCode(
        creatorCode: String,
        creatorRole: UserRole,
        targetRole: UserRole,
        manualCode: String?,
        validDays: Int,
        maxUses: Int,
        displayName: String
    ): Result<AccessCodeEntity> {
        val allowedRole = when (creatorRole) {
            UserRole.DEVELOPER -> if (targetRole == UserRole.DEVELOPER) UserRole.RESELLER else targetRole
            UserRole.RESELLER -> UserRole.MEMBER
            UserRole.MEMBER -> return Result.failure(IllegalAccessException("member tidak memiliki akses admin"))
        }

        val code = (manualCode?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            ?: DeviceUtils.generateEightCharCode())

        if (!Regex("^[A-Za-z0-9]{8}$").matches(code)) {
            return Result.failure(IllegalArgumentException("kode harus tepat 8 karakter alfanumerik"))
        }

        val status = if (creatorRole == UserRole.DEVELOPER) CodeStatus.APPROVED else CodeStatus.PENDING
        val now = System.currentTimeMillis()
        val entity = AccessCodeEntity(
            code = code,
            role = allowedRole.name,
            status = status.name,
            createdBy = creatorCode,
            createdAt = now,
            expiresAt = now + validDays.coerceAtLeast(1) * 86_400_000L,
            maxUses = maxUses.coerceAtLeast(1),
            usedCount = 0,
            displayName = displayName.ifBlank { allowedRole.name.lowercase() }.lowercase()
        )
        db.accessCodeDao().upsert(entity)
        logActivity("admin buat kode", "kode $code (${allowedRole.name.lowercase()}) -> ${status.name.lowercase()}", "admin")
        return Result.success(entity)
    }

    suspend fun approveCode(code: String) {
        val existing = db.accessCodeDao().getByCode(code) ?: return
        db.accessCodeDao().update(existing.copy(status = CodeStatus.APPROVED.name))
        logActivity("admin approve", "kode ${code.lowercase()} disetujui", "admin")
    }

    suspend fun revokeCode(code: String) {
        val existing = db.accessCodeDao().getByCode(code) ?: return
        db.accessCodeDao().update(existing.copy(status = CodeStatus.REVOKED.name))
        logActivity("admin revoke", "kode ${code.lowercase()} dicabut", "admin")
    }

    suspend fun extendCodeDays(code: String, extraDays: Int) {
        val existing = db.accessCodeDao().getByCode(code) ?: return
        val base = maxOf(existing.expiresAt, System.currentTimeMillis())
        db.accessCodeDao().update(existing.copy(expiresAt = base + extraDays * 86_400_000L))
        logActivity("admin edit kode", "kode ${code.lowercase()} diperpanjang +$extraDays hari", "admin")
    }

    suspend fun deleteCode(code: String) {
        db.accessCodeDao().deleteByCode(code)
        logActivity("admin hapus kode", "kode ${code.lowercase()} dihapus permanen", "admin")
    }

    suspend fun addFloatingNote(title: String, content: String) {
        if (title.isBlank() && content.isBlank()) return
        val cleanTitle = title.trim().lowercase().ifBlank { "catatan baru" }
        val cleanContent = content.trim().lowercase()
        db.floatingNoteDao().insert(
            FloatingNoteEntity(
                title = cleanTitle,
                content = cleanContent,
                updatedAt = System.currentTimeMillis()
            )
        )
        logActivity("catatan floating", "catatan '$cleanTitle' disimpan", "overlay")
    }

    suspend fun updateFloatingNote(note: FloatingNoteEntity) {
        db.floatingNoteDao().insert(
            note.copy(
                title = note.title.trim().lowercase().ifBlank { "catatan" },
                content = note.content.trim().lowercase(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteFloatingNote(id: Long) {
        db.floatingNoteDao().deleteById(id)
    }

    suspend fun triggerForceUpdate(version: Int, apkUrl: String, checkUrl: String) {
        prefs.pushRemoteUpdate(version, apkUrl, checkUrl)
        ApkUpdateWorker.triggerImmediate(context)
        logActivity("force update", "developer mendorong pembaruan v$version", "update")
    }

    suspend fun logActivity(title: String, detail: String, category: String) {
        db.activityLogDao().insert(
            ActivityLogEntity(
                title = title.lowercase(),
                detail = detail.lowercase(),
                category = category.lowercase()
            )
        )
    }

    private suspend fun incrementTodayUsage() {
        val cal = Calendar.getInstance()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val idx = when (dayOfWeek) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
        db.dailyUsageDao().incrementDay(idx)
    }
}
