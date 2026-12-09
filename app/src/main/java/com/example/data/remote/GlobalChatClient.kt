package com.example.data.remote

import android.content.Context
import com.example.data.local.DEFAULT_RTDB_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

data class GlobalChatMessage(
    val id: String = "",
    val senderName: String = "user",
    val senderRole: String = "MEMBER",
    val text: String = "",
    val imageBase64: String? = null,
    val timestamp: Long = 0L,
    val isMine: Boolean = false
)

class GlobalChatClient(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("hxk_rtdb_sent_ids", Context.MODE_PRIVATE)
    private val lock = Any()

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun getSentIds(): Set<String> = synchronized(lock) {
        prefs.getStringSet(KEY_SENT_IDS, emptySet())?.toSet().orEmpty()
    }

    private fun recordSentId(id: String) = synchronized(lock) {
        val current = prefs.getStringSet(KEY_SENT_IDS, emptySet())?.toMutableList().orEmpty().toMutableList()
        if (!current.contains(id)) {
            current.add(id)
        }
        val trimmed = if (current.size > 250) current.takeLast(250) else current
        prefs.edit().putStringSet(KEY_SENT_IDS, trimmed.toSet()).apply()
    }

    suspend fun fetchMessages(rtdbUrl: String): Result<List<GlobalChatMessage>> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = rtdbUrl.trim().trimEnd('/').ifBlank { DEFAULT_RTDB_URL }
            val endpoint = "$baseUrl/global_chat.json?orderBy=%22timestamp%22&limitToLast=80"
            val request = Request.Builder()
                .url(endpoint)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    val hint = if (response.code == 401 || response.code == 403) {
                        "akses database ditolak (${response.code}). pastikan rules rtdb sudah dipublish."
                    } else {
                        "gagal memuat chat global (http ${response.code})"
                    }
                    throw IOException(hint)
                }

                if (rawBody.isBlank() || rawBody == "null") {
                    return@runCatching emptyList()
                }

                val root = JSONObject(rawBody)
                val sentIds = getSentIds()
                val list = mutableListOf<GlobalChatMessage>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    val id = obj.optString("id").ifBlank { key }
                    val senderName = obj.optString("senderName", "user").ifBlank { "user" }
                    val senderRole = obj.optString("senderRole", "MEMBER").ifBlank { "MEMBER" }
                    val text = obj.optString("text", "")
                    val imageBase64 = obj.optString("imageBase64").takeIf { it.isNotBlank() && it != "null" }
                    val timestamp = obj.optLong("timestamp", 0L)
                    if (text.isBlank() && imageBase64 == null) continue
                    list.add(
                        GlobalChatMessage(
                            id = id,
                            senderName = senderName,
                            senderRole = senderRole,
                            text = text,
                            imageBase64 = imageBase64,
                            timestamp = timestamp,
                            isMine = sentIds.contains(key) || sentIds.contains(id)
                        )
                    )
                }
                list.sortedBy { it.timestamp }
            }
        }
    }

    suspend fun sendMessage(
        rtdbUrl: String,
        senderName: String,
        senderRole: String,
        text: String,
        imageBase64: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = rtdbUrl.trim().trimEnd('/').ifBlank { DEFAULT_RTDB_URL }
            val cleanText = text.trim().lowercase().take(1000)
            val cleanImg = imageBase64?.takeIf { it.isNotBlank() && it.length <= 600_000 }
            require(cleanText.isNotEmpty() || cleanImg != null) {
                "pesan atau foto tidak boleh kosong."
            }

            val safeRole = if (senderRole in ALLOWED_ROLES) senderRole else "MEMBER"
            val safeName = senderName.trim().lowercase().ifBlank { "user" }.take(60)
            val msgId = "msg_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"

            val payload = JSONObject().apply {
                put("id", msgId)
                put("senderName", safeName)
                put("senderRole", safeRole)
                put("timestamp", JSONObject().put(".sv", "timestamp"))
                if (cleanText.isNotEmpty()) {
                    put("text", cleanText)
                }
                if (cleanImg != null) {
                    put("imageBase64", cleanImg)
                }
            }

            recordSentId(msgId)
            val request = Request.Builder()
                .url("$baseUrl/global_chat/$msgId.json")
                .put(payload.toString().toRequestBody(JSON_MEDIA_TYPE))
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errDetail = response.body?.string().orEmpty().take(180)
                    val msg = if (response.code == 401 || response.code == 403) {
                        "ditolak rules rtdb (${response.code}). cek publish rules di firebase console."
                    } else {
                        "gagal kirim pesan (${response.code}): $errDetail"
                    }
                    throw IOException(msg.lowercase())
                }
            }
            Unit
        }
    }

    companion object {
        private const val KEY_SENT_IDS = "sent_message_ids"
        private val ALLOWED_ROLES = setOf("DEVELOPER", "RESELLER", "MEMBER")
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
