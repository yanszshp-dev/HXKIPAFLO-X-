package com.example.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiApiClient {
    private val json = Json { ignoreUnknownKeys = true }

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // 20 RPM sliding-window rate limiter + request queue
    private val queueMutex = Mutex()
    private val requestTimestamps = ArrayDeque<Long>()
    private val maxRpm = 20

    private suspend fun awaitRateLimitSlot() {
        queueMutex.withLock {
            while (true) {
                val now = System.currentTimeMillis()
                while (requestTimestamps.isNotEmpty() && now - requestTimestamps.first() >= 60_000L) {
                    requestTimestamps.removeFirst()
                }
                if (requestTimestamps.size < maxRpm) {
                    requestTimestamps.addLast(now)
                    return
                }
                val waitMs = (60_000L - (now - requestTimestamps.first())).coerceAtLeast(250L)
                delay(waitMs)
            }
        }
    }

    suspend fun sendChatCompletion(
        baseUrl: String,
        apiKey: String,
        model: String,
        history: List<Pair<String, String>>,
        userPrompt: String,
        extractedFileText: String? = null,
        imageBase64: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("api key belum diisi. atur AI_API_KEY di secrets panel ai studio atau di tab setting.")
            )
        }

        val normalizedBase = baseUrl.trim().trimEnd('/')
        val endpoint = if (normalizedBase.endsWith("/chat/completions")) {
            normalizedBase
        } else {
            "$normalizedBase/chat/completions"
        }

        val systemInstruction = buildString {
            append("kamu adalah asisten ai hxkipaflox. ")
            append("gaya bahasa wajib gahar, tegas, tajam, to-the-point, tanpa basa-basi, namun tetap akurat, objektif, dan cerdas. ")
            append("gunakan huruf kecil (lowercase) yang rapi dan terstruktur. ")
            append("aturan mutlak: jika user tanya soal update apk, jawab bahwa sistem update otomatis berjalan di background dan user tidak perlu melakukan apa-apa.")
        }

        val messagesJson = buildJsonArray {
            add(buildJsonObject {
                put("role", JsonPrimitive("system"))
                put("content", JsonPrimitive(systemInstruction))
            })
            history.takeLast(8).forEach { (role, content) ->
                add(buildJsonObject {
                    put("role", JsonPrimitive(role))
                    put("content", JsonPrimitive(content))
                })
            }

            val fullUserText = buildString {
                if (!extractedFileText.isNullOrBlank()) {
                    append("[lampiran teks dokumen]:\n")
                    append(extractedFileText)
                    append("\n\n")
                }
                append(userPrompt.ifBlank { "analisa lampiran ini secara tajam dan to-the-point." })
            }

            if (!imageBase64.isNullOrBlank()) {
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", JsonPrimitive("text"))
                            put("text", JsonPrimitive(fullUserText))
                        })
                        add(buildJsonObject {
                            put("type", JsonPrimitive("image_url"))
                            put("image_url", buildJsonObject {
                                put("url", JsonPrimitive("data:image/jpeg;base64,$imageBase64"))
                            })
                        })
                    })
                })
            } else {
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("content", JsonPrimitive(fullUserText))
                })
            }
        }

        val payload = buildJsonObject {
            put("model", JsonPrimitive(model))
            put("messages", messagesJson)
            put("temperature", JsonPrimitive(0.6))
        }.toString()

        var attempt = 0
        val maxAttempts = 3
        var backoffMs = 1200L
        var lastError: Throwable? = null

        while (attempt < maxAttempts) {
            attempt++
            awaitRateLimitSlot()
            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer $apiKey")
                    .addHeader("Content-Type", "application/json")
                    .post(payload.toRequestBody("application/json".toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val rawBody = response.body?.string().orEmpty()
                    if (response.isSuccessful) {
                        val content = parseAssistantContent(rawBody)
                        if (content.isNotBlank()) {
                            return@withContext Result.success(content.lowercase())
                        }
                        return@withContext Result.failure(IOException("respons ai kosong dari server"))
                    }
                    if (response.code == 429 || response.code >= 500) {
                        lastError = IOException("server error (${response.code}): ${rawBody.take(160)}")
                    } else {
                        return@withContext Result.failure(
                            IOException("request ditolak (${response.code}): ${rawBody.take(180)}")
                        )
                    }
                }
            } catch (e: Exception) {
                lastError = e
            }

            if (attempt < maxAttempts) {
                delay(backoffMs)
                backoffMs *= 2
            }
        }

        Result.failure(lastError ?: IOException("koneksi timeout ke endpoint ai"))
    }

    private fun parseAssistantContent(rawBody: String): String {
        val root = json.parseToJsonElement(rawBody).jsonObject
        val choices = root["choices"] as? JsonArray ?: return ""
        val first = choices.firstOrNull()?.jsonObject ?: return ""
        val message = first["message"]?.jsonObject ?: return ""
        val contentEl = message["content"] ?: return ""
        return when (contentEl) {
            is JsonPrimitive -> contentEl.content
            is JsonArray -> contentEl.joinToString("\n") {
                (it as? JsonObject)?.get("text")?.jsonPrimitive?.content.orEmpty()
            }
            else -> contentEl.toString()
        }.trim()
    }
}
