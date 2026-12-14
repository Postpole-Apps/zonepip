package com.postpole.zonepip.data

import androidx.room.withTransaction
import com.postpole.zonepip.engine.Catalog
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject
import javax.inject.Singleton

/** The backup file is not valid, or was written by a newer app version. */
class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Versioned JSON backup of all Room data, plus CSV export of items. Works on plain streams;
 * the UI supplies them from the Storage Access Framework, so no storage permission is needed.
 *
 * Format v2: `{"format":"postpole-backup","version":2,"exportedAt":<ms>,"items":[{"id","title","createdAt"}],"completedLevels":["tutorial-1",...]}`.
 * v1 files (no `completedLevels`) still import; they leave level progress untouched.
 * Add new tables as new top-level arrays and bump [FORMAT_VERSION]; keep reading older versions.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val db: AppDatabase,
    private val games: GameRepository? = null,
) {
    /** Writes the backup and returns the number of items exported. */
    suspend fun exportJson(out: OutputStream, now: Long = System.currentTimeMillis()): Int {
        val items = db.itemDao().getAll()
        val json = JSONObject()
            .put("format", FORMAT_NAME)
            .put("version", FORMAT_VERSION)
            .put("exportedAt", now)
            .put(
                "items",
                JSONArray().apply {
                    items.forEach {
                        put(
                            JSONObject()
                                .put("id", it.id)
                                .put("title", it.title)
                                .put("createdAt", it.createdAt),
                        )
                    }
                },
            )
        if (games != null) {
            json.put("completedLevels", JSONArray(games.completedLevels.first().sorted()))
        }
        out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        out.flush()
        return items.size
    }

    /**
     * Replaces all data with the backup's contents, atomically. The file is fully parsed and
     * validated first, so an invalid file leaves existing data untouched. Returns the item count.
     */
    suspend fun importJson(input: InputStream): Int {
        val text = readCapped(input)
        val items = parse(text)
        val completed = parseCompleted(text)
        db.withTransaction {
            val dao = db.itemDao()
            dao.deleteAll()
            dao.insertAll(items)
        }
        // v1 backups carry no progress: leave existing progress untouched.
        if (completed != null) games?.restoreCompleted(completed)
        return items.size
    }

    /** Cleared level ids from a v2+ backup, or null when the file has none. Unknown ids are dropped. */
    internal fun parseCompleted(text: String): Set<String>? {
        try {
            val array = JSONObject(text).optJSONArray("completedLevels") ?: return null
            if (array.length() > MAX_LEVELS) throw InvalidBackupException("Too many levels")
            val known = Catalog.orderedIds.toSet()
            return List(array.length()) { array.getString(it) }.filter { it in known }.toSet()
        } catch (e: JSONException) {
            throw InvalidBackupException("Malformed backup file", e)
        }
    }

    /** Writes Items as RFC 4180 CSV (header `id,title,createdAt`) and returns the row count. */
    suspend fun exportItemsCsv(out: OutputStream): Int {
        val items = db.itemDao().getAll()
        val csv = buildString {
            append("id,title,createdAt\r\n")
            items.forEach { append(it.id).append(',').append(csvCell(it.title)).append(',').append(it.createdAt).append("\r\n") }
        }
        out.write(csv.toByteArray(Charsets.UTF_8))
        out.flush()
        return items.size
    }

    /** Reads in chunks, failing as soon as more than [MAX_IMPORT_BYTES] have been read; strict UTF-8. */
    private fun readCapped(input: InputStream): String {
        val buffer = ByteArray(CHUNK_SIZE)
        val out = java.io.ByteArrayOutputStream()
        var total = 0L
        // Genuine I/O errors propagate as IOException (reported as a failure, not "invalid backup").
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_IMPORT_BYTES) throw InvalidBackupException("Backup file is too large")
            out.write(buffer, 0, n)
        }
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                .decode(java.nio.ByteBuffer.wrap(out.toByteArray()))
                .toString()
        } catch (e: java.nio.charset.CharacterCodingException) {
            throw InvalidBackupException("Backup file is not valid text", e)
        }
    }

    internal fun parse(text: String): List<Item> {
        try {
            val root = JSONObject(text)
            if (root.optString("format") != FORMAT_NAME) throw InvalidBackupException("Not a backup file")
            val version = root.getInt("version")
            if (version < 1 || version > FORMAT_VERSION) {
                throw InvalidBackupException("Unsupported backup version $version")
            }
            val array = root.getJSONArray("items")
            if (array.length() > MAX_ITEMS) throw InvalidBackupException("Too many items")
            val seen = HashSet<Long>()
            return List(array.length()) { i ->
                val o = array.getJSONObject(i)
                val id = o.getLong("id")
                if (id < 1) throw InvalidBackupException("Invalid item id $id")
                if (!seen.add(id)) throw InvalidBackupException("Duplicate item id $id")
                val title = o.getString("title")
                if (title.length > MAX_TITLE_CHARS) throw InvalidBackupException("Item title too long")
                Item(id = id, title = title, createdAt = o.getLong("createdAt"))
            }
        } catch (e: JSONException) {
            throw InvalidBackupException("Malformed backup file", e)
        } catch (e: RuntimeException) {
            throw InvalidBackupException("Malformed backup file", e)
        }
    }

    private fun csvCell(value: String): String {
        // Neutralise spreadsheet formula injection (=, +, -, @, tab, CR) before quoting.
        val safe = if (value.isNotEmpty() && value[0] in FORMULA_PREFIXES) "'$value" else value
        return if (safe.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"" + safe.replace("\"", "\"\"") + "\""
        } else {
            safe
        }
    }

    companion object {
        const val FORMAT_NAME = "postpole-backup"
        const val FORMAT_VERSION = 2
        const val MAX_LEVELS = 10_000
        const val MAX_IMPORT_BYTES = 10 * 1024 * 1024
        const val MAX_TITLE_CHARS = 500
        const val MAX_ITEMS = 100_000
        private const val CHUNK_SIZE = 8192
        private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')
    }
}
