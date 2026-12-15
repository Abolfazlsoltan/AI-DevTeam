package com.aidevteam.workspace

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * App-private local workspace. Multi-file agent proposals are validated,
 * reviewed and committed as one stored snapshot; paths never escape this store.
 */
class WorkspaceStore(context: Context) {
    private val appContext = context.applicationContext
    private val legacyPrefs = appContext.getSharedPreferences("workspace_database", Context.MODE_PRIVATE)
    private val workspaceDirectory = File(appContext.filesDir, "workspace").apply { mkdirs() }
    private val legacyAtomicDatabase = AtomicFile(File(workspaceDirectory, "workspace-database.json"))
    private val atomicDatabase = AtomicFile(File(workspaceDirectory, "workspace-database.enc"))
    private val crypto = WorkspaceCrypto()
    private val lock = Any()

    fun createProject(name: String, description: String = ""): WorkspaceProject = mutate { root ->
        val cleanName = name.trim()
        require(cleanName.isNotBlank()) { "نام پروژه را وارد کنید." }
        require(cleanName.length <= 70) { "نام پروژه بیش از حد طولانی است." }
        val projects = root.optJSONArray(PROJECTS) ?: JSONArray()
        require(projects.length() < 100) { "تعداد پروژه‌ها به سقف مجاز رسیده است." }
        val now = System.currentTimeMillis()
        val project = WorkspaceProject(WorkspaceIds.newId(), cleanName, description.trim().take(500), now, now)
        projects.put(project.encode())
        root.put(PROJECTS, projects)
        project
    }

    fun listProjects(): List<WorkspaceProject> = read { root ->
        val array = root.optJSONArray(PROJECTS) ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) array.optJSONObject(i)?.decodeProject()?.let(::add)
        }.sortedByDescending { it.updatedAt }
    }

    fun listFiles(projectId: String): List<WorkspaceFile> = read { root ->
        filesFor(root, projectId).sortedBy { it.path.lowercase() }
    }

    fun readFile(projectId: String, rawPath: String): WorkspaceFile? = read { root ->
        val path = WorkspacePolicy.validatePath(rawPath)
        filesFor(root, projectId).firstOrNull { it.path == path }
    }

    fun saveFile(projectId: String, rawPath: String, content: String): WorkspaceFile = mutate { root ->
        val path = WorkspacePolicy.validatePath(rawPath)
        validateContent(content)
        requireProject(root, projectId)
        val files = filesFor(root, projectId).toMutableList()
        val previous = files.firstOrNull { it.path == path }
        if (previous == null) {
            require(files.size < WorkspacePolicy.MAX_FILES_PER_PROJECT) {
                "تعداد فایل‌های پروژه به سقف مجاز رسیده است."
            }
            require(files.none { it.path.equals(path, ignoreCase = true) }) {
                "فایلی با همین نام (با تفاوت حروف بزرگ/کوچک) در پروژه وجود دارد."
            }
        }
        val total = WorkspacePolicy.calculateProjectBytes(files) -
            (previous?.content?.toByteArray(Charsets.UTF_8)?.size ?: 0) +
            content.toByteArray(Charsets.UTF_8).size
        require(total <= WorkspacePolicy.MAX_PROJECT_BYTES) { "حجم پروژه از سقف ۵ مگابایت عبور می‌کند." }
        if (previous != null) {
            addRevision(root, previous)
            files.removeAll { it.path == path }
        }
        val file = WorkspaceFile(
            projectId, path, content, System.currentTimeMillis(), (previous?.version ?: 0) + 1
        )
        files += file
        replaceFiles(root, projectId, files)
        touchProject(root, projectId)
        file
    }

    fun history(projectId: String, rawPath: String): List<FileRevision> = read { root ->
        val path = WorkspacePolicy.validatePath(rawPath)
        val array = root.optJSONArray(REVISIONS) ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) {
                val revision = array.optJSONObject(i)?.decodeRevision() ?: continue
                if (revision.projectId == projectId && revision.path == path) add(revision)
            }
        }.sortedByDescending { it.savedAt }
    }

    fun deletedPaths(projectId: String): List<String> = read { root ->
        val current = filesFor(root, projectId)
        val revisions = root.optJSONArray(REVISIONS) ?: JSONArray()
        val projectRevisions = buildList {
            for (index in 0 until revisions.length()) {
                val revision = revisions.optJSONObject(index)?.decodeRevision() ?: continue
                if (revision.projectId == projectId) add(revision)
            }
        }
        WorkspacePolicy.findDeletedPaths(projectRevisions, current)
    }

    fun restoreRevision(projectId: String, revision: FileRevision): WorkspaceFile {
        require(revision.projectId == projectId)
        return saveFile(projectId, revision.path, revision.content)
    }

    fun createChangeBatch(
        projectId: String,
        title: String,
        summary: String,
        proposedChanges: List<ProposedFileChange>
    ): ChangeBatch = mutate { root ->
        requireProject(root, projectId)
        require(proposedChanges.isNotEmpty()) { "هیچ تغییری برای بررسی ارائه نشده است." }
        require(proposedChanges.size <= WorkspacePolicy.MAX_CHANGES_PER_BATCH) {
            "تعداد تغییرات یک مرحله بیش از حد مجاز است."
        }
        val normalized = proposedChanges.map { change ->
            val path = WorkspacePolicy.validatePath(change.path)
            if (change.operation != FileOperation.DELETE) validateContent(change.content)
            change.copy(path = path)
        }
        require(normalized.map { it.path.lowercase() }.distinct().size == normalized.size) {
            "یک فایل در یک مرحله چند بار تغییر داده شده است."
        }
        val current = filesFor(root, projectId).associateBy { it.path }
        normalized.forEach { change ->
            when (change.operation) {
                FileOperation.CREATE -> require(change.path !in current) {
                    "فایل از قبل وجود دارد: " + change.path
                }
                FileOperation.UPDATE, FileOperation.DELETE -> require(change.path in current) {
                    "فایل برای تغییر پیدا نشد: " + change.path
                }
            }
        }
        // Capture the exact version the model reviewed. If a user edits the file
        // before approval, applying this batch will fail rather than overwrite newer work.
        val versioned = normalized.map { change ->
            change.copy(expectedVersion = current[change.path]?.version)
        }
        val classified = versioned.map { it.copy(risk = WorkspacePolicy.classify(it, versioned.size)) }
        val status = if (WorkspacePolicy.containsBlockedChange(classified)) {
            ChangeBatchStatus.BLOCKED
        } else ChangeBatchStatus.PENDING
        val batch = ChangeBatch(
            WorkspaceIds.newId(), projectId,
            title.trim().ifBlank { "تغییرات پیشنهادی تیم" }.take(90),
            summary.trim().take(1000), System.currentTimeMillis(), status, classified
        )
        val batches = root.optJSONArray(BATCHES) ?: JSONArray()
        batches.put(batch.encode())
        root.put(BATCHES, trimArray(batches, 100))
        batch
    }

    fun pendingBatches(projectId: String): List<ChangeBatch> = read { root ->
        val array = root.optJSONArray(BATCHES) ?: JSONArray()
        buildList {
            for (i in 0 until array.length()) {
                val batch = array.optJSONObject(i)?.decodeBatch() ?: continue
                if (batch.projectId == projectId &&
                    (batch.status == ChangeBatchStatus.PENDING || batch.status == ChangeBatchStatus.BLOCKED)
                ) add(batch)
            }
        }.sortedBy { it.createdAt }
    }

    fun getBatch(batchId: String): ChangeBatch? = read { findBatch(it, batchId) }

    fun applyBatch(batchId: String, approved: Boolean = false): ChangeBatch = mutate { root ->
        val batch = requireNotNull(findBatch(root, batchId)) { "مرحله تغییرات پیدا نشد." }
        require(batch.status == ChangeBatchStatus.PENDING) { "این مرحله قبلاً بررسی شده یا مسدود است." }
        require(!WorkspacePolicy.containsBlockedChange(batch.changes)) {
            "این مرحله شامل فایل محرمانه یا کلید امنیتی است و اجازه اعمال آن داده نمی‌شود."
        }
        require(approved || !WorkspacePolicy.requiresApproval(batch.changes)) {
            "برای این تغییر مهم، تأیید صریح لازم است."
        }

        val byPath = filesFor(root, batch.projectId).associateBy { it.path }.toMutableMap()
        batch.changes.forEach { change ->
            when (change.operation) {
                FileOperation.CREATE -> require(change.path !in byPath) {
                    "تعارض؛ فایل از زمان پیشنهاد ایجاد شده است: " + change.path
                }
                FileOperation.UPDATE, FileOperation.DELETE -> {
                    val currentFile = byPath[change.path]
                    require(currentFile != null) {
                        "تعارض؛ فایل برای تغییر وجود ندارد: " + change.path
                    }
                    require(WorkspacePolicy.expectedVersionMatches(currentFile.version, change.expectedVersion)) {
                        "تعارض نسخه در فایل ${change.path}؛ این فایل بعد از پیشنهاد تغییر کرده است. پیشنهاد جدید بساز تا تغییر کاربر حفظ شود."
                    }
                }
            }
        }

        batch.changes.forEach { change ->
            val old = byPath[change.path]
            if (old != null) addRevision(root, old)
            when (change.operation) {
                FileOperation.CREATE -> byPath[change.path] = WorkspaceFile(
                    batch.projectId, change.path, change.content, System.currentTimeMillis(), 1
                )
                FileOperation.UPDATE -> byPath[change.path] = WorkspaceFile(
                    batch.projectId, change.path, change.content, System.currentTimeMillis(), (old?.version ?: 0) + 1
                )
                FileOperation.DELETE -> byPath.remove(change.path)
            }
        }

        val resultFiles = byPath.values.toList()
        require(resultFiles.size <= WorkspacePolicy.MAX_FILES_PER_PROJECT) { "تعداد فایل‌های پروژه بیش از حد مجاز است." }
        require(WorkspacePolicy.calculateProjectBytes(resultFiles) <= WorkspacePolicy.MAX_PROJECT_BYTES) {
            "حجم پروژه پس از تغییرات از سقف مجاز عبور می‌کند."
        }
        replaceFiles(root, batch.projectId, resultFiles)
        touchProject(root, batch.projectId)
        setBatchStatus(root, batch.id, ChangeBatchStatus.APPLIED)
        batch.copy(status = ChangeBatchStatus.APPLIED)
    }

    fun rejectBatch(batchId: String): ChangeBatch = mutate { root ->
        val batch = requireNotNull(findBatch(root, batchId)) { "مرحله تغییرات پیدا نشد." }
        require(batch.status == ChangeBatchStatus.PENDING || batch.status == ChangeBatchStatus.BLOCKED) {
            "این مرحله قبلاً بررسی شده است."
        }
        setBatchStatus(root, batch.id, ChangeBatchStatus.REJECTED)
        batch.copy(status = ChangeBatchStatus.REJECTED)
    }

    private fun filesFor(root: JSONObject, projectId: String): List<WorkspaceFile> {
        val array = root.optJSONArray(FILES) ?: JSONArray()
        return buildList {
            for (i in 0 until array.length()) {
                val file = array.optJSONObject(i)?.decodeFile() ?: continue
                if (file.projectId == projectId) add(file)
            }
        }
    }

    private fun replaceFiles(root: JSONObject, projectId: String, replacement: List<WorkspaceFile>) {
        val current = root.optJSONArray(FILES) ?: JSONArray()
        val next = JSONArray()
        for (i in 0 until current.length()) {
            val item = current.optJSONObject(i) ?: continue
            if (item.optString("projectId") != projectId) next.put(item)
        }
        replacement.forEach { next.put(it.encode()) }
        root.put(FILES, next)
    }

    private fun requireProject(root: JSONObject, projectId: String): WorkspaceProject {
        val array = root.optJSONArray(PROJECTS) ?: JSONArray()
        for (i in 0 until array.length()) {
            val project = array.optJSONObject(i)?.decodeProject() ?: continue
            if (project.id == projectId) return project
        }
        error("پروژه پیدا نشد.")
    }

    private fun touchProject(root: JSONObject, projectId: String) {
        val array = root.optJSONArray(PROJECTS) ?: JSONArray()
        val next = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val project = item.decodeProject()
            next.put(if (project.id == projectId) {
                project.copy(updatedAt = System.currentTimeMillis()).encode()
            } else item)
        }
        root.put(PROJECTS, next)
    }

    private fun addRevision(root: JSONObject, file: WorkspaceFile) {
        val array = root.optJSONArray(REVISIONS) ?: JSONArray()
        array.put(FileRevision(file.projectId, file.path, file.content, file.updatedAt, file.version).encode())
        val sameFile = mutableListOf<JSONObject>()
        val otherFiles = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            if (item.optString("projectId") == file.projectId && item.optString("path") == file.path) {
                sameFile += item
            } else otherFiles.put(item)
        }
        sameFile.sortedByDescending { it.optLong("savedAt") }
            .take(WorkspacePolicy.MAX_REVISIONS_PER_FILE).forEach(otherFiles::put)
        root.put(REVISIONS, trimArray(otherFiles, 2000))
    }

    private fun findBatch(root: JSONObject, batchId: String): ChangeBatch? {
        val array = root.optJSONArray(BATCHES) ?: JSONArray()
        for (i in 0 until array.length()) {
            val batch = array.optJSONObject(i)?.decodeBatch() ?: continue
            if (batch.id == batchId) return batch
        }
        return null
    }

    private fun setBatchStatus(root: JSONObject, batchId: String, status: ChangeBatchStatus) {
        val array = root.optJSONArray(BATCHES) ?: JSONArray()
        val next = JSONArray()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val batch = item.decodeBatch()
            next.put(if (batch.id == batchId) batch.copy(status = status).encode() else item)
        }
        root.put(BATCHES, next)
    }

    private fun validateContent(content: String) {
        require(content.toByteArray(Charsets.UTF_8).size <= WorkspacePolicy.MAX_FILE_BYTES) {
            "اندازه هر فایل باید حداکثر ۲۵۶ کیلوبایت باشد."
        }
    }

    private fun <T> read(block: (JSONObject) -> T): T = synchronized(lock) { block(load()) }

    private fun <T> mutate(block: (JSONObject) -> T): T = synchronized(lock) {
        val root = load()
        val result = block(root)
        root.put("schemaVersion", STORAGE_SCHEMA_VERSION)
        persist(root)
        result
    }

    private fun load(): JSONObject {
        // AtomicFile.openRead() restores its .bak file when a process was
        // interrupted between startWrite() and finishWrite().
        val encryptedEnvelope = readAtomicSnapshot(atomicDatabase, "رمزگذاری‌شده")
        if (encryptedEnvelope != null) {
            val stored = crypto.decrypt(encryptedEnvelope).toString(Charsets.UTF_8)
            val root = try {
                JSONObject(stored)
            } catch (error: Exception) {
                throw IOException("ساختار پایگاه رمزگذاری‌شده خراب است؛ فایل اصلی حفظ شد.", error)
            }
            if (root.optInt("schemaVersion", 0) > STORAGE_SCHEMA_VERSION) {
                throw IOException("نسخه پایگاه داده از نسخه این برنامه جدیدتر است؛ ابتدا برنامه را به‌روزرسانی کن.")
            }
            return root
        }

        // One-time migration from the earlier plaintext AtomicFile store.
        val legacyEnvelope = readAtomicSnapshot(legacyAtomicDatabase, "قدیمی")
        if (legacyEnvelope != null) {
            val legacyText = legacyEnvelope.toString(Charsets.UTF_8)
            val root = try {
                JSONObject(legacyText)
            } catch (error: Exception) {
                throw IOException("نسخه قبلی فضای کاری خراب است؛ فایل اصلی حفظ شد.", error)
            }
            root.put("schemaVersion", STORAGE_SCHEMA_VERSION)
            persist(root)
            legacyAtomicDatabase.delete()
            return root
        }

        // One-time migration from the original SharedPreferences-based store.
        val legacy = legacyPrefs.getString(LEGACY_DATABASE_KEY, null)
        if (!legacy.isNullOrBlank()) {
            val root = try {
                JSONObject(legacy)
            } catch (error: Exception) {
                throw IOException("نسخه قدیمی فضای کاری قابل بازیابی نیست؛ داده اصلی حذف نشد.", error)
            }
            root.put("schemaVersion", STORAGE_SCHEMA_VERSION)
            persist(root)
            check(legacyPrefs.edit().remove(LEGACY_DATABASE_KEY).commit()) {
                "انتقال فضای کاری کامل شد اما پاک‌سازی داده موقت انجام نشد."
            }
            return root
        }
        return JSONObject().put("schemaVersion", STORAGE_SCHEMA_VERSION)
    }

    private fun readAtomicSnapshot(file: AtomicFile, label: String): ByteArray? {
        return try {
            file.openRead().use { it.readBytes() }
        } catch (_: FileNotFoundException) {
            null
        } catch (error: Exception) {
            throw IOException("فایل پایگاه فضای کاری ($label) قابل خواندن نیست؛ داده اصلی حفظ شد.", error)
        }
    }

    private fun persist(root: JSONObject) {
        val output = atomicDatabase.startWrite()
        try {
            val envelope = crypto.encrypt(root.toString().toByteArray(Charsets.UTF_8))
            output.write(envelope)
            output.flush()
            output.fd.sync()
            atomicDatabase.finishWrite(output)
        } catch (error: Exception) {
            atomicDatabase.failWrite(output)
            throw IOException("ذخیره اتمیک رمزگذاری‌شده فضای کاری ناموفق بود؛ نسخه قبلی حفظ شد.", error)
        }
    }

    private fun trimArray(array: JSONArray, max: Int): JSONArray {
        if (array.length() <= max) return array
        val result = JSONArray()
        for (i in (array.length() - max) until array.length()) result.put(array.get(i))
        return result
    }

    private fun WorkspaceProject.encode() = JSONObject()
        .put("id", id).put("name", name).put("description", description)
        .put("createdAt", createdAt).put("updatedAt", updatedAt)

    private fun JSONObject.decodeProject() = WorkspaceProject(
        optString("id"), optString("name"), optString("description"),
        optLong("createdAt"), optLong("updatedAt")
    )

    private fun WorkspaceFile.encode() = JSONObject()
        .put("projectId", projectId).put("path", path).put("content", content)
        .put("updatedAt", updatedAt).put("version", version)

    private fun JSONObject.decodeFile() = WorkspaceFile(
        optString("projectId"), optString("path"), optString("content"),
        optLong("updatedAt"), optInt("version", 1)
    )

    private fun FileRevision.encode() = JSONObject()
        .put("projectId", projectId).put("path", path).put("content", content)
        .put("savedAt", savedAt).put("version", version)

    private fun JSONObject.decodeRevision() = FileRevision(
        optString("projectId"), optString("path"), optString("content"),
        optLong("savedAt"), optInt("version", 1)
    )

    private fun ProposedFileChange.encode() = JSONObject()
        .put("path", path).put("operation", operation.name).put("content", content)
        .put("summary", summary).put("risk", risk.name)
        .put("expectedVersion", expectedVersion ?: JSONObject.NULL)

    private fun JSONObject.decodeChange() = ProposedFileChange(
        optString("path"),
        runCatching { FileOperation.valueOf(optString("operation")) }.getOrDefault(FileOperation.UPDATE),
        optString("content"), optString("summary"),
        runCatching { ReviewRisk.valueOf(optString("risk")) }.getOrDefault(ReviewRisk.MEDIUM),
        if (isNull("expectedVersion")) null else optInt("expectedVersion")
    )

    private fun ChangeBatch.encode() = JSONObject()
        .put("id", id).put("projectId", projectId).put("title", title)
        .put("summary", summary).put("createdAt", createdAt).put("status", status.name)
        .put("changes", JSONArray().also { array -> changes.forEach { array.put(it.encode()) } })

    private fun JSONObject.decodeBatch() = ChangeBatch(
        id = optString("id"),
        projectId = optString("projectId"),
        title = optString("title"),
        summary = optString("summary"),
        createdAt = optLong("createdAt"),
        status = runCatching { ChangeBatchStatus.valueOf(optString("status")) }
            .getOrDefault(ChangeBatchStatus.PENDING),
        changes = optJSONArray("changes").orEmpty().let { array ->
            buildList {
                for (i in 0 until array.length()) array.optJSONObject(i)?.decodeChange()?.let(::add)
            }
        }
    )

    private fun JSONArray?.orEmpty(): JSONArray = this ?: JSONArray()

    private companion object {
        const val STORAGE_SCHEMA_VERSION = 1
        const val LEGACY_DATABASE_KEY = "workspace_json_v1"
        const val PROJECTS = "projects"
        const val FILES = "files"
        const val REVISIONS = "revisions"
        const val BATCHES = "batches"
    }
}
