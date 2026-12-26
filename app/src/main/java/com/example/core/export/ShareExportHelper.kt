package com.example.core.export

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.CalendarContract
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.core.domain.WorkspaceSnapshot
import java.io.File
import java.util.TimeZone

/**
 * Zero-permission sharing helpers via FileProvider + Android Intent choosers.
 * Supports WhatsApp, Email (Gmail/Mail), Google Drive, Telegram, and Calendar reminders
 * without requesting broad storage, contact, or calendar permissions.
 */
object ShareExportHelper {

    fun shareCsv(context: Context, snapshot: WorkspaceSnapshot, yearMonth: String): Result<Unit> = runCatching {
        val slug = sanitizeFileName(snapshot.workspace.name)
        val fileName = "RD_Finance_${slug}_${yearMonth}.csv"
        val file = prepareExportFile(context, fileName)
        file.outputStream().use { CsvExporter.writeToOutputStream(snapshot, it, TimeZone.getDefault()) }
        launchFileShareChooser(
            context = context,
            file = file,
            mimeType = "text/csv",
            subject = "Laporan CSV RD Finance — ${snapshot.workspace.name} ($yearMonth)",
            chooserTitle = "Bagikan CSV (WhatsApp / Email / Drive)"
        )
    }

    fun shareXlsx(context: Context, snapshot: WorkspaceSnapshot, yearMonth: String): Result<Unit> = runCatching {
        val slug = sanitizeFileName(snapshot.workspace.name)
        val fileName = "RD_Finance_${slug}_${yearMonth}.xlsx"
        val file = prepareExportFile(context, fileName)
        file.outputStream().use { XlsxExporter.writeToOutputStream(snapshot, it, TimeZone.getDefault()) }
        launchFileShareChooser(
            context = context,
            file = file,
            mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            subject = "Laporan XLSX RD Finance — ${snapshot.workspace.name} ($yearMonth)",
            chooserTitle = "Bagikan XLSX (WhatsApp / Email / Drive)"
        )
    }

    fun openCalendarReminder(
        context: Context,
        title: String,
        description: String,
        startMillis: Long = System.currentTimeMillis() + 86_400_000L
    ): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            putExtra(CalendarContract.Events.DESCRIPTION, description)
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 30 * 60_000L)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun openAppSettings(context: Context): Result<Unit> = runCatching {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    private fun prepareExportFile(context: Context, fileName: String): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        // Keep cache tidy by removing older temporary export files
        dir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 60 * 60_000L }
            ?.forEach { runCatching { it.delete() } }
        return File(dir, fileName)
    }

    private fun launchFileShareChooser(
        context: Context,
        file: File,
        mimeType: String,
        subject: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, "$subject\nDiekspor dari RD Finance (file tidak terenkripsi).")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(chooser)
    }

    fun sanitizeFileName(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .ifBlank { "rdfinance" }
}
