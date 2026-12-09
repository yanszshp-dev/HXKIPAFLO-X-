package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreTime
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AccessCodeEntity
import com.example.data.local.ActiveSession
import com.example.data.local.AppSettingsState
import com.example.data.local.CodeStatus
import com.example.data.local.UserRole
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.util.DeviceUtils
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AdminPanelScreen(
    session: ActiveSession,
    settings: AppSettingsState,
    codes: List<AccessCodeEntity>,
    onCreateCode: (UserRole, String, Int, Int, String) -> Unit,
    onApproveCode: (String) -> Unit,
    onExtendCode: (String) -> Unit,
    onRevokeCode: (String) -> Unit,
    onDeleteCode: (String) -> Unit,
    onForceUpdate: (Int, String, String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDeveloper = session.role == UserRole.DEVELOPER
    var selectedRole by remember {
        mutableStateOf(if (isDeveloper) UserRole.RESELLER else UserRole.MEMBER)
    }
    var manualCode by remember { mutableStateOf("") }
    var validDays by remember { mutableStateOf("30") }
    var maxUses by remember { mutableStateOf("10") }
    var displayName by remember { mutableStateOf("") }

    var pushVersion by remember(settings.latestVersion) {
        mutableStateOf((settings.latestVersion + 1).toString())
    }
    var pushApkUrl by remember(settings.apkUrl) { mutableStateOf(settings.apkUrl) }
    var pushCheckUrl by remember(settings.updateCheckUrl) { mutableStateOf(settings.updateCheckUrl) }

    val dateFmt = remember { SimpleDateFormat("dd/MM/yy", Locale.getDefault()) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "kembali", tint = Obsidian)
                }
                Text(
                    text = "admin panel (${session.role.name.lowercase()})".lc(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = Obsidian
                )
            }
        }

        // Form Buat Kode Akses
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp),
                shimmer = true
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("buat kode akses baru".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Text(
                        text = if (isDeveloper) {
                            "developer membuat reseller/member langsung berstatus approved.".lc()
                        } else {
                            "reseller membuat kode member berstatus pending (wajib approve developer).".lc()
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateGray
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isDeveloper) {
                            RoleChip(
                                label = "reseller",
                                selected = selectedRole == UserRole.RESELLER,
                                onClick = { selectedRole = UserRole.RESELLER },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        RoleChip(
                            label = "member",
                            selected = selectedRole == UserRole.MEMBER,
                            onClick = { selectedRole = UserRole.MEMBER },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = manualCode,
                            onValueChange = { manualCode = it.filter { c -> c.isLetterOrDigit() }.take(8).uppercase() },
                            label = { Text("kode 8-char (opsional)".lc()) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        GlassOutlinedButton(
                            text = "acak",
                            icon = Icons.Rounded.Casino,
                            onClick = { manualCode = DeviceUtils.generateEightCharCode() }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = validDays,
                            onValueChange = { validDays = it.filter { c -> c.isDigit() } },
                            label = { Text("masa aktif (hari)".lc()) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = maxUses,
                            onValueChange = { maxUses = it.filter { c -> c.isDigit() } },
                            label = { Text("max device/sesi".lc()) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("nama user / label".lc()) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    GlassPrimaryButton(
                        text = "terbitkan kode akses",
                        icon = Icons.Rounded.Add,
                        onClick = {
                            onCreateCode(
                                selectedRole,
                                manualCode,
                                validDays.toIntOrNull() ?: 30,
                                maxUses.toIntOrNull() ?: 10,
                                displayName
                            )
                            manualCode = ""
                            displayName = ""
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "admin_create_code_button"
                    )
                }
            }
        }

        // Developer-only Force Update APK
        if (isDeveloper) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("push update apk (developer)".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                        OutlinedTextField(
                            value = pushVersion,
                            onValueChange = { pushVersion = it.filter { c -> c.isDigit() } },
                            label = { Text("latest version code".lc()) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pushApkUrl,
                            onValueChange = { pushApkUrl = it },
                            label = { Text("apk_url".lc()) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = pushCheckUrl,
                            onValueChange = { pushCheckUrl = it },
                            label = { Text("remote config.json url (opsional)".lc()) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        GlassPrimaryButton(
                            text = "force update",
                            icon = Icons.Rounded.SystemUpdate,
                            onClick = {
                                onForceUpdate(
                                    pushVersion.toIntOrNull() ?: (settings.latestVersion + 1),
                                    pushApkUrl,
                                    pushCheckUrl
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "admin_force_update_button"
                        )
                    }
                }
            }
        }

        // Tabel List Kode
        item {
            Text(
                text = "daftar kode akses (${codes.size})".lc(),
                style = MaterialTheme.typography.titleMedium,
                color = Obsidian
            )
        }

        items(codes, key = { it.code }) { item ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "${item.code.lowercase()} • ${item.displayName.lc()}",
                                style = MaterialTheme.typography.titleMedium,
                                color = Obsidian
                            )
                            Text(
                                text = "dibuat ${dateFmt.format(Date(item.createdAt))} • dipakai ${item.usedCount}/${item.maxUses}".lc(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateGray
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            MonochromeBadge(text = item.role.lowercase(), filled = false)
                            MonochromeBadge(
                                text = item.status.lowercase(),
                                filled = item.status == CodeStatus.APPROVED.name
                            )
                        }
                    }

                    if (isDeveloper) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (item.status != CodeStatus.APPROVED.name) {
                                IconButton(onClick = { onApproveCode(item.code) }) {
                                    Icon(Icons.Rounded.Check, contentDescription = "approve", tint = Obsidian)
                                }
                            }
                            IconButton(onClick = { onExtendCode(item.code) }) {
                                Icon(Icons.Rounded.MoreTime, contentDescription = "perpanjang 30 hari", tint = Obsidian)
                            }
                            if (item.status != CodeStatus.REVOKED.name && item.code != session.code) {
                                IconButton(onClick = { onRevokeCode(item.code) }) {
                                    Icon(Icons.Rounded.Block, contentDescription = "revoke", tint = Obsidian)
                                }
                            }
                            if (item.code != session.code) {
                                IconButton(onClick = { onDeleteCode(item.code) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "hapus", tint = Obsidian)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) Obsidian else FrostedSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) Obsidian else HairlineBorder)
    ) {
        Text(
            text = label.lc(),
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) PureWhite else Obsidian,
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp)
        )
    }
}
