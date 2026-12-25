package np.com.paymentspeak

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import np.com.paymentspeak.audio.PaymentSpeechEngine
import np.com.paymentspeak.model.AnnouncementLanguage
import np.com.paymentspeak.ui.SpeakViewModel
import np.com.paymentspeak.ui.screens.HistoryScreen
import np.com.paymentspeak.ui.screens.SpeakScreen
import np.com.paymentspeak.ui.theme.PaymentSpeakTheme
import np.com.paymentspeak.util.AppUpdateChecker
import np.com.paymentspeak.util.AppUpdateInfo
import java.io.File

private enum class BottomTab { SPEAK, HISTORY }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val systemDark = isSystemInDarkTheme()
            val engine = remember { PaymentSpeechEngine.getInstance(applicationContext) }
            var isDark by remember { mutableStateOf(engine.loadDarkTheme(systemDark)) }

            PaymentSpeakTheme(darkTheme = isDark) {
                PaymentSpeakApp(
                    isDark = isDark,
                    onToggleTheme = {
                        val next = !isDark
                        isDark = next
                        engine.saveDarkTheme(next)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSpeakApp(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    viewModel: SpeakViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(BottomTab.SPEAK) }
    var updateDismissed by remember { mutableStateOf(false) }
    var showUpdateStatusDialog by remember { mutableStateOf(false) }
    var pendingApkFile by remember { mutableStateOf<File?>(null) }
    var signatureConflictInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val file = pendingApkFile
                if (file != null && AppUpdateChecker.canInstallUpdates(context)) {
                    pendingApkFile = null
                    updateDismissed = true
                    if (AppUpdateChecker.hasSignatureConflict(context, file)) {
                        signatureConflictInfo = uiState.updateInfo
                    } else {
                        AppUpdateChecker.installApk(context, file)
                    }
                } else {
                    viewModel.checkForUpdates(force = false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val conflictUpdate = signatureConflictInfo
    val pendingUpdate = uiState.updateInfo
    if (conflictUpdate != null) {
        AlertDialog(
            onDismissRequest = {
                signatureConflictInfo = null
                updateDismissed = true
            },
            title = {
                Text(
                    text = "Reinstall Required (${conflictUpdate.latestVersion})",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "The currently installed app uses an older signing key, so Android cannot update it directly. Download ${conflictUpdate.latestVersion} first, uninstall the old app once, then install the new APK. Future updates will install automatically."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppUpdateChecker.openReleasePage(context, conflictUpdate.apkDownloadUrl)
                    }
                ) {
                    Text("Download APK")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        AppUpdateChecker.uninstallCurrentApp(context)
                    }
                ) {
                    Text("Uninstall Old App")
                }
            }
        )
    } else if (pendingUpdate != null && !updateDismissed) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isUpdatingApp) {
                    updateDismissed = true
                    showUpdateStatusDialog = false
                }
            },
            title = {
                Text(
                    text = if (uiState.isUpdatingApp) {
                        "Updating App..."
                    } else {
                        "Update Available (${pendingUpdate.latestVersion})"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (uiState.isUpdatingApp) {
                            "Preparing version ${pendingUpdate.latestVersion}..."
                        } else {
                            "A newer version of Payment Speak Nepal is ready."
                        }
                    )
                    if (uiState.isUpdatingApp) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isUpdatingApp,
                    onClick = {
                        viewModel.startInAppUpdate(
                            onReadyToInstall = { apkFile ->
                                showUpdateStatusDialog = false
                                if (AppUpdateChecker.hasSignatureConflict(context, apkFile)) {
                                    updateDismissed = true
                                    signatureConflictInfo = pendingUpdate
                                } else if (AppUpdateChecker.canInstallUpdates(context)) {
                                    updateDismissed = true
                                    AppUpdateChecker.installApk(context, apkFile)
                                } else {
                                    pendingApkFile = apkFile
                                    AppUpdateChecker.requestInstallPermission(context)
                                }
                            },
                            onFailed = {
                                updateDismissed = true
                                showUpdateStatusDialog = true
                            }
                        )
                    }
                ) {
                    Text(if (uiState.isUpdatingApp) "Updating..." else "Update App")
                }
            },
            dismissButton = {
                if (!uiState.isUpdatingApp) {
                    TextButton(
                        onClick = {
                            updateDismissed = true
                            showUpdateStatusDialog = false
                        }
                    ) {
                        Text("Later")
                    }
                }
            }
        )
    } else if (showUpdateStatusDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!uiState.isCheckingUpdate) showUpdateStatusDialog = false
            },
            title = {
                Text(
                    text = if (uiState.isCheckingUpdate) {
                        "Checking for Updates..."
                    } else {
                        "App Updates (${uiState.currentVersion})"
                    },
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (uiState.isCheckingUpdate) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Checking GitHub releases for a newer APK...")
                    } else {
                        Text(
                            text = uiState.updateStatusMessage
                                ?: "Installed version: ${uiState.currentVersion}"
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !uiState.isCheckingUpdate,
                    onClick = { viewModel.checkForUpdates(force = true) }
                ) {
                    Text("Check Again")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showUpdateStatusDialog = false
                        AppUpdateChecker.openReleasePage(
                            context,
                            "https://github.com/nsinternet/Payment-Speaker-Nepal/releases/latest"
                        )
                    }
                ) {
                    Text("Releases")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = "Payment Speak Nepal logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Payment Speak",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        AnnouncementLanguage.entries.forEachIndexed { idx, lang ->
                            SegmentedButton(
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = AnnouncementLanguage.entries.size
                                ),
                                selected = uiState.language == lang,
                                onClick = { viewModel.setLanguage(lang) },
                                label = {
                                    Text(
                                        text = lang.shortLabel,
                                        fontSize = 11.sp,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            updateDismissed = false
                            showUpdateStatusDialog = true
                            viewModel.checkForUpdates(force = true)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = "Check for app updates",
                            tint = if (uiState.updateInfo != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    IconButton(
                        onClick = {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "Enable payment notification listener"
                        )
                    }

                    IconButton(onClick = onToggleTheme) {
                        Icon(
                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Toggle theme"
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    ) {
                        NavigationBarItem(
                            selected = activeTab == BottomTab.SPEAK,
                            onClick = { activeTab = BottomTab.SPEAK },
                            icon = { Icon(Icons.Rounded.Mic, contentDescription = null) },
                            label = { Text("Speak", fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                        )
                        NavigationBarItem(
                            selected = activeTab == BottomTab.HISTORY,
                            onClick = { activeTab = BottomTab.HISTORY },
                            icon = { Icon(Icons.Rounded.History, contentDescription = null) },
                            label = {
                                val count = uiState.history.size
                                Text(
                                    text = if (count > 0) "History ($count)" else "History",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        )
                    }
                    Text(
                        text = "Developed by Connect Nepal",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp)
                    )
                }
            }
        }
    ) { innerPadding ->
        when (activeTab) {
            BottomTab.SPEAK -> SpeakScreen(
                uiState = uiState,
                onAmountChange = viewModel::onAmountInputChange,
                onDirectionChange = viewModel::setDirection,
                onPresetTap = { amt -> viewModel.recordAndSpeak(amt) },
                onQuickAlert = { amt, dir, src -> viewModel.recordAndSpeak(amt, dir, src) },
                onSpeakSubmit = viewModel::submitAmount,
                onReplayLast = {
                    uiState.history.firstOrNull()?.let { viewModel.speakAmount(it.amount, it.direction, it.id) }
                },
                onStopSpeaking = viewModel::stopSpeaking,
                onToggleSpeaker = viewModel::toggleSpeaker,
                onToggleSpeakMode = viewModel::toggleSpeakMode,
                onVolumeChange = viewModel::setVolume,
                onOpenUpdate = {
                    updateDismissed = false
                    showUpdateStatusDialog = true
                    if (uiState.updateInfo == null) {
                        viewModel.checkForUpdates(force = true)
                    }
                },
                modifier = Modifier.padding(innerPadding)
            )

            BottomTab.HISTORY -> HistoryScreen(
                uiState = uiState,
                onReplayItem = { item -> viewModel.speakAmount(item.amount, item.direction, item.id) },
                onClearHistory = viewModel::clearHistory,
                onGoToSpeak = { activeTab = BottomTab.SPEAK },
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
