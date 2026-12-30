package com.nexvr.app.ui.mr

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexvr.app.config.ApiConfig
import com.nexvr.app.ui.theme.NexBlack
import com.nexvr.app.ui.theme.NexBorder
import com.nexvr.app.ui.theme.NexCyan
import com.nexvr.app.ui.theme.NexError
import com.nexvr.app.ui.theme.NexPurple
import com.nexvr.app.ui.theme.NexSuccess
import com.nexvr.app.ui.theme.NexSurfaceElevated
import com.nexvr.app.ui.theme.NexTextMuted
import com.nexvr.app.ui.theme.NexTextPrimary
import com.nexvr.app.ui.theme.NexTextSecondary
import com.nexvr.app.ui.theme.NexWarning
import com.nexvr.app.update.UpdateStatus
import com.nexvr.app.update.UpdateUiState

@Composable
fun SpatialUpdateApp(
    updateState: UpdateUiState,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onLaunchInstaller: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = NexCyan, modifier = Modifier.size(18.dp))
                Text("NEXVR In-App Updater", style = MaterialTheme.typography.titleMedium, color = NexCyan)
            }
            OutlinedButton(
                onClick = onCheckNow,
                enabled = updateState.status != UpdateStatus.CHECKING && updateState.status != UpdateStatus.DOWNLOADING,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = NexCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(4.dp))
                Text("Check Now", fontSize = 10.sp, color = NexCyan)
            }
        }

        // Version Comparison Card
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(
                1.dp,
                when {
                    updateState.isUpdateAvailable -> NexCyan
                    updateState.status == UpdateStatus.FAILED -> NexError
                    else -> NexBorder
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Installed Version:", fontSize = 11.sp, color = NexTextSecondary)
                    Text("v${updateState.currentVersion}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = NexTextPrimary)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Latest GitHub Release:", fontSize = 11.sp, color = NexTextSecondary)
                    Text(
                        text = updateState.latestRelease?.tagName ?: "—",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (updateState.isUpdateAvailable) NexCyan else NexSuccess
                    )
                }
                Text(
                    text = updateState.statusMessage,
                    fontSize = 11.sp,
                    color = when (updateState.status) {
                        UpdateStatus.UPDATE_AVAILABLE, UpdateStatus.READY_TO_INSTALL -> NexCyan
                        UpdateStatus.FAILED -> NexError
                        UpdateStatus.UP_TO_DATE -> NexSuccess
                        else -> NexTextSecondary
                    }
                )
            }
        }

        // Download & SHA-256 Verification Progress
        if (updateState.status == UpdateStatus.DOWNLOADING || updateState.status == UpdateStatus.VERIFYING) {
            LinearProgressIndicator(
                progress = { updateState.downloadProgress.coerceIn(0f, 1f) },
                color = NexCyan,
                trackColor = NexBlack,
                modifier = Modifier.fillMaxWidth().height(6.dp)
            )
            val pct = (updateState.downloadProgress * 100).toInt()
            val kbDone = updateState.downloadedBytes / 1024
            val kbTotal = updateState.totalBytes / 1024
            Text(
                text = if (kbTotal > 0) "$pct% ($kbDone KB / $kbTotal KB)" else "$kbDone KB downloaded...",
                fontSize = 10.sp,
                color = NexCyan
            )
        }

        // Action Buttons
        when (updateState.status) {
            UpdateStatus.UPDATE_AVAILABLE, UpdateStatus.FAILED -> {
                if (updateState.latestRelease != null) {
                    Button(
                        onClick = onDownloadAndInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = NexCyan, contentColor = NexBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Update Now (${updateState.latestRelease.tagName})", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
            UpdateStatus.READY_TO_INSTALL -> {
                if (updateState.needsInstallPermission) {
                    Button(
                        onClick = onGrantInstallPermission,
                        colors = ButtonDefaults.buttonColors(containerColor = NexWarning, contentColor = NexBlack),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Allow App Installs from NEXVR", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                Button(
                    onClick = onLaunchInstaller,
                    colors = ButtonDefaults.buttonColors(containerColor = NexSuccess, contentColor = NexBlack),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.InstallMobile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Install Verified Update", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
            UpdateStatus.UP_TO_DATE -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = NexSuccess, modifier = Modifier.size(15.dp))
                    Text("You have the latest NEXVR release.", fontSize = 11.sp, color = NexSuccess)
                }
            }
            else -> Unit
        }

        // SHA-256 Checksum & Changelog
        updateState.latestRelease?.let { rel ->
            Surface(
                color = NexBlack,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NexBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Release Changelog (${rel.tagName})", fontWeight = FontWeight.Bold, color = NexPurple, fontSize = 11.sp)
                    Text(rel.changelog, fontSize = 10.sp, color = NexTextSecondary)
                    (updateState.verifiedSha256 ?: updateState.expectedSha256)?.let { sha ->
                        Text(
                            text = "SHA-256: $sha",
                            fontSize = 9.sp,
                            color = if (updateState.verifiedSha256 != null) NexSuccess else NexTextMuted
                        )
                    }
                }
            }
        }

        // Installation Instructions
        Surface(
            color = NexSurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, NexBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("How In-App Updates Work", fontWeight = FontWeight.Bold, color = NexTextPrimary, fontSize = 11.sp)
                Text(
                    "1. NEXVR checks ${ApiConfig.UPDATE_API_URL} on launch (throttled) and manually.\n" +
                        "2. Downloads the release APK and verifies its SHA-256 checksum before install.\n" +
                        "3. Prompts Android's installer so you confirm once—preserving all settings, notes, and history.",
                    fontSize = 9.sp,
                    color = NexTextMuted
                )
            }
        }
    }
}
