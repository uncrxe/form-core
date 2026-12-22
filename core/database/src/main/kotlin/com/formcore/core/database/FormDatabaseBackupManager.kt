package com.formcore.core.database

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.StandardCharsets

interface DatabaseSafetyBackupGateway {
    fun capturePhysicalSafetyBackup(reason: String)
    fun saveInternalAutoBackupJson(jsonContent: String, reason: String)
}

object NoOpDatabaseSafetyBackupGateway : DatabaseSafetyBackupGateway {
    override fun capturePhysicalSafetyBackup(reason: String) = Unit
    override fun saveInternalAutoBackupJson(jsonContent: String, reason: String) = Unit
}

class FormDatabaseBackupManager(
    private val context: Context,
    private val databaseName: String = "form_core.db",
) : DatabaseSafetyBackupGateway {

    private companion object {
        const val SAFETY_DIR_NAME = "db_safety_backup"
        const val AUTO_BACKUP_DIR_NAME = "auto_backups"
        const val MAX_AUTO_BACKUP_FILES = 3
    }

    fun capturePreMigrationBackupIfNeeded(targetVersion: Int) {
        val dbFile = context.getDatabasePath(databaseName)
        if (!dbFile.exists() || dbFile.length() == 0L) return
        val existingVersion = readSqliteUserVersion(dbFile)
        if (existingVersion in 1 until targetVersion) {
            copyDbFilesToBackup("pre_v${existingVersion}_to_v$targetVersion")
        }
    }

    override fun capturePhysicalSafetyBackup(reason: String) {
        copyDbFilesToBackup(sanitizeTag(reason))
    }

    override fun saveInternalAutoBackupJson(jsonContent: String, reason: String) {
        try {
            val dir = File(context.filesDir, AUTO_BACKUP_DIR_NAME).apply { mkdirs() }
            val safeReason = sanitizeTag(reason)
            val file = File(dir, "backup_${safeReason}_${System.currentTimeMillis()}.json")
            val temp = File(dir, "${file.name}.tmp")
            temp.writeText(jsonContent, StandardCharsets.UTF_8)
            if (temp.exists()) {
                if (!temp.renameTo(file)) {
                    temp.copyTo(file, overwrite = true)
                    temp.delete()
                }
            }
            pruneOldFiles(dir, MAX_AUTO_BACKUP_FILES)
        } catch (_: Throwable) {
            // Best-effort safety copy: do not block user actions on low disk warnings here.
        }
    }

    private fun copyDbFilesToBackup(tag: String) {
        try {
            val dbFile = context.getDatabasePath(databaseName)
            if (!dbFile.exists() || dbFile.length() == 0L) return
            val dir = File(context.filesDir, SAFETY_DIR_NAME).apply { mkdirs() }
            val timestamp = System.currentTimeMillis()
            val suffixes = listOf("", "-wal", "-shm")
            suffixes.forEach { suffix ->
                val src = File("${dbFile.absolutePath}$suffix")
                if (src.exists() && src.length() > 0L) {
                    val dst = File(dir, "${databaseName}_${tag}_${timestamp}$suffix")
                    src.copyTo(dst, overwrite = true)
                }
            }
            pruneOldFiles(dir, MAX_AUTO_BACKUP_FILES * 3)
        } catch (_: Throwable) {
            // Best-effort physical copy before migration or restore.
        }
    }

    private fun readSqliteUserVersion(dbFile: File): Int {
        readUserVersionFromHeader(dbFile)?.let { return it }
        return try {
            SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            ).use { sqlite ->
                sqlite.version
            }
        } catch (_: Throwable) {
            -1
        }
    }

    private fun readUserVersionFromHeader(dbFile: File): Int? {
        return try {
            if (dbFile.length() < 64L) return null
            RandomAccessFile(dbFile, "r").use { raf ->
                val header = ByteArray(64)
                raf.readFully(header)
                val magic = "SQLite format 3\u0000"
                for (i in 0 until 16) {
                    if (header[i].toInt() != magic[i].code) return null
                }
                ((header[60].toInt() and 0xFF) shl 24) or
                    ((header[61].toInt() and 0xFF) shl 16) or
                    ((header[62].toInt() and 0xFF) shl 8) or
                    (header[63].toInt() and 0xFF)
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun pruneOldFiles(dir: File, maxKeep: Int) {
        val files = dir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        if (files.size > maxKeep) {
            files.drop(maxKeep).forEach { it.delete() }
        }
    }

    private fun sanitizeTag(raw: String): String =
        raw.replace(Regex("[^A-Za-z0-9_-]"), "_").take(32).ifBlank { "snapshot" }
}
