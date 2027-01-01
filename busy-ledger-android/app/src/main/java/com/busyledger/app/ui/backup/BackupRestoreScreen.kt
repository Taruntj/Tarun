package com.busyledger.app.ui.backup

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.busyledger.app.data.backup.AutoBackupWorker
import com.busyledger.app.data.backup.BackupFrequency
import com.busyledger.app.data.backup.BackupRepository
import com.busyledger.app.data.backup.BackupStatus
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BackupRestoreScreen(backupRepository: BackupRepository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var status by remember { mutableStateOf(backupRepository.getLastBackupStatus()) }
    var passphrase by remember { mutableStateOf("") }
    var selectedFreq by remember { mutableStateOf(BackupFrequency.DAILY) }
    var wifiOnly by remember { mutableStateOf(true) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    val safExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri != null && passphrase.length >= 6) {
            scope.launch {
                val res = backupRepository.exportLocalSafBackup(uri, passphrase)
                res.onSuccess {
                    status = it
                    feedbackMsg = "Encrypted backup exported successfully (${it.fileSizeBytes / 1024} KB)."
                }.onFailure {
                    feedbackMsg = "Backup failed: ${it.message}"
                }
            }
        }
    }

    val safRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null && passphrase.length >= 6) {
            scope.launch {
                val res = backupRepository.restoreFromLocalSaf(uri, passphrase)
                res.onSuccess {
                    feedbackMsg = "Safe Restore complete! SHA-256 verified & data restored."
                }.onFailure {
                    feedbackMsg = "Restore failed (rolled back safely): ${it.message}"
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Secure Backup & Restore", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        // WhatsApp-Style Status Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text("AES-256-GCM End-to-End Encrypted", fontWeight = FontWeight.Bold)
                }
                val timeStr = if (status.lastBackupEpoch == 0L) "Never"
                else SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(status.lastBackupEpoch))
                Text("Last Backup: $timeStr", style = MaterialTheme.typography.bodySmall)
                Text("Location: ${status.destinationLabel}", style = MaterialTheme.typography.bodySmall)
                Text("Size: ${status.fileSizeBytes / 1024} KB", style = MaterialTheme.typography.bodySmall)
            }
        }

        // Zero-Knowledge Passphrase Warning
        OutlinedCard(
            colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f))
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(10.dp))
                Text(
                    "Zero-Knowledge Security: A forgotten backup passphrase or recovery key CANNOT be recovered by anyone.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        OutlinedTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = { Text("Backup Passphrase / Recovery Key (min 6 chars)") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )

        // Dual Backup Destinations
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { safExportLauncher.launch(backupRepository.suggestedBackupFileName()) },
                enabled = passphrase.length >= 6,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.PhoneAndroid, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Local (.enc)")
            }

            FilledTonalButton(
                onClick = {
                    feedbackMsg = "Google Sign-In (drive.appdata scope) ready for hidden appDataFolder upload."
                },
                enabled = passphrase.length >= 6,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Drive Backup")
            }
        }

        OutlinedButton(
            onClick = { safRestoreLauncher.launch(arrayOf("*/*")) },
            enabled = passphrase.length >= 6,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Restore, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Restore from Local .enc File (Safe Rollback)")
        }

        HorizontalDivider()
        Text("Auto-Backup Schedule (WorkManager)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(BackupFrequency.entries) { freq ->
                FilterChip(
                    selected = selectedFreq == freq,
                    onClick = {
                        selectedFreq = freq
                        AutoBackupWorker.schedule(context, freq, wifiOnly)
                    },
                    label = { Text(freq.label) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Back up over Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
            Switch(
                checked = wifiOnly,
                onCheckedChange = {
                    wifiOnly = it
                    AutoBackupWorker.schedule(context, selectedFreq, it)
                }
            )
        }

        feedbackMsg?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        }
    }
}
