package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.Charcoal
import com.example.ui.theme.FrostedSurface
import com.example.ui.theme.GlassPrimaryButton
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.MonochromeBadge
import com.example.ui.theme.MonochromeLiquidBackground
import com.example.ui.theme.Obsidian
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateGray
import com.example.ui.theme.lc
import com.example.ui.viewmodel.LoginFormState

@Composable
fun SplashScreen() {
    val pulse by rememberInfiniteTransition(label = "splash_pulse").animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1000),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    MonochromeLiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassCard(
                shape = RoundedCornerShape(32.dp),
                contentPadding = PaddingValues(28.dp),
                shimmer = true
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.ic_hxk_logo),
                        contentDescription = "logo hxkipaflox",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                            .alpha(pulse)
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "hxkipaflox".lc(),
                        style = MaterialTheme.typography.displaySmall,
                        color = Obsidian
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "monochrome liquid glass suite".lc(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                    Spacer(Modifier.height(20.dp))
                    CircularProgressIndicator(
                        color = Obsidian,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun LoginScreen(
    state: LoginFormState,
    deviceBindingEnabled: Boolean,
    onCodeChanged: (String) -> Unit,
    onSubmit: () -> Unit
) {
    MonochromeLiquidBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_avatar_kepala),
                    contentDescription = "avatar hxkipaflox",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Obsidian, CircleShape)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "hxkipaflox".lc(),
                    style = MaterialTheme.typography.displaySmall,
                    color = Obsidian
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "masukkan kode akses 8 karakter".lc(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateGray,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    contentPadding = PaddingValues(22.dp),
                    shimmer = true
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MonochromeBadge(text = "auth gate", filled = true)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = Charcoal,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (deviceBindingEnabled) "device bind on" else "device bind off",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateGray
                                )
                            }
                        }

                        Spacer(Modifier.height(18.dp))

                        OutlinedTextField(
                            value = state.codeInput,
                            onValueChange = onCodeChanged,
                            label = { Text("kode akses (8 alfanumerik)".lc()) },
                            placeholder = { Text("xxxxxxxx".lc()) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Key, contentDescription = null, tint = Obsidian)
                            },
                            singleLine = true,
                            enabled = state.cooldownSeconds == 0 && !state.isLoading,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { onSubmit() }),
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Obsidian,
                                unfocusedBorderColor = HairlineBorder,
                                focusedLabelColor = Obsidian,
                                cursorColor = Obsidian,
                                focusedContainerColor = PureWhite,
                                unfocusedContainerColor = FrostedSurface
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_code_input")
                        )

                        Spacer(Modifier.height(10.dp))

                        AnimatedVisibility(
                            visible = state.errorMessage != null || state.cooldownSeconds > 0,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(FrostedSurface)
                                    .border(1.dp, Obsidian, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = Obsidian,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (state.cooldownSeconds > 0) {
                                            "rate limit aktif. coba lagi dalam ${state.cooldownSeconds}s".lc()
                                        } else {
                                            state.errorMessage.orEmpty().lc()
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Obsidian
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        GlassPrimaryButton(
                            text = when {
                                state.isLoading -> "memverifikasi..."
                                state.cooldownSeconds > 0 -> "terkunci (${state.cooldownSeconds}s)"
                                else -> "masuk ke sistem"
                            },
                            onClick = onSubmit,
                            enabled = state.codeInput.length == 8 && !state.isLoading && state.cooldownSeconds == 0,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "login_submit_button"
                        )
                    }
                }
            }
        }
    }
}
