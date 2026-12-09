package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.local.ActiveSession
import com.example.data.local.AppSettingsState
import com.example.service.ScreenScannerBridge
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.SoftAsh
import com.example.ui.theme.lc
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    session: ActiveSession,
    settings: AppSettingsState,
    initialCustomApiKey: String,
    onSelectModel: (String) -> Unit,
    onSaveAiConfig: (String, String) -> Unit,
    onOverlayAlphaChange: (Float) -> Unit,
    onOverlayBackgroundSelected: (Uri, Boolean) -> Unit,
    onResetOverlayBackground: () -> Unit,
    onToggleDeviceBinding: (Boolean) -> Unit,
    onExportConfigJson: suspend () -> String,
    onImportConfigJson: (String) -> Unit,
    onCheckUpdateNow: () -> Unit,
    onOpenAccountInfo: () -> Unit,
    onOpenAbout: () -> Unit,
    onLogout: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var permissionTick by remember { mutableIntStateOf(0) }
    var modelDropdownOpen by remember { mutableStateOf(false) }
    var showEndpointEditor by remember { mutableStateOf(false) }
    var baseUrlInput by remember(settings.aiBaseUrl) { mutableStateOf(settings.aiBaseUrl) }
    var customKeyInput by remember { mutableStateOf(initialCustomApiKey) }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissionTick++ }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { permissionTick++ }

    val overlayPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onOverlayBackgroundSelected(it, false) }
    }

    val overlayVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onOverlayBackgroundSelected(it, true) }
    }

    val exportConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val jsonText = onExportConfigJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray())
                    }
                    onShowMessage("config.json berhasil diekspor")
                }.onFailure {
                    onShowMessage("gagal mengekspor config.json")
                }
            }
        }
    }

    val importConfigLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    onImportConfigJson(text)
                }
            }.onFailure {
                onShowMessage("gagal membaca file config.json")
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val overlayGranted = remember(permissionTick) { Settings.canDrawOverlays(context) }
    val accessibilityGranted = remember(permissionTick) {
        ScreenScannerBridge.isAccessibilityEnabledInSettings(context)
    }
    val cameraGranted = remember(permissionTick) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val notifGranted = remember(permissionTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }
    val installGranted = remember(permissionTick) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Izin Sistem
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. izin sistem".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    PermissionRow(
                        label = "overlay floating bubble",
                        granted = overlayGranted,
                        icon = Icons.Rounded.Layers,
                        onRequest = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                            permissionTick++
                        }
                    )
                    PermissionRow(
                        label = "aksesibilitas (auto jawab & crop)",
                        granted = accessibilityGranted,
                        icon = Icons.Rounded.AccessibilityNew,
                        onRequest = {
                            ScreenScannerBridge.openAccessibilitySettings(context)
                        }
                    )
                    PermissionRow(
                        label = "storage / media (photo picker aman)",
                        granted = true,
                        icon = Icons.Rounded.PhotoLibrary,
                        onRequest = {
                            onShowMessage("menggunakan android photo picker & saf tanpa izin luas")
                        }
                    )
                    PermissionRow(
                        label = "kamera",
                        granted = cameraGranted,
                        icon = Icons.Rounded.CameraAlt,
                        onRequest = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }
                    )
                    PermissionRow(
                        label = "notifikasi",
                        granted = notifGranted,
                        icon = Icons.Rounded.Notifications,
                        onRequest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                    PermissionRow(
                        label = "install paket update",
                        granted = installGranted,
                        icon = Icons.Rounded.SystemUpdate,
                        onRequest = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                )
                                permissionTick++
                            }
                        }
                    )
                }
            }
        }

        // 2. Floating Panel (Slider Transparansi + Foto/Video ExoPlayer)
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("2. floating panel".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                        MonochromeBadge(text = "${(settings.overlayAlpha * 100).toInt()}%", filled = true)
                    }
                    Text("transparansi bubble & menu".lc(), style = MaterialTheme.typography.bodySmall, color = SlateGray)
                    Slider(
                        value = settings.overlayAlpha,
                        onValueChange = onOverlayAlphaChange,
                        valueRange = 0.35f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = Obsidian,
                            activeTrackColor = Obsidian,
                            inactiveTrackColor = SoftAsh
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassOutlinedButton(
                            text = "foto bg",
                            icon = Icons.Rounded.PhotoLibrary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                overlayPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        )
                        GlassOutlinedButton(
                            text = "video loop",
                            icon = Icons.Rounded.VideoLibrary,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                overlayVideoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            }
                        )
                    }
                    if (settings.overlayBgUri.isNotBlank()) {
                        GlassOutlinedButton(
                            text = "reset background default",
                            onClick = onResetOverlayBackground,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. Model AI & Endpoint Config
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. model ai & endpoint".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Box {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = FrostedSurface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, HairlineBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { modelDropdownOpen = true }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Obsidian, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(settings.selectedModel.lc(), style = MaterialTheme.typography.labelLarge, color = Obsidian)
                                }
                                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = Obsidian)
                            }
                        }
                        DropdownMenu(
                            expanded = modelDropdownOpen,
                            onDismissRequest = { modelDropdownOpen = false },
                            modifier = Modifier.background(PureWhite)
                        ) {
                            settings.availableModels.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.lc(), color = Obsidian) },
                                    onClick = {
                                        modelDropdownOpen = false
                                        onSelectModel(m)
                                    }
                                )
                            }
                        }
                    }

                    GlassOutlinedButton(
                        text = if (showEndpointEditor) "tutup konfigurasi endpoint" else "ubah endpoint ai / api key",
                        onClick = { showEndpointEditor = !showEndpointEditor },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(visible = showEndpointEditor) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = baseUrlInput,
                                onValueChange = { baseUrlInput = it },
                                label = { Text("ai base url".lc()) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = customKeyInput,
                                onValueChange = { customKeyInput = it },
                                label = { Text("custom api key (opsional override)".lc()) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            GlassPrimaryButton(
                                text = "simpan endpoint ai",
                                onClick = { onSaveAiConfig(baseUrlInput, customKeyInput) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(FrostedSurface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("chat global firebase".lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
                        MonochromeBadge(text = "tertanam otomatis", filled = true)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("device binding (1 device per kode)".lc(), style = MaterialTheme.typography.bodyMedium, color = Obsidian)
                        Switch(
                            checked = settings.deviceBindingEnabled,
                            onCheckedChange = onToggleDeviceBinding,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = Obsidian
                            )
                        )
                    }
                }
            }
        }

        // 4. Customer Service
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("4. customer service".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassOutlinedButton(
                            text = "telegram",
                            icon = Icons.Rounded.Send,
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalLink(context, settings.csTelegram, onShowMessage) }
                        )
                        GlassOutlinedButton(
                            text = "whatsapp",
                            icon = Icons.Rounded.SupportAgent,
                            modifier = Modifier.weight(1f),
                            onClick = { openExternalLink(context, settings.csWhatsapp, onShowMessage) }
                        )
                    }
                    GlassOutlinedButton(
                        text = "email support",
                        icon = Icons.Rounded.Email,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { openExternalLink(context, settings.csEmail, onShowMessage) }
                    )
                }
            }
        }

        // 5. Info Akun, About App, Logout
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("5. akun & aplikasi".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassOutlinedButton(
                            text = "info akun (${session.role.name.lowercase()})",
                            icon = Icons.Rounded.Person,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAccountInfo
                        )
                        GlassOutlinedButton(
                            text = "about app",
                            icon = Icons.Rounded.Info,
                            modifier = Modifier.weight(1f),
                            onClick = onOpenAbout
                        )
                    }
                    GlassPrimaryButton(
                        text = "logout sesi",
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        onClick = onLogout,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "settings_logout_button"
                    )
                }
            }
        }

        // 6. Backup / Restore config.json
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("6. backup / restore config.json".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassOutlinedButton(
                            text = "export json",
                            icon = Icons.Rounded.Backup,
                            modifier = Modifier.weight(1f),
                            onClick = { exportConfigLauncher.launch("config.json") }
                        )
                        GlassOutlinedButton(
                            text = "import json",
                            icon = Icons.Rounded.Restore,
                            modifier = Modifier.weight(1f),
                            onClick = { importConfigLauncher.launch(arrayOf("application/json", "*/*")) }
                        )
                    }
                }
            }
        }

        // 7. Auto-Update APK (Silent Background)
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("7. auto-update apk".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                        MonochromeBadge(text = "v${BuildConfig.VERSION_CODE} / target v${settings.latestVersion}", filled = false)
                    }
                    Text(
                        text = "sistem memeriksa config.json di background via workmanager dan mengunduh pembaruan otomatis via downloadmanager.".lc(),
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateGray
                    )
                    GlassOutlinedButton(
                        text = "cek sinkronisasi background",
                        icon = Icons.Rounded.SystemUpdate,
                        onClick = onCheckUpdateNow,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    icon: ImageVector,
    onRequest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(FrostedSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = Obsidian, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(label.lc(), style = MaterialTheme.typography.bodyMedium, color = Obsidian)
            Text(
                text = if (granted) "diizinkan" else "belum aktif",
                style = MaterialTheme.typography.labelSmall,
                color = SlateGray
            )
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = if (granted) FrostedSurface else Obsidian,
            border = androidx.compose.foundation.BorderStroke(1.dp, if (granted) HairlineBorder else Obsidian),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onRequest)
        ) {
            Text(
                text = if (granted) "aktif" else "izinkan",
                style = MaterialTheme.typography.labelMedium,
                color = if (granted) Charcoal else PureWhite,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

fun openExternalLink(context: Context, url: String, onFallbackMsg: (String) -> Unit) {
    val clean = url.trim()
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        val browserUrl = if (clean.startsWith("mailto:")) {
            "https://mail.google.com"
        } else clean
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(browserUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.onFailure {
            onFallbackMsg("tidak ada aplikasi pembuka untuk tautan ini")
        }
    }
}
