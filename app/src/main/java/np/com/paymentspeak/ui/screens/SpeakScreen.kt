package np.com.paymentspeak.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import np.com.paymentspeak.model.AnnouncementLanguage
import np.com.paymentspeak.model.PaymentDirection
import np.com.paymentspeak.service.PaymentNotificationListener
import np.com.paymentspeak.ui.SpeakUiState
import np.com.paymentspeak.ui.components.AdMobBanner
import np.com.paymentspeak.ui.theme.EmeraldPositive
import np.com.paymentspeak.ui.theme.EmeraldPositiveDark
import np.com.paymentspeak.ui.theme.NepalCrimson
import np.com.paymentspeak.ui.theme.NepalCrimsonDark
import np.com.paymentspeak.util.NepaliNumberWords
import kotlin.math.roundToInt

private val PRESET_AMOUNTS = listOf(50L, 100L, 250L, 500L, 1000L, 5000L)
private val WAVE_HEIGHTS = listOf(0.38f, 0.72f, 0.95f, 0.52f, 0.88f, 0.64f, 0.96f, 0.46f, 0.8f, 0.54f)

@Composable
fun SpeakScreen(
    uiState: SpeakUiState,
    onAmountChange: (String) -> Unit,
    onDirectionChange: (PaymentDirection) -> Unit,
    onPresetTap: (Long) -> Unit,
    onQuickAlert: (Long, PaymentDirection, String) -> Unit,
    onSpeakSubmit: () -> Unit,
    onReplayLast: () -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleSpeakMode: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onOpenUpdate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var listenerEnabled by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val enabled = NotificationManagerCompat
                    .getEnabledListenerPackages(context)
                    .contains(context.packageName)
                listenerEnabled = enabled
                if (enabled) {
                    PaymentNotificationListener.rebindIfNeeded(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val receivedColor = if (isDarkSurface) EmeraldPositiveDark else EmeraldPositive
    val sentColor = if (isDarkSurface) NepalCrimsonDark else NepalCrimson

    val lastRecord = uiState.history.firstOrNull()
    val previewAmount = lastRecord?.amount ?: uiState.amountInput.toLongOrNull()?.takeIf { it > 0 } ?: 500L
    val previewDirection = lastRecord?.direction ?: uiState.direction
    val script = NepaliNumberWords.buildScript(previewAmount, previewDirection)
    val displayAmount = lastRecord?.amount ?: uiState.amountInput.toLongOrNull()?.takeIf { it > 0 } ?: 0L

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val pendingUpdate = uiState.updateInfo
        if (pendingUpdate != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Update Ready (${pendingUpdate.latestVersion})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Installed ${uiState.currentVersion} · Tap to install latest APK",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onOpenUpdate,
                        modifier = Modifier.height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        Text("Update App", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Notification Auto-Speak Status Card + Quick Alert Test
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = if (listenerEnabled) receivedColor else sentColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = if (listenerEnabled) {
                                    "Auto-Speak Active"
                                } else {
                                    "Enable Auto-Speak Alerts"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (listenerEnabled) {
                                    "Speaks received & sent wallet or bank alerts"
                                } else {
                                    "Allow notification access to speak money received & sent"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!listenerEnabled) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            },
                            modifier = Modifier.height(44.dp),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            Text("Enable", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onQuickAlert(500L, PaymentDirection.RECEIVED, "eSewa Alert") },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "Alert: +Rs. 500",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = receivedColor,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = { onQuickAlert(250L, PaymentDirection.SENT, "Fonepay Alert") },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = "Alert: -Rs. 250",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = sentColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Live Voice Display Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = when {
                                uiState.isSpeaking -> "Speaking ${previewDirection.label.lowercase()} alert"
                                lastRecord != null -> "Last ${lastRecord.direction.label.lowercase()} · ${lastRecord.sourceApp}"
                                else -> "Ready to speak"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val prefix = if (displayAmount > 0L) {
                            if (previewDirection == PaymentDirection.SENT) "-" else "+"
                        } else {
                            ""
                        }
                        Text(
                            text = if (displayAmount > 0L) {
                                "$prefix${
                                    NepaliNumberWords.formatNpr(
                                        displayAmount,
                                        useDevanagari = uiState.language == AnnouncementLanguage.NEPALI
                                    )
                                }"
                            } else {
                                "Rs. 0"
                            },
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            color = if (displayAmount > 0L) {
                                if (previewDirection == PaymentDirection.SENT) sentColor else receivedColor
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }

                    VoiceWaveform(isSpeaking = uiState.isSpeaking)
                }

                // Spoken Script Box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (uiState.language != AnnouncementLanguage.ENGLISH) {
                                Text(
                                    text = "“${script.displayNepali}”",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (uiState.language != AnnouncementLanguage.NEPALI) {
                                Text(
                                    text = "“${script.displayEnglish}”",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (uiState.isSpeaking) {
                            Spacer(modifier = Modifier.width(10.dp))
                            Button(
                                onClick = onStopSpeaking,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface
                                )
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Stop", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        } else if (lastRecord != null) {
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = onReplayLast,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Replay", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                // Speaker, Mode & Volume Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onToggleSpeaker,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = if (uiState.speakerEnabled) {
                                Icons.AutoMirrored.Rounded.VolumeUp
                            } else {
                                Icons.AutoMirrored.Rounded.VolumeOff
                            },
                            contentDescription = null,
                            tint = if (uiState.speakerEnabled) receivedColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.speakerEnabled) "Speaker On" else "Muted",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    TextButton(
                        onClick = onToggleSpeakMode,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = uiState.speakMode.label,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Slider(
                            value = uiState.volume,
                            onValueChange = onVolumeChange,
                            valueRange = 0.1f..1.0f,
                            modifier = Modifier.width(74.dp),
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                        Text(
                            text = "${(uiState.volume * 100f).roundToInt()}%",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Google AdMob Banner positioned safely between cards
        AdMobBanner()

        // Thumb-Zone Payment Input & Speak Trigger
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Payment Amount (NPR)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    SingleChoiceSegmentedButtonRow {
                        PaymentDirection.entries.forEachIndexed { idx, dir ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = PaymentDirection.entries.size
                                ),
                                selected = uiState.direction == dir,
                                onClick = { onDirectionChange(dir) },
                                label = {
                                    Text(
                                        text = dir.label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = uiState.amountInput,
                    onValueChange = onAmountChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    prefix = {
                        Text(
                            text = "Rs. ",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (uiState.amountInput.isNotEmpty()) {
                            IconButton(onClick = { onAmountChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear amount"
                                )
                            }
                        }
                    },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSpeakSubmit() }),
                    isError = uiState.errorMsg != null,
                    supportingText = uiState.errorMsg?.let { msg -> { Text(msg) } },
                    shape = RoundedCornerShape(14.dp)
                )

                // 3x2 Preset Amount Grid (48dp touch height)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PRESET_AMOUNTS.chunked(3).forEach { rowAmounts ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowAmounts.forEach { amt ->
                                val selected = uiState.amountInput.toLongOrNull() == amt
                                OutlinedButton(
                                    onClick = { onPresetTap(amt) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp),
                                    colors = if (selected) {
                                        ButtonDefaults.outlinedButtonColors(
                                            containerColor = MaterialTheme.colorScheme.onSurface,
                                            contentColor = MaterialTheme.colorScheme.surface
                                        )
                                    } else {
                                        ButtonDefaults.outlinedButtonColors()
                                    }
                                ) {
                                    Text(
                                        text = "Rs. ${NepaliNumberWords.formatNepaliComma(amt)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onSpeakSubmit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.direction == PaymentDirection.SENT) {
                            "Speak Sent"
                        } else {
                            "Speak Received"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // App Version & Update Check Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = if (uiState.updateInfo != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "App ${uiState.currentVersion}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                uiState.isCheckingUpdate -> "Checking for updates..."
                                uiState.updateInfo != null -> "Update ${uiState.updateInfo.latestVersion} available"
                                else -> uiState.updateStatusMessage ?: "Tap to check for new APK release"
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOpenUpdate,
                    modifier = Modifier.height(44.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text(
                        text = if (uiState.updateInfo != null) "Update" else "Check Update",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceWaveform(isSpeaking: Boolean) {
    val transition = rememberInfiniteTransition(label = "waveform")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Row(
        modifier = Modifier.height(36.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        WAVE_HEIGHTS.forEachIndexed { idx, base ->
            val factor = if (isSpeaking) {
                val offset = if (idx % 2 == 0) pulse else (1.35f - pulse).coerceIn(0.3f, 1.0f)
                (base * offset).coerceIn(0.2f, 1.0f)
            } else {
                0.2f
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height((34 * factor).dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (isSpeaking) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }
    }
}
