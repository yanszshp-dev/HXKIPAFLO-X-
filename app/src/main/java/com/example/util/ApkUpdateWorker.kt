package com.example.util

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.BuildConfig
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppConfigPayload
import com.example.data.local.AppPreferencesManager
import com.example.data.local.HxkDatabase
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

class ApkUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result {
        val prefs = AppPreferencesManager(applicationContext)
        val db = HxkDatabase.getInstance(applicationContext)
        val settings = prefs.settingsFlow.first()

        var targetVersion = settings.latestVersion
        var targetApkUrl = settings.apkUrl

        // Check remote config.json if updateCheckUrl is provided
        if (settings.updateCheckUrl.isNotBlank()) {
            runCatching {
                val req = Request.Builder().url(settings.updateCheckUrl).get().build()
                httpClient.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val body = resp.body?.string().orEmpty()
                        val remoteCfg = json.decodeFromString<AppConfigPayload>(body)
                        targetVersion = remoteCfg.latestVersion
                        targetApkUrl = remoteCfg.apkUrl
                        prefs.pushRemoteUpdate(targetVersion, targetApkUrl, settings.updateCheckUrl)
                    }
                }
            }
        }

        val installedVersion = BuildConfig.VERSION_CODE
        if (targetVersion > installedVersion && targetApkUrl.startsWith("http")) {
            val fileName = "hxkipaflox-v$targetVersion.apk"
            val destFile = File(
                applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                fileName
            )
            if (destFile.exists()) destFile.delete()

            runCatching {
                val dm = applicationContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                val request = DownloadManager.Request(Uri.parse(targetApkUrl))
                    .setTitle("hxkipaflox update")
                    .setDescription("mengunduh pembaruan sistem...")
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_HIDDEN)
                    .setDestinationInExternalFilesDir(
                        applicationContext,
                        Environment.DIRECTORY_DOWNLOADS,
                        fileName
                    )
                    .setAllowedOverMetered(true)

                val downloadId = dm.enqueue(request)
                registerDownloadCompleteReceiver(applicationContext, downloadId, destFile)

                db.activityLogDao().insert(
                    ActivityLogEntity(
                        title = "auto-update diunduh",
                        detail = "versi v$targetVersion sedang diunduh di background",
                        category = "update"
                    )
                )
            }
        } else {
            db.activityLogDao().insert(
                ActivityLogEntity(
                    title = "cek update otomatis",
                    detail = "versi v$installedVersion sudah paling baru",
                    category = "update"
                )
            )
        }

        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "hxk_auto_update_work"

        fun schedulePeriodic(context: Context) {
            val req = PeriodicWorkRequestBuilder<ApkUpdateWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun triggerImmediate(context: Context) {
            val req = OneTimeWorkRequestBuilder<ApkUpdateWorker>().build()
            WorkManager.getInstance(context).enqueue(req)
        }

        private fun registerDownloadCompleteReceiver(
            context: Context,
            downloadId: Long,
            apkFile: File
        ) {
            val appCtx = context.applicationContext
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                    if (id == downloadId) {
                        runCatching { appCtx.unregisterReceiver(this) }
                        if (apkFile.exists()) {
                            launchApkInstaller(appCtx, apkFile)
                        }
                    }
                }
            }
            val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.registerReceiver(
                    appCtx,
                    receiver,
                    filter,
                    ContextCompat.RECEIVER_EXPORTED
                )
            } else {
                appCtx.registerReceiver(receiver, filter)
            }
        }

        @Suppress("DEPRECATION")
        fun launchApkInstaller(context: Context, apkFile: File) {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                val fallback = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { context.startActivity(fallback) }
            }
        }
    }
}
