package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccessCodeEntity
import com.example.data.local.ActiveSession
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppSettingsState
import com.example.data.local.DailyUsageEntity
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.SoftAsh
import com.example.ui.theme.lc
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    session: ActiveSession,
    account: AccessCodeEntity?,
    settings: AppSettingsState,
    weeklyUsage: List<DailyUsageEntity>,
    totalWeeklyUsage: Int,
    logs: List<ActivityLogEntity>,
    onToggleFloating: (Boolean) -> Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bannerImages = listOf(R.drawable.img_logo_panjang, R.drawable.img_banner_glass)
    val bannerTitles = listOf("hxkipaflox core engine", "liquid glass workspace")
    val pagerState = rememberPagerState(pageCount = { bannerImages.size })

    LaunchedEffect(Unit) {
        while (true) {
            delay(4000L)
            val next = (pagerState.currentPage + 1) % bannerImages.size
            pagerState.animateScrollToPage(next)
        }
    }

    val daysRemaining = account?.let {
        ((it.expiresAt - System.currentTimeMillis()) / 86_400_000L).coerceAtLeast(0L)
    } ?: 30L
    val limitMax = (account?.maxUses ?: 100).coerceAtLeast(1)
    val usedCount = account?.usedCount ?: 1
    val usagePercent = ((totalWeeklyUsage.toFloat() / (limitMax.coerceAtLeast(50)).toFloat()) * 100f)
        .coerceIn(5f, 100f)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Banner Auto-Slide Carousel
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(10.dp),
                shimmer = true
            ) {
                Column {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(144.dp)
                            .clip(RoundedCornerShape(18.dp))
                    ) { page ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(PureWhite)
                        ) {
                            Image(
                                painter = painterResource(id = bannerImages[page]),
                                contentDescription = bannerTitles[page].lc(),
                                contentScale = if (bannerImages[page] == R.drawable.img_logo_panjang) {
                                    ContentScale.Fit
                                } else {
                                    ContentScale.Crop
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xCCFFFFFF))
                                    .border(1.dp, HairlineBorder, RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = bannerTitles[page].lc(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Obsidian
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(bannerImages.size) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(5.dp)
                                    .width(if (selected) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(if (selected) Obsidian else SoftAsh)
                            )
                        }
                    }
                }
            }
        }

        // 2. Kartu Data Akun Rapi
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_avatar_kepala),
                            contentDescription = "avatar akun",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, Obsidian, CircleShape)
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = session.displayName.lc(),
                                style = MaterialTheme.typography.titleLarge,
                                color = Obsidian
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "kode: ${session.code.lowercase()}".lc(),
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateGray
                            )
                        }
                        MonochromeBadge(text = session.role.name.lowercase(), filled = true)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniBox(
                            label = "masa aktif",
                            value = "${daysRemaining}h",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniBox(
                            label = "max device",
                            value = if (settings.deviceBindingEnabled) "1 dev" else "bebas",
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniBox(
                            label = "status",
                            value = account?.status?.lowercase() ?: "approved",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 3. Statistik Grafik: Diagram Batang Mingguan + Circular Progress Limit (%)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassCard(
                    modifier = Modifier.weight(1.45f),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column {
                        Text(
                            text = "pemakaian mingguan".lc(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Obsidian
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$totalWeeklyUsage total request".lc(),
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                        Spacer(Modifier.height(12.dp))
                        WeeklyBarChart(
                            data = weeklyUsage,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp)
                        )
                    }
                }

                LiquidGlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "limit kuota".lc(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Obsidian
                        )
                        Spacer(Modifier.height(12.dp))
                        CircularLimitGauge(
                            percent = usagePercent,
                            modifier = Modifier.size(86.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "$usedCount / $limitMax sesi".lc(),
                            style = MaterialTheme.typography.labelSmall,
                            color = SlateGray
                        )
                    }
                }
            }
        }

        // 4. Toggle Aktivasi Floating Panel + Log Aktivitas Gabungan
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp),
                shimmer = true
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Obsidian),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = PureWhite
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "floating bubble panel".lc(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Obsidian
                        )
                        Text(
                            text = if (settings.floatingEnabled) {
                                "aktif melayang. matikan hanya lewat toggle ini.".lc()
                            } else {
                                "aktifkan bubble robot & alat melayang.".lc()
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateGray
                        )
                    }
                    Switch(
                        checked = settings.floatingEnabled,
                        onCheckedChange = { enable ->
                            val ok = onToggleFloating(enable)
                            if (!ok && enable) {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.testTag("floating_panel_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PureWhite,
                            checkedTrackColor = Obsidian,
                            uncheckedThumbColor = Charcoal,
                            uncheckedTrackColor = SoftAsh
                        )
                    )
                }
            }
        }

        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.History,
                                contentDescription = null,
                                tint = Obsidian,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "log aktivitas gabungan".lc(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Obsidian
                            )
                        }
                        MonochromeBadge(text = "${logs.size} log", filled = false)
                    }

                    if (logs.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = SlateGray, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("belum ada aktivitas tercatat.".lc(), style = MaterialTheme.typography.bodySmall, color = SlateGray)
                        }
                    } else {
                        val fmt = SimpleDateFormat("HH:mm", Locale.getDefault())
                        logs.take(10).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(FrostedSurface)
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MonochromeBadge(text = log.category, filled = false)
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = log.title.lc(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Obsidian
                                    )
                                    Text(
                                        text = log.detail.lc(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateGray
                                    )
                                }
                                Text(
                                    text = fmt.format(Date(log.timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateGray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(FrostedSurface)
            .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
        Text(
            text = label.lc(),
            style = MaterialTheme.typography.labelSmall,
            color = SlateGray
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value.lc(),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Obsidian
        )
    }
}

@Composable
private fun WeeklyBarChart(
    data: List<DailyUsageEntity>,
    modifier: Modifier = Modifier
) {
    val items = if (data.isNotEmpty()) data else listOf(
        DailyUsageEntity(0, "sen", 4),
        DailyUsageEntity(1, "sel", 7),
        DailyUsageEntity(2, "rab", 5),
        DailyUsageEntity(3, "kam", 11),
        DailyUsageEntity(4, "jum", 8),
        DailyUsageEntity(5, "sab", 6),
        DailyUsageEntity(6, "min", 3)
    )
    val maxVal = (items.maxOfOrNull { it.count } ?: 1).coerceAtLeast(1)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val count = items.size
            val slotW = size.width / count
            val barW = slotW * 0.48f
            items.forEachIndexed { idx, item ->
                val ratio = item.count.toFloat() / maxVal.toFloat()
                val barH = (size.height * ratio).coerceAtLeast(8f)
                val x = idx * slotW + (slotW - barW) / 2f
                val y = size.height - barH

                drawRoundRect(
                    color = SoftAsh,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                drawRoundRect(
                    color = Obsidian,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(12f, 12f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            items.forEach { item ->
                Text(
                    text = item.label.lc(),
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateGray
                )
            }
        }
    }
}

@Composable
private fun CircularLimitGauge(
    percent: Float,
    modifier: Modifier = Modifier
) {
    val animatedSweep by animateFloatAsState(
        targetValue = (percent / 100f) * 360f,
        animationSpec = tween(900),
        label = "limit_sweep"
    )

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            drawArc(
                color = SoftAsh,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                color = Obsidian,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Text(
            text = "${percent.toInt()}%",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Obsidian
        )
    }
}
