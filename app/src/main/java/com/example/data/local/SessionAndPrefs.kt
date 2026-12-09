package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.hxkDataStore: DataStore<Preferences> by preferencesDataStore(name = "hxk_settings")

const val DEFAULT_RTDB_URL = "https://hxkipaflo-owner-default-rtdb.asia-southeast1.firebasedatabase.app"

@Serializable
data class AppConfigPayload(
    @SerialName("ai_base_url") val aiBaseUrl: String = "https://bansos.gratis/v1",
    @SerialName("default_model") val defaultModel: String = "deepseek-v4.1-flash-1017",
    @SerialName("available_models") val availableModels: List<String> = listOf(
        "claude-fable-5.2",
        "gpt-6.2-astra",
        "glm-5.4",
        "kimi-k3.1-pro",
        "qwen4-max",
        "deepseek-v4.1-flash-1017"
    ),
    @SerialName("rtdb_url") val rtdbUrl: String = DEFAULT_RTDB_URL,
    @SerialName("cs_telegram") val csTelegram: String = "https://t.me/YSZDEV_ONE",
    @SerialName("cs_whatsapp") val csWhatsapp: String = "https://wa.me/6281514757150",
    @SerialName("cs_email") val csEmail: String = "mailto:cs.certer.apk@gmail.com",
    @SerialName("device_binding_enabled") val deviceBindingEnabled: Boolean = true,
    @SerialName("latest_version") val latestVersion: Int = 1,
    @SerialName("apk_url") val apkUrl: String = "https://bansos.gratis/releases/hxkipaflox-latest.apk",
    @SerialName("update_check_url") val updateCheckUrl: String = ""
)

data class AppSettingsState(
    val aiBaseUrl: String = "https://bansos.gratis/v1",
    val selectedModel: String = "deepseek-v4.1-flash-1017",
    val availableModels: List<String> = listOf(
        "claude-fable-5.2",
        "gpt-6.2-astra",
        "glm-5.4",
        "kimi-k3.1-pro",
        "qwen4-max",
        "deepseek-v4.1-flash-1017"
    ),
    val rtdbUrl: String = DEFAULT_RTDB_URL,
    val csTelegram: String = "https://t.me/YSZDEV_ONE",
    val csWhatsapp: String = "https://wa.me/6281514757150",
    val csEmail: String = "mailto:cs.certer.apk@gmail.com",
    val deviceBindingEnabled: Boolean = true,
    val idleTimeoutMinutes: Int = 15,
    val floatingEnabled: Boolean = false,
    val overlayAlpha: Float = 0.88f,
    val overlayBgUri: String = "",
    val overlayBgIsVideo: Boolean = false,
    val latestVersion: Int = 1,
    val apkUrl: String = "https://bansos.gratis/releases/hxkipaflox-latest.apk",
    val updateCheckUrl: String = "",
    val chatOnboardingDone: Boolean = false,
    val stealthMode: Boolean = false
)

data class ActiveSession(
    val code: String,
    val role: UserRole,
    val displayName: String,
    val lastActiveMs: Long
)

class SecureSessionManager(context: Context) {
    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                "hxk_secure_session",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appContext.getSharedPreferences("hxk_secure_session_fallback", Context.MODE_PRIVATE)
        }
    }

    fun getSession(): ActiveSession? {
        val code = prefs.getString(KEY_SESSION_CODE, null) ?: return null
        val roleStr = prefs.getString(KEY_SESSION_ROLE, null) ?: return null
        val role = runCatching { UserRole.valueOf(roleStr) }.getOrNull() ?: return null
        val name = prefs.getString(KEY_SESSION_NAME, "hxk user") ?: "hxk user"
        val lastActive = prefs.getLong(KEY_LAST_ACTIVE, 0L)
        return ActiveSession(code = code, role = role, displayName = name, lastActiveMs = lastActive)
    }

    fun saveSession(code: String, role: UserRole, displayName: String) {
        prefs.edit()
            .putString(KEY_SESSION_CODE, code)
            .putString(KEY_SESSION_ROLE, role.name)
            .putString(KEY_SESSION_NAME, displayName)
            .putLong(KEY_LAST_ACTIVE, System.currentTimeMillis())
            .apply()
    }

    fun touchActivity() {
        if (prefs.contains(KEY_SESSION_CODE)) {
            prefs.edit().putLong(KEY_LAST_ACTIVE, System.currentTimeMillis()).apply()
        }
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_SESSION_CODE)
            .remove(KEY_SESSION_ROLE)
            .remove(KEY_SESSION_NAME)
            .remove(KEY_LAST_ACTIVE)
            .apply()
    }

    fun getCustomApiKey(): String {
        return prefs.getString(KEY_CUSTOM_API_KEY, "")?.trim().orEmpty()
    }

    fun setCustomApiKey(key: String) {
        prefs.edit().putString(KEY_CUSTOM_API_KEY, key.trim()).apply()
    }

    fun resolveEffectiveApiKey(): String {
        val custom = getCustomApiKey()
        if (custom.isNotBlank()) return custom
        val buildKey = BuildConfig.AI_API_KEY.trim()
        return if (buildKey.isNotBlank() && buildKey != "MY_AI_API_KEY") buildKey else ""
    }

    fun checkAndRecordLoginAttempt(now: Long = System.currentTimeMillis()): Long {
        val cooldownUntil = prefs.getLong(KEY_COOLDOWN_UNTIL, 0L)
        if (now < cooldownUntil) {
            return cooldownUntil - now
        }
        val raw = prefs.getString(KEY_ATTEMPTS, "").orEmpty()
        val recent = raw.split(",")
            .mapNotNull { it.toLongOrNull() }
            .filter { now - it < 60_000L }
            .toMutableList()
        recent.add(now)
        if (recent.size > 5) {
            val newCooldown = now + 60_000L
            prefs.edit()
                .putString(KEY_ATTEMPTS, "")
                .putLong(KEY_COOLDOWN_UNTIL, newCooldown)
                .apply()
            return 60_000L
        }
        prefs.edit().putString(KEY_ATTEMPTS, recent.joinToString(",")).apply()
        return 0L
    }

    fun resetLoginRateLimit() {
        prefs.edit().remove(KEY_ATTEMPTS).remove(KEY_COOLDOWN_UNTIL).apply()
    }

    fun getCooldownRemainingMs(now: Long = System.currentTimeMillis()): Long {
        val cooldownUntil = prefs.getLong(KEY_COOLDOWN_UNTIL, 0L)
        return if (now < cooldownUntil) cooldownUntil - now else 0L
    }

    companion object {
        private const val KEY_SESSION_CODE = "session_code"
        private const val KEY_SESSION_ROLE = "session_role"
        private const val KEY_SESSION_NAME = "session_name"
        private const val KEY_LAST_ACTIVE = "last_active_ts"
        private const val KEY_ATTEMPTS = "login_attempts"
        private const val KEY_COOLDOWN_UNTIL = "login_cooldown_until"
        private const val KEY_CUSTOM_API_KEY = "custom_api_key"
    }
}

class AppPreferencesManager(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private object Keys {
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val SELECTED_MODEL = stringPreferencesKey("selected_model")
        val AVAILABLE_MODELS = stringPreferencesKey("available_models")
        val RTDB_URL = stringPreferencesKey("rtdb_url")
        val CS_TELEGRAM = stringPreferencesKey("cs_telegram")
        val CS_WHATSAPP = stringPreferencesKey("cs_whatsapp")
        val CS_EMAIL = stringPreferencesKey("cs_email")
        val DEVICE_BINDING = booleanPreferencesKey("device_binding_enabled")
        val IDLE_TIMEOUT_MIN = intPreferencesKey("idle_timeout_minutes")
        val FLOATING_ENABLED = booleanPreferencesKey("floating_enabled")
        val OVERLAY_ALPHA = floatPreferencesKey("overlay_alpha")
        val OVERLAY_BG_URI = stringPreferencesKey("overlay_bg_uri")
        val OVERLAY_BG_IS_VIDEO = booleanPreferencesKey("overlay_bg_is_video")
        val LATEST_VERSION = intPreferencesKey("latest_version")
        val APK_URL = stringPreferencesKey("apk_url")
        val UPDATE_CHECK_URL = stringPreferencesKey("update_check_url")
        val CHAT_ONBOARDING_DONE = booleanPreferencesKey("chat_onboarding_done")
        val INITIALIZED_FROM_ASSET = booleanPreferencesKey("initialized_from_asset")
        val STEALTH_MODE = booleanPreferencesKey("stealth_mode")
    }

    val settingsFlow: Flow<AppSettingsState> = context.hxkDataStore.data.map { prefs ->
        val modelsCsv = prefs[Keys.AVAILABLE_MODELS]
        val models = if (modelsCsv.isNullOrBlank()) {
            AppSettingsState().availableModels
        } else {
            modelsCsv.split("|").filter { it.isNotBlank() }
        }
        AppSettingsState(
            aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: "https://bansos.gratis/v1",
            selectedModel = prefs[Keys.SELECTED_MODEL] ?: "deepseek-v4.1-flash-1017",
            availableModels = models,
            rtdbUrl = prefs[Keys.RTDB_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_RTDB_URL,
            csTelegram = prefs[Keys.CS_TELEGRAM] ?: "https://t.me/YSZDEV_ONE",
            csWhatsapp = prefs[Keys.CS_WHATSAPP] ?: "https://wa.me/6281514757150",
            csEmail = prefs[Keys.CS_EMAIL] ?: "mailto:cs.certer.apk@gmail.com",
            deviceBindingEnabled = prefs[Keys.DEVICE_BINDING] ?: true,
            idleTimeoutMinutes = prefs[Keys.IDLE_TIMEOUT_MIN] ?: 15,
            floatingEnabled = prefs[Keys.FLOATING_ENABLED] ?: false,
            overlayAlpha = prefs[Keys.OVERLAY_ALPHA] ?: 0.88f,
            overlayBgUri = prefs[Keys.OVERLAY_BG_URI] ?: "",
            overlayBgIsVideo = prefs[Keys.OVERLAY_BG_IS_VIDEO] ?: false,
            latestVersion = prefs[Keys.LATEST_VERSION] ?: 1,
            apkUrl = prefs[Keys.APK_URL] ?: "https://bansos.gratis/releases/hxkipaflox-latest.apk",
            updateCheckUrl = prefs[Keys.UPDATE_CHECK_URL] ?: "",
            chatOnboardingDone = prefs[Keys.CHAT_ONBOARDING_DONE] ?: false,
            stealthMode = prefs[Keys.STEALTH_MODE] ?: false
        )
    }

    suspend fun initFromAssetsIfNeeded() {
        val prefs = context.hxkDataStore.data.first()
        if (prefs[Keys.INITIALIZED_FROM_ASSET] == true) return
        val raw = runCatching {
            context.assets.open("config.json").bufferedReader().use { it.readText() }
        }.getOrNull()
        if (!raw.isNullOrBlank()) {
            importConfigJson(raw)
        }
        context.hxkDataStore.edit { it[Keys.INITIALIZED_FROM_ASSET] = true }
    }

    suspend fun setFloatingEnabled(enabled: Boolean) {
        context.hxkDataStore.edit { it[Keys.FLOATING_ENABLED] = enabled }
    }

    suspend fun setStealthMode(enabled: Boolean) {
        context.hxkDataStore.edit { it[Keys.STEALTH_MODE] = enabled }
    }

    suspend fun setOverlayAlpha(alpha: Float) {
        context.hxkDataStore.edit { it[Keys.OVERLAY_ALPHA] = alpha.coerceIn(0.25f, 1.0f) }
    }

    suspend fun setOverlayBackground(uri: String, isVideo: Boolean) {
        context.hxkDataStore.edit {
            it[Keys.OVERLAY_BG_URI] = uri
            it[Keys.OVERLAY_BG_IS_VIDEO] = isVideo
        }
    }

    suspend fun setSelectedModel(model: String) {
        context.hxkDataStore.edit { it[Keys.SELECTED_MODEL] = model }
    }

    suspend fun setAiBaseUrl(url: String) {
        context.hxkDataStore.edit { it[Keys.AI_BASE_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setRtdbUrl(url: String) {
        context.hxkDataStore.edit { it[Keys.RTDB_URL] = url.trim().trimEnd('/') }
    }

    suspend fun setDeviceBindingEnabled(enabled: Boolean) {
        context.hxkDataStore.edit { it[Keys.DEVICE_BINDING] = enabled }
    }

    suspend fun setChatOnboardingDone(done: Boolean) {
        context.hxkDataStore.edit { it[Keys.CHAT_ONBOARDING_DONE] = done }
    }

    suspend fun pushRemoteUpdate(latestVersion: Int, apkUrl: String, updateCheckUrl: String) {
        context.hxkDataStore.edit {
            it[Keys.LATEST_VERSION] = latestVersion
            it[Keys.APK_URL] = apkUrl.trim()
            if (updateCheckUrl.isNotBlank()) it[Keys.UPDATE_CHECK_URL] = updateCheckUrl.trim()
        }
    }

    suspend fun exportConfigJson(): String {
        val current = settingsFlow.first()
        val payload = AppConfigPayload(
            aiBaseUrl = current.aiBaseUrl,
            defaultModel = current.selectedModel,
            availableModels = current.availableModels,
            rtdbUrl = current.rtdbUrl,
            csTelegram = current.csTelegram,
            csWhatsapp = current.csWhatsapp,
            csEmail = current.csEmail,
            deviceBindingEnabled = current.deviceBindingEnabled,
            latestVersion = current.latestVersion,
            apkUrl = current.apkUrl,
            updateCheckUrl = current.updateCheckUrl
        )
        return json.encodeToString(payload)
    }

    suspend fun importConfigJson(rawJson: String): Result<AppConfigPayload> = runCatching {
        val parsed = json.decodeFromString<AppConfigPayload>(rawJson)
        context.hxkDataStore.edit { prefs ->
            prefs[Keys.AI_BASE_URL] = parsed.aiBaseUrl.trim().trimEnd('/')
            prefs[Keys.SELECTED_MODEL] = parsed.defaultModel
            if (parsed.availableModels.isNotEmpty()) {
                prefs[Keys.AVAILABLE_MODELS] = parsed.availableModels.joinToString("|")
            }
            prefs[Keys.RTDB_URL] = parsed.rtdbUrl.trim().trimEnd('/').ifBlank { DEFAULT_RTDB_URL }
            prefs[Keys.CS_TELEGRAM] = parsed.csTelegram
            prefs[Keys.CS_WHATSAPP] = parsed.csWhatsapp
            prefs[Keys.CS_EMAIL] = parsed.csEmail
            prefs[Keys.DEVICE_BINDING] = parsed.deviceBindingEnabled
            prefs[Keys.LATEST_VERSION] = parsed.latestVersion
            prefs[Keys.APK_URL] = parsed.apkUrl
            prefs[Keys.UPDATE_CHECK_URL] = parsed.updateCheckUrl
        }
        parsed
    }
}
