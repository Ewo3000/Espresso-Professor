package com.espressoprofessor.app.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.espressoprofessor.app.BuildConfig
import com.espressoprofessor.app.network.ApkDownloadState
import com.espressoprofessor.app.network.AppReleaseInfo
import com.espressoprofessor.app.network.AppUpdateManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    release: AppReleaseInfo,
    appUpdateManager: AppUpdateManager,
    showSkipButton: Boolean,
    onDismiss: () -> Unit,
    onSkipVersion: ((String) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var downloadState by remember(release.tagName) {
        mutableStateOf<ApkDownloadState>(ApkDownloadState.Idle)
    }
    var downloadJob by remember(release.tagName) {
        mutableStateOf<Job?>(null)
    }
    var canInstallPackages by remember {
        mutableStateOf(appUpdateManager.canRequestPackageInstalls())
    }
    var awaitingInstallPermission by remember { mutableStateOf(false) }

    fun launchInstaller(apkFile: File) {
        runCatching {
            context.startActivity(appUpdateManager.createInstallApkIntent(apkFile))
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val allowed = appUpdateManager.canRequestPackageInstalls()
                canInstallPackages = allowed
                val ready = downloadState as? ApkDownloadState.ReadyToInstall
                if (awaitingInstallPermission && allowed && ready != null) {
                    awaitingInstallPermission = false
                    launchInstaller(ready.apkFile)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun startDownloadAndInstall() {
        downloadJob?.cancel()
        downloadJob = scope.launch {
            appUpdateManager.downloadApk(release).collect { state ->
                downloadState = state
                if (state is ApkDownloadState.ReadyToInstall) {
                    if (appUpdateManager.canRequestPackageInstalls()) {
                        launchInstaller(state.apkFile)
                    } else {
                        canInstallPackages = false
                    }
                }
            }
        }
    }

    val isDownloading = downloadState is ApkDownloadState.Downloading
    val readyFile = (downloadState as? ApkDownloadState.ReadyToInstall)?.apkFile

    AlertDialog(
        onDismissRequest = {
            downloadJob?.cancel()
            onDismiss()
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Update verfügbar",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${release.title} (${release.tagName})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Installiert: v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (release.apkSizeBytes > 0L) {
                            Text(
                                text = formatMegabytesGerman(release.apkSizeBytes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (release.releaseNotes.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        )
                    }
                }

                when (val state = downloadState) {
                    is ApkDownloadState.Downloading -> {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.totalBytes > 0L) {
                                val progress = (state.bytesRead.toFloat() / state.totalBytes.toFloat())
                                    .coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Lade APK… ${formatMegabytesGerman(state.bytesRead)} / ${formatMegabytesGerman(state.totalBytes)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                Text(
                                    text = "Lade APK… ${formatMegabytesGerman(state.bytesRead)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    is ApkDownloadState.ReadyToInstall -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (canInstallPackages) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = if (canInstallPackages) {
                                    "APK heruntergeladen und geprüft. Tippe auf „Jetzt installieren“."
                                } else {
                                    "APK heruntergeladen. Bitte erlaube einmalig „Aus dieser Quelle installieren“ in den Android-Einstellungen."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (canInstallPackages) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    is ApkDownloadState.Error -> {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    ApkDownloadState.Idle -> Unit
                }

                // Primary action button inside dialog body for comfortable thumb reach
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        readyFile != null && canInstallPackages -> {
                            Button(
                                onClick = { launchInstaller(readyFile) },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Jetzt installieren", fontWeight = FontWeight.Bold)
                            }
                        }

                        readyFile != null && !canInstallPackages -> {
                            Button(
                                onClick = {
                                    awaitingInstallPermission = true
                                    runCatching {
                                        context.startActivity(
                                            appUpdateManager.createUnknownSourcesSettingsIntent()
                                        )
                                    }
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Rounded.InstallMobile, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Installations-Erlaubnis öffnen", fontWeight = FontWeight.Bold)
                            }
                        }

                        else -> {
                            Button(
                                onClick = ::startDownloadAndInstall,
                                enabled = !isDownloading,
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDownloading) {
                                        "Wird heruntergeladen…"
                                    } else {
                                        "Herunterladen & installieren"
                                    },
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (release.htmlUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(release.htmlUrl))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Im Browser öffnen")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    downloadJob?.cancel()
                    onDismiss()
                }
            ) {
                Text("Später")
            }
        },
        dismissButton = if (showSkipButton && onSkipVersion != null) {
            {
                TextButton(
                    onClick = {
                        downloadJob?.cancel()
                        onSkipVersion(release.tagName)
                    }
                ) {
                    Text("Überspringen")
                }
            }
        } else {
            null
        }
    )
}

private fun formatMegabytesGerman(bytes: Long): String {
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return String.format(Locale.GERMANY, "%.1f MB", mb)
}
