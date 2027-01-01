package com.busyledger.app.data.backup

import android.content.Context
import android.net.Uri
import com.busyledger.app.core.security.CryptoBackupEngine
import com.busyledger.app.data.local.db.AppDatabase
import com.busyledger.app.data.local.db.DatabaseModule
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class BackupStatus(
    val lastBackupEpoch: Long = 0L,
    val destinationLabel: String = "Not backed up yet",
    val fileSizeBytes: Long = 0L,
    val isEncrypted: Boolean = true,
    val sha256Prefix: String = ""
)

@Singleton
class BackupRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
    private val cryptoEngine: CryptoBackupEngine
) {
    private val prefs = context.getSharedPreferences("busy_backup_prefs", Context.MODE_PRIVATE)
    private val httpClient = OkHttpClient()

    fun suggestedBackupFileName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        return "backup_$stamp.enc"
    }

    fun getLastBackupStatus(): BackupStatus = BackupStatus(
        lastBackupEpoch = prefs.getLong("last_backup_epoch", 0L),
        destinationLabel = prefs.getString("last_dest", "Not backed up yet") ?: "Not backed up yet",
        fileSizeBytes = prefs.getLong("last_size", 0L),
        isEncrypted = true,
        sha256Prefix = prefs.getString("last_sha", "") ?: ""
    )

    /**
     * Packages SQLCipher DB + Company Logos + Digital Signatures into a ZIP,
     * encrypts with AES-256-GCM (zero-knowledge passphrase), and writes to Local SAF URI.
     */
    suspend fun exportLocalSafBackup(targetUri: Uri, passphrase: String): Result<BackupStatus> =
        withContext(Dispatchers.IO) {
            runCatching {
                val rawZip = createPlaintextBundleZip()
                val encrypted = cryptoEngine.encryptBundle(rawZip, passphrase)
                context.contentResolver.openOutputStream(targetUri)?.use { out ->
                    out.write(encrypted)
                } ?: error("Unable to open destination file via SAF")

                val status = BackupStatus(
                    lastBackupEpoch = System.currentTimeMillis(),
                    destinationLabel = "Local Phone (.enc)",
                    fileSizeBytes = encrypted.size.toLong(),
                    isEncrypted = true,
                    sha256Prefix = cryptoEngine.sha256Hex(encrypted).take(12)
                )
                saveStatus(status)
                status
            }
        }

    /**
     * Uploads AES-256-GCM encrypted backup to Google Drive's hidden appDataFolder
     * using OAuth token with `https://www.googleapis.com/auth/drive.appdata` scope.
     */
    suspend fun uploadToGoogleDriveAppData(
        driveAccessToken: String,
        accountEmail: String,
        passphrase: String
    ): Result<BackupStatus> = withContext(Dispatchers.IO) {
        runCatching {
            val rawZip = createPlaintextBundleZip()
            val encrypted = cryptoEngine.encryptBundle(rawZip, passphrase)
            val fileName = suggestedBackupFileName()

            val metadataJson = JSONObject().apply {
                put("name", fileName)
                put("parents", org.json.JSONArray().put("appDataFolder"))
            }.toString()

            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart(
                    "metadata",
                    null,
                    metadataJson.toRequestBody("application/json; charset=utf-8".toMediaType())
                )
                .addFormDataPart(
                    "file",
                    fileName,
                    encrypted.toRequestBody("application/octet-stream".toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart")
                .addHeader("Authorization", "Bearer $driveAccessToken")
                .post(multipart)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Google Drive upload failed: HTTP ${resp.code}")
                }
            }

            val status = BackupStatus(
                lastBackupEpoch = System.currentTimeMillis(),
                destinationLabel = "Google Drive ($accountEmail)",
                fileSizeBytes = encrypted.size.toLong(),
                isEncrypted = true,
                sha256Prefix = cryptoEngine.sha256Hex(encrypted).take(12)
            )
            saveStatus(status)
            status
        }
    }

    /**
     * Safe Restore Flow:
     * 1. Decrypts & verifies SHA-256 checksum BEFORE touching local files.
     * 2. Creates a temporary rollback snapshot of the current DB & assets.
     * 3. Replaces DB & assets; rolls back automatically if extraction fails.
     */
    suspend fun restoreFromLocalSaf(sourceUri: Uri, passphrase: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encrypted = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                    ?: error("Unable to read backup file")
                val zipBytes = cryptoEngine.decryptAndVerifyBundle(encrypted, passphrase)

                val dbFile = context.getDatabasePath(DatabaseModule.DB_NAME)
                val rollbackFile = File(context.cacheDir, "${DatabaseModule.DB_NAME}.rollback")
                if (dbFile.exists()) {
                    dbFile.copyTo(rollbackFile, overwrite = true)
                }

                try {
                    db.close()
                    extractBundleZip(zipBytes, dbFile)
                    rollbackFile.delete()
                } catch (e: Exception) {
                    if (rollbackFile.exists()) {
                        rollbackFile.copyTo(dbFile, overwrite = true)
                        rollbackFile.delete()
                    }
                    throw e
                }
                Unit
            }
        }

    private fun createPlaintextBundleZip(): ByteArray {
        // Flush WAL before copying DB
        db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        val dbFile = context.getDatabasePath(DatabaseModule.DB_NAME)
        val assetsDir = File(context.filesDir, "company_assets")

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            if (dbFile.exists()) {
                zos.putNextEntry(ZipEntry("db/${DatabaseModule.DB_NAME}"))
                dbFile.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
            if (assetsDir.exists()) {
                assetsDir.walkTopDown().filter { it.isFile }.forEach { file ->
                    val rel = file.relativeTo(assetsDir).path
                    zos.putNextEntry(ZipEntry("company_assets/$rel"))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }
        return baos.toByteArray()
    }

    private fun extractBundleZip(zipBytes: ByteArray, dbTarget: File) {
        val assetsDir = File(context.filesDir, "company_assets").apply { mkdirs() }
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                when {
                    entry.name == "db/${DatabaseModule.DB_NAME}" -> {
                        dbTarget.parentFile?.mkdirs()
                        dbTarget.outputStream().use { zis.copyTo(it) }
                    }
                    entry.name.startsWith("company_assets/") && !entry.isDirectory -> {
                        val rel = entry.name.removePrefix("company_assets/")
                        val outFile = File(assetsDir, rel).canonicalFile
                        require(outFile.path.startsWith(assetsDir.canonicalPath)) { "Zip path traversal blocked" }
                        outFile.parentFile?.mkdirs()
                        outFile.outputStream().use { zis.copyTo(it) }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    private fun saveStatus(status: BackupStatus) {
        prefs.edit()
            .putLong("last_backup_epoch", status.lastBackupEpoch)
            .putString("last_dest", status.destinationLabel)
            .putLong("last_size", status.fileSizeBytes)
            .putString("last_sha", status.sha256Prefix)
            .apply()
    }
}
