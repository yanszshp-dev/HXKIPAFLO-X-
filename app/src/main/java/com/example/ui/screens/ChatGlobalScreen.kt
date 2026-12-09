package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ActiveSession
import com.example.data.remote.GlobalChatMessage
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.GlassOutlinedButton
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.ui.viewmodel.GlobalChatComposerState
import com.example.ui.viewmodel.GlobalMessagesStreamState

@Composable
fun ChatGlobalScreen(
    session: ActiveSession,
    streamState: GlobalMessagesStreamState,
    composerState: GlobalChatComposerState,
    onRefresh: () -> Unit,
    onAttachImage: (Uri) -> Unit,
    onClearPendingImage: () -> Unit,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var msgText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onAttachImage(it) }
    }

    val messages = (streamState as? GlobalMessagesStreamState.Success)?.messages.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .padding(bottom = 86.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Public, contentDescription = null, tint = Obsidian, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Column {
                    Text("room chat global".lc(), style = MaterialTheme.typography.titleMedium, color = Obsidian)
                    Text(
                        "${session.displayName.lc()} • ${session.role.name.lowercase()}".lc(),
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateGray
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                MonochromeBadge(text = "live", filled = true)
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("global_chat_refresh")) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "refresh chat", tint = Obsidian)
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (streamState) {
                GlobalMessagesStreamState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Obsidian, strokeWidth = 2.dp)
                        }
                    }
                }
                is GlobalMessagesStreamState.Error -> {
                    item {
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(streamState.message.lc(), style = MaterialTheme.typography.bodySmall, color = Obsidian)
                                GlassOutlinedButton(
                                    text = "coba muat ulang",
                                    icon = Icons.Rounded.Refresh,
                                    onClick = onRefresh
                                )
                            }
                        }
                    }
                }
                is GlobalMessagesStreamState.Success -> {
                    if (messages.isEmpty()) {
                        item {
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Text(
                                    "belum ada pesan. mulai percakapan global pertama sekarang.".lc(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateGray
                                )
                            }
                        }
                    }
                    items(messages, key = { it.id.ifBlank { "${it.senderName}_${it.timestamp}" } }) { msg ->
                        GlobalBubble(
                            msg = msg,
                            isMe = msg.isMine
                        )
                    }
                }
            }
        }

        if (composerState.pendingImageBase64 != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(FrostedSurface)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("foto siap dikirim ke global chat".lc(), style = MaterialTheme.typography.labelMedium, color = Obsidian)
                IconButton(onClick = onClearPendingImage, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "batal foto", tint = Obsidian, modifier = Modifier.size(16.dp))
                }
            }
        }

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp),
            shape = RoundedCornerShape(24.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = "kirim foto", tint = Obsidian)
                }
                OutlinedTextField(
                    value = msgText,
                    onValueChange = { msgText = it },
                    placeholder = { Text("pesan global (teks + foto)...".lc()) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("global_chat_input"),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PureWhite,
                        unfocusedBorderColor = PureWhite,
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        cursorColor = Obsidian
                    )
                )
                IconButton(
                    onClick = {
                        val txt = msgText
                        msgText = ""
                        onSendMessage(txt)
                    },
                    enabled = !composerState.isSending,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Obsidian)
                        .testTag("global_chat_send")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "kirim", tint = PureWhite)
                }
            }
        }
    }
}

@Composable
private fun GlobalBubble(
    msg: GlobalChatMessage,
    isMe: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMe) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!isMe) {
            Image(
                painter = painterResource(id = R.drawable.img_avatar_kepala),
                contentDescription = "avatar",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(PureWhite)
                    .border(1.dp, Obsidian, CircleShape)
            )
            Spacer(Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier
                .widthIn(max = 275.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(if (isMe) Obsidian else PureWhite)
                .border(1.dp, if (isMe) Obsidian else HairlineBorder, RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = msg.senderName.lc(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isMe) PureWhite else Obsidian
                )
                MonochromeBadge(text = msg.senderRole.lowercase(), filled = !isMe)
            }
            if (!msg.imageBase64.isNullOrBlank()) {
                val bmp = remember(msg.imageBase64) {
                    runCatching {
                        val bytes = Base64.decode(msg.imageBase64, Base64.DEFAULT)
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    }.getOrNull()
                }
                if (bmp != null) {
                    Spacer(Modifier.height(6.dp))
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "foto chat global",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                }
            }
            if (msg.text.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = msg.text.lc(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isMe) PureWhite else Obsidian
                )
            }
        }
    }
}
