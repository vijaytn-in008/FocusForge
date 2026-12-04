package com.focusforge.app.data.repository

import android.content.Context
import android.net.Uri
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.BlockRunDao
import com.focusforge.app.data.local.dao.BlockedAppDao
import com.focusforge.app.data.local.dao.CustomBlockCategoryDao
import com.focusforge.app.data.local.dao.SessionDao
import com.focusforge.app.data.local.dao.TaskDao
import com.focusforge.app.data.local.dao.TimeBlockDao
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.BlockRunEntity
import com.focusforge.app.data.local.entity.BlockedAppEntity
import com.focusforge.app.data.local.entity.CustomBlockCategoryEntity
import com.focusforge.app.data.local.entity.SessionEntity
import com.focusforge.app.data.local.entity.TaskEntity
import com.focusforge.app.data.local.entity.TimeBlockEntity
import com.focusforge.app.data.model.SessionType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class BackupRestoreResult(
    val blocksCount: Int = 0,
    val tasksCount: Int = 0,
    val activitiesCount: Int = 0,
    val sessionsCount: Int = 0,
    val runsCount: Int = 0
)

data class KoorVaalJsonStatus(
    val exists: Boolean = false,
    val pathLabel: String = "Downloads/KoorVaal/koorvaal.json",
    val sizeBytes: Long = 0L,
    val lastModifiedMillis: Long = 0L,
    val isEncrypted: Boolean = false,
    val uri: Uri? = null
)

/**
 * Exports and restores KoorVaal local data (Time Blocks, Tasks, Activities,
 * Activity Logs, Sessions, Block Runs, Custom Categories, and Profile Name)
 * as a portable JSON file via Storage Access Framework.
 */
@Singleton
class BackupRestoreManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val timeBlockDao: TimeBlockDao,
    private val taskDao: TaskDao,
    private val activityDao: ActivityDao,
    private val sessionDao: SessionDao,
    private val blockRunDao: BlockRunDao,
    private val customCategoryDao: CustomBlockCategoryDao,
    private val blockedAppDao: BlockedAppDao,
    private val userPreferencesRepository: UserPreferencesRepository
) {
    suspend fun exportToPublicDownloads(): Result<Pair<String, BackupRestoreResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "koorvaal-backup-${java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())}.json"
            val (jsonString, result) = buildBackupPayload()
            writePublicDownload(fileName, "application/json", jsonString, replaceExisting = false) to result
        }
    }

    suspend fun exportEncryptedToPublicDownloads(
        fileNameOverride: String? = null,
        replaceExisting: Boolean = false
    ): Result<Pair<String, BackupRestoreResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = fileNameOverride
                ?: "koorvaal-backup-${java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())}.kvbak"
            val (jsonString, result) = buildBackupPayload()
            val encrypted = encryptPayload(jsonString)
            writePublicDownload(fileName, "application/octet-stream", encrypted, replaceExisting = replaceExisting) to result
        }
    }

    fun isAutoBackupEnabled(): Boolean =
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTOBACKUP_ENABLED, true)

    fun setAutoBackupEnabled(enabled: Boolean) {
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTOBACKUP_ENABLED, enabled)
            .apply()
        if (enabled) scheduleDailyAutoBackupAlarm()
    }

    fun lastAutoBackupTimeMillis(): Long =
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_AUTOBACKUP_MILLIS, 0L)

    fun getAutoBackupHour(): Int =
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_AUTOBACKUP_HOUR, 22)

    fun getAutoBackupMinute(): Int =
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_AUTOBACKUP_MINUTE, 0)

    fun setAutoBackupTime(hour: Int, minute: Int) {
        context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_AUTOBACKUP_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_AUTOBACKUP_MINUTE, minute.coerceIn(0, 59))
            .apply()
        if (isAutoBackupEnabled()) scheduleDailyAutoBackupAlarm()
    }

    fun scheduleDailyAutoBackupAlarm() {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? android.app.AlarmManager ?: return
        val hour = getAutoBackupHour()
        val minute = getAutoBackupMinute()
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            set(java.util.Calendar.HOUR_OF_DAY, hour)
            set(java.util.Calendar.MINUTE, minute)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            if (timeInMillis <= now) {
                add(java.util.Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = android.content.Intent(context, com.focusforge.app.scheduling.AutoBackupReceiver::class.java)
        val pi = android.app.PendingIntent.getBroadcast(
            context,
            9091,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        val showIntent = android.content.Intent(context, com.focusforge.app.MainActivity::class.java)
        val showPi = android.app.PendingIntent.getActivity(
            context,
            9092,
            showIntent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        try {
            am.setAlarmClock(android.app.AlarmManager.AlarmClockInfo(cal.timeInMillis, showPi), pi)
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }

    suspend fun runDailyAutoBackupIfDue(force: Boolean = false): Boolean {
        if (!isAutoBackupEnabled()) return false
        val prefs = context.getSharedPreferences(AUTOBACKUP_PREFS, Context.MODE_PRIVATE)
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        if (!force && prefs.getString(KEY_LAST_AUTOBACKUP_DATE, null) == today) return false
        if (!force) {
            val cal = java.util.Calendar.getInstance()
            val nowMinutes = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
            val targetMinutes = getAutoBackupHour() * 60 + getAutoBackupMinute()
            if (nowMinutes < targetMinutes) return false
        }
        val res = exportEncryptedToPublicDownloads(
            fileNameOverride = DAILY_AUTOBACKUP_FILENAME,
            replaceExisting = true
        )
        return if (res.isSuccess) {
            prefs.edit()
                .putString(KEY_LAST_AUTOBACKUP_DATE, today)
                .putLong(KEY_LAST_AUTOBACKUP_MILLIS, System.currentTimeMillis())
                .apply()
            true
        } else {
            false
        }
    }

    suspend fun exportToKoorVaalJson(encrypt: Boolean): Result<Pair<String, BackupRestoreResult>> = withContext(Dispatchers.IO) {
        runCatching {
            val (plainJson, result) = buildBackupPayload()
            val content = if (encrypt) {
                JSONObject().apply {
                    put("koorvaalEncrypted", true)
                    put("version", 1)
                    put("alg", "AES-256-GCM")
                    put("exportedAt", System.currentTimeMillis())
                    put("payload", encryptPayload(plainJson))
                }.toString(2)
            } else {
                plainJson
            }
            val path = writePublicDownload(
                fileName = KOORVAAL_JSON_FILENAME,
                mimeType = "application/json",
                content = content,
                replaceExisting = true
            )
            path to result
        }
    }

    suspend fun getKoorVaalJsonStatus(): KoorVaalJsonStatus = withContext(Dispatchers.IO) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val projection = arrayOf(
                android.provider.MediaStore.Downloads._ID,
                android.provider.MediaStore.Downloads.SIZE,
                android.provider.MediaStore.Downloads.DATE_MODIFIED
            )
            val selection = "${android.provider.MediaStore.Downloads.DISPLAY_NAME} = ?"
            resolver.query(
                android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                arrayOf(KOORVAAL_JSON_FILENAME),
                "${android.provider.MediaStore.Downloads.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val size = cursor.getLong(1)
                    val modifiedSec = cursor.getLong(2)
                    val uri = android.content.ContentUris.withAppendedId(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        id
                    )
                    val preview = runCatching {
                        resolver.openInputStream(uri)?.bufferedReader()?.use { r ->
                            val buf = CharArray(200)
                            val read = r.read(buf)
                            if (read > 0) String(buf, 0, read) else ""
                        } ?: ""
                    }.getOrDefault("")
                    return@withContext KoorVaalJsonStatus(
                        exists = true,
                        pathLabel = "Downloads/KoorVaal/$KOORVAAL_JSON_FILENAME",
                        sizeBytes = size,
                        lastModifiedMillis = modifiedSec * 1000L,
                        isEncrypted = preview.contains("\"koorvaalEncrypted\": true") || preview.contains("\"koorvaalEncrypted\":true") || preview.trim().startsWith(ENCRYPTED_PREFIX),
                        uri = uri
                    )
                }
            }
            KoorVaalJsonStatus(exists = false)
        } else {
            @Suppress("DEPRECATION")
            val file = java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                "KoorVaal/$KOORVAAL_JSON_FILENAME"
            )
            if (file.exists()) {
                val preview = runCatching { file.bufferedReader().use { it.readText().take(200) } }.getOrDefault("")
                KoorVaalJsonStatus(
                    exists = true,
                    pathLabel = file.absolutePath,
                    sizeBytes = file.length(),
                    lastModifiedMillis = file.lastModified(),
                    isEncrypted = preview.contains("\"koorvaalEncrypted\": true") || preview.contains("\"koorvaalEncrypted\":true") || preview.trim().startsWith(ENCRYPTED_PREFIX),
                    uri = Uri.fromFile(file)
                )
            } else {
                KoorVaalJsonStatus(exists = false)
            }
        }
    }

    suspend fun importFromKoorVaalJson(): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val status = getKoorVaalJsonStatus()
            val uri = status.uri ?: error("$KOORVAAL_JSON_FILENAME not found in Downloads/KoorVaal")
            importFromUri(uri).getOrThrow()
        }
    }

    suspend fun deleteKoorVaalJson(): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                val deleted = context.contentResolver.delete(
                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${android.provider.MediaStore.Downloads.DISPLAY_NAME} = ?",
                    arrayOf(KOORVAAL_JSON_FILENAME)
                )
                deleted > 0
            } else {
                @Suppress("DEPRECATION")
                val file = java.io.File(
                    android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                    "KoorVaal/$KOORVAAL_JSON_FILENAME"
                )
                if (file.exists()) file.delete() else false
            }
        }
    }

    private fun writePublicDownload(
        fileName: String,
        mimeType: String,
        content: String,
        replaceExisting: Boolean
    ): String {
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            if (replaceExisting) {
                runCatching {
                    resolver.delete(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        "${android.provider.MediaStore.Downloads.DISPLAY_NAME} = ?",
                        arrayOf(fileName)
                    )
                }
            }
            val values = android.content.ContentValues().apply {
                put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(android.provider.MediaStore.Downloads.MIME_TYPE, mimeType)
                put(android.provider.MediaStore.Downloads.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_DOWNLOADS}/KoorVaal")
            }
            val uri = resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create file in Downloads")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
            } ?: error("Could not write to Downloads")
            "Downloads/KoorVaal/$fileName"
        } else {
            @Suppress("DEPRECATION")
            val dir = java.io.File(
                android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                "KoorVaal"
            ).apply { mkdirs() }
            val outFile = java.io.File(dir, fileName)
            outFile.writeText(content, Charsets.UTF_8)
            outFile.absolutePath
        }
    }

    private fun deriveAesKey(): javax.crypto.spec.SecretKeySpec {
        val factory = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = javax.crypto.spec.PBEKeySpec(
            "KoorVaal-Vault-v1-2026".toCharArray(),
            "com.koorvaal.app.backup.salt".toByteArray(Charsets.UTF_8),
            12000,
            256
        )
        return javax.crypto.spec.SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    private fun encryptPayload(plainJson: String): String {
        val iv = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, deriveAesKey(), javax.crypto.spec.GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + cipherBytes.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
        return ENCRYPTED_PREFIX + android.util.Base64.encodeToString(combined, android.util.Base64.NO_WRAP)
    }

    private fun decryptPayloadIfEncrypted(raw: String): String {
        val trimmed = raw.trim()
        val effectivePayload = if (trimmed.startsWith("{")) {
            val wrapper = runCatching { JSONObject(trimmed) }.getOrNull()
            if (wrapper != null && wrapper.optBoolean("koorvaalEncrypted", false)) {
                wrapper.optString("payload", "")
            } else {
                return raw
            }
        } else {
            trimmed
        }
        if (!effectivePayload.startsWith(ENCRYPTED_PREFIX)) return raw
        val encoded = effectivePayload.removePrefix(ENCRYPTED_PREFIX)
        val combined = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
        require(combined.size > 12) { "Corrupted encrypted backup file" }
        val iv = combined.copyOfRange(0, 12)
        val cipherBytes = combined.copyOfRange(12, combined.size)
        val cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(javax.crypto.Cipher.DECRYPT_MODE, deriveAesKey(), javax.crypto.spec.GCMParameterSpec(128, iv))
        return String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
    }

    companion object {
        private const val ENCRYPTED_PREFIX = "KVBAK1:"
        private const val AUTOBACKUP_PREFS = "koorvaal_autobackup_prefs"
        private const val KEY_AUTOBACKUP_ENABLED = "autobackup_enabled"
        private const val KEY_AUTOBACKUP_HOUR = "autobackup_hour"
        private const val KEY_AUTOBACKUP_MINUTE = "autobackup_minute"
        private const val KEY_LAST_AUTOBACKUP_DATE = "last_autobackup_date"
        private const val KEY_LAST_AUTOBACKUP_MILLIS = "last_autobackup_millis"
        private const val DAILY_AUTOBACKUP_FILENAME = "koorvaal-daily-autobackup.kvbak"
        private const val KOORVAAL_JSON_FILENAME = "koorvaal.json"
    }

    suspend fun exportToUri(uri: Uri): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val (jsonString, result) = buildBackupPayload()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(jsonString.toByteArray(Charsets.UTF_8))
            } ?: error("Could not open backup output stream")
            result
        }
    }

    private suspend fun buildBackupPayload(): Pair<String, BackupRestoreResult> {
            val blocks = timeBlockDao.getAllBlocks().first()
            val tasks = taskDao.getAllTasks().first()
            val activities = activityDao.getActiveActivities().first()
            val logs = activityDao.getAllLogs().first()
            val sessions = sessionDao.getAllSessions().first()
            val runs = blockRunDao.getAllRuns().first()
            val categories = customCategoryDao.getAllCategoriesSync()
            val blockedApps = blockedAppDao.getAll().first()
            val userName = userPreferencesRepository.getUserName().first()
            val onboardingCompleted = userPreferencesRepository.isOnboardingCompleted().first()
            val msgPrefs = context.getSharedPreferences("koorvaal_message_prefs", Context.MODE_PRIVATE)
            val skipPrefs = context.getSharedPreferences("focusforge_skipped_blocks", Context.MODE_PRIVATE)

            val root = JSONObject().apply {
                put("schemaVersion", 2)
                put("app", "KoorVaal")
                put("exportedAt", System.currentTimeMillis())
                put("userName", userName)
                put("onboardingCompleted", onboardingCompleted)
                put("messageTemplates", JSONObject().apply {
                    put("reminder_template", msgPrefs.getString("reminder_template", "") ?: "")
                    put("completion_template", msgPrefs.getString("completion_template", "") ?: "")
                    put("app_block_template", msgPrefs.getString("app_block_template", "") ?: "")
                })
                put("skippedBlocksPrefs", JSONObject().apply {
                    put("skip_reasons_json", skipPrefs.getString("skip_reasons_json", "[]") ?: "[]")
                    put("skip_whole_days", JSONArray((skipPrefs.getStringSet("skip_whole_days", emptySet()) ?: emptySet()).toList()))
                    val perBlockSkips = JSONObject()
                    skipPrefs.all.forEach { (k, v) ->
                        if ((k.startsWith("skip_") || k.startsWith("started_")) && v is Set<*>) {
                            perBlockSkips.put(k, JSONArray(v.filterIsInstance<String>()))
                        }
                    }
                    put("perBlockKeys", perBlockSkips)
                })
                put("blockedApps", JSONArray().apply {
                    blockedApps.forEach { app ->
                        put(JSONObject().apply {
                            put("packageName", app.packageName)
                            put("appName", app.appName)
                            put("isBlocked", app.isBlocked)
                            put("addedAt", app.addedAt)
                        })
                    }
                })

                put("categories", JSONArray().apply {
                    categories.forEach { c ->
                        put(JSONObject().apply {
                            put("name", c.name)
                            put("emoji", c.emoji)
                            put("colorHex", c.colorHex)
                            put("defaultShieldProfile", c.defaultShieldProfile)
                            put("defaultDnsDistraction", c.defaultDnsDistraction)
                            put("defaultTimerAutoSuggest", c.defaultTimerAutoSuggest)
                            put("defaultDndEnabled", c.defaultDndEnabled)
                            put("uuid", c.uuid)
                            put("deleted", c.deleted)
                        })
                    }
                })

                put("dailyNotes", DailyNotesStorage.exportJsonArray(context))
                put("timeBlocks", JSONArray().apply {
                    blocks.forEach { b ->
                        put(JSONObject().apply {
                            put("name", b.name)
                            put("purpose", b.purpose)
                            put("tasks", b.tasks)
                            put("blockType", b.blockType)
                            put("focusType", b.focusType)
                            put("daysOfWeek", b.daysOfWeek)
                            put("specificDate", b.specificDate ?: JSONObject.NULL)
                            put("startMinuteOfDay", b.startMinuteOfDay)
                            put("endMinuteOfDay", b.endMinuteOfDay)
                            put("isEnabled", b.isEnabled)
                            put("createdAt", b.createdAt)
                            put("reminderMinuteOfDay", b.reminderMinuteOfDay ?: JSONObject.NULL)
                            put("focusIntervalMin", b.focusIntervalMin ?: JSONObject.NULL)
                            put("breakIntervalMin", b.breakIntervalMin ?: JSONObject.NULL)
                            put("reminderSoundMode", b.reminderSoundMode)
                            put("location", b.location)
                            put("uuid", b.uuid)
                            put("deleted", b.deleted)
                        })
                    }
                })

                put("tasks", JSONArray().apply {
                    tasks.forEach { t ->
                        put(JSONObject().apply {
                            put("title", t.title)
                            put("dueDate", t.dueDate ?: JSONObject.NULL)
                            put("status", t.status)
                            put("createdAt", t.createdAt)
                            put("doneAt", t.doneAt ?: JSONObject.NULL)
                            put("focusType", t.focusType)
                            put("nextSteps", t.nextSteps)
                            put("location", t.location)
                            put("uuid", t.uuid)
                            put("deleted", t.deleted)
                        })
                    }
                })

                put("activities", JSONArray().apply {
                    activities.forEach { a ->
                        put(JSONObject().apply {
                            put("oldId", a.id)
                            put("name", a.name)
                            put("goalType", a.goalType)
                            put("goalValue", a.goalValue ?: JSONObject.NULL)
                            put("archived", a.archived)
                            put("createdAt", a.createdAt)
                            put("focusType", a.focusType)
                            put("nextSteps", a.nextSteps)
                            put("location", a.location)
                            put("uuid", a.uuid)
                            put("deleted", a.deleted)
                        })
                    }
                })

                put("activityLogs", JSONArray().apply {
                    logs.forEach { l ->
                        put(JSONObject().apply {
                            put("activityId", l.activityId)
                            put("date", l.date)
                            put("minutes", l.minutes ?: JSONObject.NULL)
                            put("source", l.source)
                            put("createdAt", l.createdAt)
                            put("uuid", l.uuid)
                            put("deleted", l.deleted)
                        })
                    }
                })

                put("sessions", JSONArray().apply {
                    sessions.forEach { s ->
                        put(JSONObject().apply {
                            put("subject", s.subject)
                            put("topic", s.topic)
                            put("startTime", s.startTime)
                            put("durationMin", s.durationMin)
                            put("focusRating", s.focusRating)
                            put("type", s.type.name)
                        })
                    }
                })

                put("blockRuns", JSONArray().apply {
                    runs.forEach { r ->
                        put(JSONObject().apply {
                            put("blockId", r.blockId)
                            put("date", r.date)
                            put("startedAt", r.startedAt)
                            put("endedAt", r.endedAt ?: JSONObject.NULL)
                            put("attendance", r.attendance)
                            put("uuid", r.uuid)
                            put("deleted", r.deleted)
                        })
                    }
                })
            }

            return root.toString(2) to BackupRestoreResult(
                blocksCount = blocks.size,
                tasksCount = tasks.size,
                activitiesCount = activities.size,
                sessionsCount = sessions.size,
                runsCount = runs.size
            )
    }

    suspend fun importFromUri(uri: Uri): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read backup file")
            val jsonText = decryptPayloadIfEncrypted(raw)
            val root = JSONObject(jsonText)
            DailyNotesStorage.importJsonArray(context, root.optJSONArray("dailyNotes"))

            val savedName = root.optString("userName", "").trim()
            if (savedName.isNotBlank()) {
                userPreferencesRepository.setUserName(savedName)
            }
            if (root.has("onboardingCompleted")) {
                userPreferencesRepository.setOnboardingCompleted(root.optBoolean("onboardingCompleted", true))
            }
            root.optJSONObject("messageTemplates")?.let { tmpl ->
                val msgPrefs = context.getSharedPreferences("koorvaal_message_prefs", Context.MODE_PRIVATE).edit()
                listOf("reminder_template", "completion_template", "app_block_template").forEach { key ->
                    val v = tmpl.optString(key, "")
                    if (v.isNotBlank()) msgPrefs.putString(key, v)
                }
                msgPrefs.apply()
            }
            root.optJSONObject("skippedBlocksPrefs")?.let { skipObj ->
                val skipEditor = context.getSharedPreferences("focusforge_skipped_blocks", Context.MODE_PRIVATE).edit()
                val reasons = skipObj.optString("skip_reasons_json", "")
                if (reasons.isNotBlank()) skipEditor.putString("skip_reasons_json", reasons)
                skipObj.optJSONArray("skip_whole_days")?.let { arr ->
                    val set = mutableSetOf<String>()
                    for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { set.add(it) }
                    skipEditor.putStringSet("skip_whole_days", set)
                }
                skipObj.optJSONObject("perBlockKeys")?.let { perBlock ->
                    val keys = perBlock.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val arr = perBlock.optJSONArray(k) ?: continue
                        val set = mutableSetOf<String>()
                        for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { set.add(it) }
                        skipEditor.putStringSet(k, set)
                    }
                }
                skipEditor.apply()
            }
            root.optJSONArray("blockedApps")?.let { appsArr ->
                val appsToRestore = mutableListOf<BlockedAppEntity>()
                for (i in 0 until appsArr.length()) {
                    val o = appsArr.optJSONObject(i) ?: continue
                    val pkg = o.optString("packageName")
                    if (pkg.isBlank()) continue
                    appsToRestore.add(
                        BlockedAppEntity(
                            packageName = pkg,
                            appName = o.optString("appName", pkg),
                            isBlocked = o.optBoolean("isBlocked", true),
                            addedAt = o.optLong("addedAt", System.currentTimeMillis())
                        )
                    )
                }
                if (appsToRestore.isNotEmpty()) blockedAppDao.insertAll(appsToRestore)
            }

            val existingCategoryUuids = customCategoryDao.getAllCategoriesSync().map { it.uuid }.toMutableSet()
            val catArr = root.optJSONArray("categories") ?: JSONArray()
            for (i in 0 until catArr.length()) {
                val o = catArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingCategoryUuids) continue
                customCategoryDao.insert(
                    CustomBlockCategoryEntity(
                        name = o.optString("name", "Custom"),
                        emoji = o.optString("emoji", "📌"),
                        colorHex = o.optLong("colorHex", 0xFF10B981L),
                        defaultShieldProfile = o.optString("defaultShieldProfile", "RELAXED"),
                        defaultDnsDistraction = o.optBoolean("defaultDnsDistraction", false),
                        defaultTimerAutoSuggest = o.optBoolean("defaultTimerAutoSuggest", true),
                        defaultDndEnabled = o.optBoolean("defaultDndEnabled", false),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
            }

            val existingBlockUuids = timeBlockDao.getAllBlocks().first().map { it.uuid }.toMutableSet()
            var importedBlocks = 0
            val blockArr = root.optJSONArray("timeBlocks") ?: JSONArray()
            for (i in 0 until blockArr.length()) {
                val o = blockArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingBlockUuids) continue
                timeBlockDao.insertBlock(
                    TimeBlockEntity(
                        name = o.optString("name", "Focus"),
                        purpose = o.optString("purpose", ""),
                        tasks = o.optString("tasks", ""),
                        blockType = o.optString("blockType", "DEEP_WORK"),
                        focusType = o.optString("focusType", "DEEP_WORK"),
                        daysOfWeek = o.optString("daysOfWeek", "1,2,3,4,5"),
                        specificDate = if (o.isNull("specificDate")) null else o.optString("specificDate"),
                        startMinuteOfDay = o.optInt("startMinuteOfDay", 540),
                        endMinuteOfDay = o.optInt("endMinuteOfDay", 600),
                        isEnabled = o.optBoolean("isEnabled", true),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        reminderMinuteOfDay = if (o.isNull("reminderMinuteOfDay")) null else o.optInt("reminderMinuteOfDay"),
                        focusIntervalMin = if (o.isNull("focusIntervalMin")) null else o.optInt("focusIntervalMin"),
                        breakIntervalMin = if (o.isNull("breakIntervalMin")) null else o.optInt("breakIntervalMin"),
                        reminderSoundMode = o.optString("reminderSoundMode", "DEFAULT"),
                        location = o.optString("location", ""),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
                importedBlocks++
            }

            val existingTaskUuids = taskDao.getAllTasks().first().map { it.uuid }.toMutableSet()
            var importedTasks = 0
            val taskArr = root.optJSONArray("tasks") ?: JSONArray()
            for (i in 0 until taskArr.length()) {
                val o = taskArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingTaskUuids) continue
                taskDao.insertTask(
                    TaskEntity(
                        title = o.optString("title", "Task"),
                        dueDate = if (o.isNull("dueDate")) null else o.optString("dueDate"),
                        status = o.optString("status", "OPEN"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        doneAt = if (o.isNull("doneAt")) null else o.optLong("doneAt"),
                        focusType = o.optString("focusType", "DEEP_WORK"),
                        nextSteps = o.optString("nextSteps", ""),
                        location = o.optString("location", ""),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
                importedTasks++
            }

            val existingActUuids = activityDao.getActiveActivities().first().map { it.uuid }.toMutableSet()
            val oldIdToNewId = mutableMapOf<Long, Long>()
            var importedActs = 0
            val actArr = root.optJSONArray("activities") ?: JSONArray()
            for (i in 0 until actArr.length()) {
                val o = actArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingActUuids) continue
                val newId = activityDao.insertActivity(
                    ActivityEntity(
                        name = o.optString("name", "Activity"),
                        goalType = o.optString("goalType", "NONE"),
                        goalValue = if (o.isNull("goalValue")) null else o.optInt("goalValue"),
                        archived = o.optBoolean("archived", false),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        focusType = o.optString("focusType", "DEEP_WORK"),
                        nextSteps = o.optString("nextSteps", ""),
                        location = o.optString("location", ""),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
                val oldId = o.optLong("oldId", 0L)
                if (oldId > 0L) oldIdToNewId[oldId] = newId
                importedActs++
            }

            val existingLogUuids = activityDao.getAllLogs().first().map { it.uuid }.toMutableSet()
            val logArr = root.optJSONArray("activityLogs") ?: JSONArray()
            for (i in 0 until logArr.length()) {
                val o = logArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingLogUuids) continue
                val mappedActId = oldIdToNewId[o.optLong("activityId", 0L)] ?: continue
                activityDao.insertLog(
                    ActivityLogEntity(
                        activityId = mappedActId,
                        date = o.optString("date", ""),
                        minutes = if (o.isNull("minutes")) null else o.optInt("minutes"),
                        source = o.optString("source", "QUICK_TAP"),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
            }

            val existingSessionKeys = sessionDao.getAllSessions().first()
                .map { "${it.startTime}_${it.subject}_${it.durationMin}" }
                .toMutableSet()
            var importedSessions = 0
            val sessArr = root.optJSONArray("sessions") ?: JSONArray()
            for (i in 0 until sessArr.length()) {
                val o = sessArr.optJSONObject(i) ?: continue
                val startTime = o.optLong("startTime", 0L)
                val subject = o.optString("subject", "Focus")
                val durationMin = o.optInt("durationMin", 25)
                val key = "${startTime}_${subject}_${durationMin}"
                if (key in existingSessionKeys) continue
                val type = runCatching { SessionType.valueOf(o.optString("type", "DEEP")) }.getOrDefault(SessionType.DEEP)
                sessionDao.insert(
                    SessionEntity(
                        subject = subject,
                        topic = o.optString("topic", ""),
                        startTime = startTime,
                        durationMin = durationMin,
                        focusRating = o.optInt("focusRating", 5),
                        type = type
                    )
                )
                existingSessionKeys.add(key)
                importedSessions++
            }

            val existingRunUuids = blockRunDao.getAllRuns().first().map { it.uuid }.toMutableSet()
            var importedRuns = 0
            val runArr = root.optJSONArray("blockRuns") ?: JSONArray()
            for (i in 0 until runArr.length()) {
                val o = runArr.optJSONObject(i) ?: continue
                val uuid = o.optString("uuid")
                if (uuid.isNotBlank() && uuid in existingRunUuids) continue
                blockRunDao.insertRun(
                    BlockRunEntity(
                        blockId = o.optLong("blockId", 0L),
                        date = o.optString("date", ""),
                        startedAt = o.optLong("startedAt", System.currentTimeMillis()),
                        endedAt = if (o.isNull("endedAt")) null else o.optLong("endedAt"),
                        attendance = o.optString("attendance", "ATTENDED"),
                        uuid = uuid.ifBlank { java.util.UUID.randomUUID().toString() },
                        deleted = o.optBoolean("deleted", false)
                    )
                )
                importedRuns++
            }

            BackupRestoreResult(
                blocksCount = importedBlocks,
                tasksCount = importedTasks,
                activitiesCount = importedActs,
                sessionsCount = importedSessions,
                runsCount = importedRuns
            )
        }
    }
}
