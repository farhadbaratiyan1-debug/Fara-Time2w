package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import androidx.core.content.FileProvider
import java.io.File

class FaraNativeBridge(
    private val context: Context,
    private val notificationHelper: NotificationHelper,
    private val onThemeChanged: (isLight: Boolean) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun copyToClipboard(text: String): Boolean {
        return try {
            val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return false
            val clip = ClipData.newPlainText("Fara Time", text)
            clipboard.setPrimaryClip(clip)
            true
        } catch (_: Exception) {
            false
        }
    }

    @JavascriptInterface
    fun saveAndShareFile(rawFilename: String, content: String, mimeType: String): String {
        return try {
            val safeName = sanitizeFilename(rawFilename)
            val exportsDir = File(context.cacheDir, "exports").apply {
                if (!exists()) mkdirs()
            }
            val file = File(exportsDir, safeName)
            file.writeText(content, Charsets.UTF_8)

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )

            mainHandler.post {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = mimeType.ifBlank { "text/plain" }
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, safeName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(
                    shareIntent,
                    context.getString(R.string.share_chooser_title)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            }
            uri.toString()
        } catch (_: Exception) {
            ""
        }
    }

    @JavascriptInterface
    fun shareText(title: String, text: String) {
        mainHandler.post {
            try {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                val chooser = Intent.createChooser(
                    intent,
                    context.getString(R.string.share_chooser_title)
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (_: Exception) {
                // Ignore if no share target available
            }
        }
    }

    @JavascriptInterface
    fun hasNotificationPermission(): Boolean {
        return notificationHelper.hasPermission()
    }

    @JavascriptInterface
    fun showNotification(id: Int, title: String, body: String, ongoing: Boolean) {
        mainHandler.post {
            notificationHelper.showNotification(id, title, body, ongoing)
        }
    }

    @JavascriptInterface
    fun cancelNotification(id: Int) {
        mainHandler.post {
            notificationHelper.cancelNotification(id)
        }
    }

    @JavascriptInterface
    fun setTheme(isLight: Boolean) {
        mainHandler.post {
            onThemeChanged(isLight)
        }
    }

    private fun sanitizeFilename(name: String): String {
        val base = File(name).name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return base.ifBlank { "fara_time_report.txt" }
    }
}
