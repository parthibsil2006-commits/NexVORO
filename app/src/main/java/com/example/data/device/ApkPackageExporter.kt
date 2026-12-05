package com.example.data.device

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class ApkPackageSummary(
    val versionName: String = "1.0",
    val versionCode: Long = 1L,
    val apkSizeBytes: Long = 0L,
    val sourcePath: String = "",
    val sourceAvailable: Boolean = false
) {
    val suggestedFileName: String
        get() = "NexvoroLauncher-v${versionName.ifBlank { "1.0" }}.apk"

    val formattedSizeMb: String
        get() = if (apkSizeBytes > 0L) String.format("%.1f MB", apkSizeBytes / (1024.0 * 1024.0)) else "Unknown"
}

/**
 * Zero-permission APK exporter & inspector.
 * Copies the currently installed base.apk (applicationInfo.sourceDir) via Storage Access Framework
 * or FileProvider share sheet so users can open and install it in ZArchiver without REQUEST_INSTALL_PACKAGES.
 */
class ApkPackageExporter(private val context: Context) {

    fun readApkPackageSummary(): ApkPackageSummary {
        val pm = context.packageManager
        val pkgName = context.packageName
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, 0)
            }
        }.getOrNull()

        val versionName = info?.versionName ?: "1.0"
        val versionCode = if (info != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        } else 1L

        val sourcePath = context.applicationInfo.sourceDir.orEmpty()
        val sourceFile = File(sourcePath)
        val available = sourcePath.isNotBlank() && sourceFile.exists() && sourceFile.canRead()
        val sizeBytes = if (available) sourceFile.length() else 0L

        return ApkPackageSummary(
            versionName = versionName,
            versionCode = versionCode,
            apkSizeBytes = sizeBytes,
            sourcePath = sourcePath,
            sourceAvailable = available
        )
    }

    suspend fun exportApkToUri(destUri: Uri): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val summary = readApkPackageSummary()
            if (!summary.sourceAvailable) {
                return@withContext Result.failure(IllegalStateException("Installed APK source package is unavailable on this device."))
            }
            val sourceFile = File(summary.sourcePath)
            var totalCopied = 0L
            context.contentResolver.openOutputStream(destUri)?.use { output ->
                FileInputStream(sourceFile).use { input ->
                    val buffer = ByteArray(32 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        totalCopied += read
                    }
                    output.flush()
                }
            } ?: return@withContext Result.failure(IllegalStateException("Could not open destination file in Downloads."))

            if (totalCopied <= 0L) {
                return@withContext Result.failure(IllegalStateException("Exported APK file was empty."))
            }
            Result.success(totalCopied)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun prepareShareableApkUri(): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            val summary = readApkPackageSummary()
            if (!summary.sourceAvailable) {
                return@withContext Result.failure(IllegalStateException("Installed APK source package is unavailable on this device."))
            }
            val exportDir = File(context.cacheDir, "apk_export").apply { mkdirs() }
            val stagedApk = File(exportDir, summary.suggestedFileName)
            FileInputStream(File(summary.sourcePath)).use { input ->
                FileOutputStream(stagedApk).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                stagedApk
            )
            Result.success(uri)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
