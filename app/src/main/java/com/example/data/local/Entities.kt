package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class UserRole {
    DEVELOPER,
    RESELLER,
    MEMBER
}

enum class CodeStatus {
    APPROVED,
    PENDING,
    REVOKED
}

@Entity(tableName = "access_codes")
data class AccessCodeEntity(
    @PrimaryKey val code: String,
    val role: String,
    val status: String,
    val createdBy: String,
    val createdAt: Long,
    val expiresAt: Long,
    val maxUses: Int,
    val usedCount: Int,
    val deviceId: String? = null,
    val displayName: String = "hxk user"
)

@Entity(tableName = "ai_messages")
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "assistant", "error"
    val content: String,
    val attachmentName: String? = null,
    val imageBase64: String? = null,
    val model: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isOfflineCached: Boolean = false
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val detail: String,
    val category: String, // "auth", "ai", "chat", "overlay", "admin", "update"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "floating_notes")
data class FloatingNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "daily_usage")
data class DailyUsageEntity(
    @PrimaryKey val dayIndex: Int, // 0..6 (mon..sun)
    val label: String,
    val count: Int,
    val updatedAt: Long = System.currentTimeMillis()
)
