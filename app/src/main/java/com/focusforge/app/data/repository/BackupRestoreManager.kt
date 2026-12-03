package com.focusforge.app.data.repository

import android.content.Context
import android.net.Uri
import com.focusforge.app.data.local.dao.ActivityDao
import com.focusforge.app.data.local.dao.BlockRunDao
import com.focusforge.app.data.local.dao.CustomBlockCategoryDao
import com.focusforge.app.data.local.dao.SessionDao
import com.focusforge.app.data.local.dao.TaskDao
import com.focusforge.app.data.local.dao.TimeBlockDao
import com.focusforge.app.data.local.entity.ActivityEntity
import com.focusforge.app.data.local.entity.ActivityLogEntity
import com.focusforge.app.data.local.entity.BlockRunEntity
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
    private val userPreferencesRepository: UserPreferencesRepository
) {
    suspend fun exportToUri(uri: Uri): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val blocks = timeBlockDao.getAllBlocks().first()
            val tasks = taskDao.getAllTasks().first()
            val activities = activityDao.getActiveActivities().first()
            val logs = activityDao.getAllLogs().first()
            val sessions = sessionDao.getAllSessions().first()
            val runs = blockRunDao.getAllRuns().first()
            val categories = customCategoryDao.getAllCategoriesSync()
            val userName = userPreferencesRepository.getUserName().first()

            val root = JSONObject().apply {
                put("schemaVersion", 1)
                put("app", "KoorVaal")
                put("exportedAt", System.currentTimeMillis())
                put("userName", userName)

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

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: error("Could not open backup output stream")

            BackupRestoreResult(
                blocksCount = blocks.size,
                tasksCount = tasks.size,
                activitiesCount = activities.size,
                sessionsCount = sessions.size,
                runsCount = runs.size
            )
        }
    }

    suspend fun importFromUri(uri: Uri): Result<BackupRestoreResult> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not read backup file")
            val root = JSONObject(raw)

            val savedName = root.optString("userName", "").trim()
            if (savedName.isNotBlank()) {
                userPreferencesRepository.setUserName(savedName)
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
