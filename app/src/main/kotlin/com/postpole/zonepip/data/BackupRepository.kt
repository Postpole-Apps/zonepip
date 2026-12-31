package com.postpole.zonepip.data

import androidx.room.withTransaction
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.stats.LevelResult
import kotlinx.coroutines.flow.first
import java.time.LocalDate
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
 * Format v3: `{"format":"postpole-backup","version":3,"exportedAt":<ms>,"items":[{"id","title","createdAt"}],
 * "completedLevels":["tutorial-1",...],
 * "levelResults":[{"levelId","size","seconds","hints","undos"}],   (null fields omitted)
 * "daily":{"clearedDates":["yyyy-MM-dd",...],"streak","bestStreak","lastCleared"},
 * "settings":{"themeMode","regionStyle","boardTheme","soundEnabled","hapticsEnabled","dynamicColor"}}`.
 * v2 files (no `levelResults`/`daily`/`settings`) and v1 files (also no `completedLevels`) still import;
 * they leave the data they do not carry untouched. Not stored: the Pro flag, the autosaved board, the
 * tutorial flag and the achievement set.
 * Import merges: lower time wins per level, cleared levels and Daily dates are unions (streak recomputed
 * from the dates, larger best streak kept). Unknown enum values and level ids are dropped; a malformed or
 * oversized field fails the whole import before anything is written. A Pro board theme restores as the
 * default theme on a non-Pro device.
 * Add new data as new top-level fields and bump [FORMAT_VERSION]; keep reading older versions.
 */
@Singleton
class BackupRepository @Inject constructor(
    private val db: AppDatabase,
    private val games: GameRepository? = null,
    private val settings: SettingsRepository? = null,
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
            json.put(
                "levelResults",
                JSONArray().apply {
                    games.storedResults().forEach { r ->
                        put(
                            JSONObject().put("levelId", r.levelId).apply {
                                r.size?.let { put("size", it) }
                                r.seconds?.let { put("seconds", it) }
                                r.hints?.let { put("hints", it) }
                                r.undos?.let { put("undos", it) }
                            },
                        )
                    }
                },
            )
            val d = games.daily.current()
            json.put(
                "daily",
                JSONObject()
                    .put("clearedDates", JSONArray(d.clearedDates.sorted().map(LocalDate::toString)))
                    .put("streak", d.streak)
                    .put("bestStreak", d.best)
                    .apply { d.lastCleared?.let { put("lastCleared", it.toString()) } },
            )
        }
        if (settings != null) {
            val s = settings.snapshot()
            json.put(
                "settings",
                JSONObject()
                    .put("themeMode", s.themeMode?.name)
                    .put("regionStyle", s.regionStyle?.name)
                    .put("boardTheme", s.boardTheme?.name)
                    .put("soundEnabled", s.soundEnabled)
                    .put("hapticsEnabled", s.hapticsEnabled)
                    .put("dynamicColor", s.dynamicColor),
            )
        }
        out.write(json.toString(2).toByteArray(Charsets.UTF_8))
        out.flush()
        return items.size
    }

    /**
     * Replaces all data with the backup's contents, atomically. The file is fully parsed and
     * validated first, so an invalid file leaves existing data untouched. Returns the item count.
     */
    suspend fun importJson(input: InputStream, isPro: Boolean = false): Int {
        val text = readCapped(input)
        val items = parse(text)
        val completed = parseCompleted(text)
        val extras = parseExtras(text, isPro)
        db.withTransaction {
            val dao = db.itemDao()
            dao.deleteAll()
            dao.insertAll(items)
        }
        // Older backups carry less: whatever a file does not carry is left untouched.
        games?.mergeProgress(completed, extras.results)
        if (extras.daily != null) games?.daily?.restore(extras.daily.dates, extras.daily.best)
        if (extras.settings != null) settings?.restore(extras.settings)
        return items.size
    }

    internal class ParsedDaily(val dates: Set<LocalDate>, val best: Int)

    internal class ParsedExtras(
        val results: List<LevelResult>? = null,
        val daily: ParsedDaily? = null,
        val settings: SettingsSnapshot? = null,
    )

    /** The v3 fields (`levelResults`, `daily`, `settings`); all null for older files. Throws on invalid data. */
    internal fun parseExtras(text: String, isPro: Boolean): ParsedExtras {
        try {
            val root = JSONObject(text)
            if (root.getInt("version") < 3) return ParsedExtras()
            val known = Catalog.allIds
            val results = root.optJSONArray("levelResults")?.let { array ->
                if (array.length() > MAX_RESULTS) throw InvalidBackupException("Too many level results")
                List(array.length()) { i ->
                    val o = array.getJSONObject(i)
                    LevelResult(
                        levelId = o.getString("levelId"),
                        size = optNonNegInt(o, "size"),
                        seconds = optNonNegLong(o, "seconds"),
                        hints = optNonNegInt(o, "hints"),
                        undos = optNonNegInt(o, "undos"),
                    )
                }.filter { it.levelId in known }
            }
            val daily = root.optJSONObject("daily")?.let { o ->
                val array = o.getJSONArray("clearedDates")
                if (array.length() > MAX_DATES) throw InvalidBackupException("Too many daily dates")
                val dates = List(array.length()) { LocalDate.parse(array.getString(it)) }.toSet()
                // `streak` and `lastCleared` are validated but not trusted: they are recomputed from the dates.
                optNonNegInt(o, "streak")
                val best = optNonNegInt(o, "bestStreak")
                if (o.has("lastCleared") && !o.isNull("lastCleared")) LocalDate.parse(o.getString("lastCleared"))
                ParsedDaily(dates, best ?: 0)
            }
            val settings = root.optJSONObject("settings")?.let { o ->
                val board = enumOrNull<BoardTheme>(o, "boardTheme")
                SettingsSnapshot(
                    themeMode = enumOrNull<ThemeMode>(o, "themeMode"),
                    regionStyle = enumOrNull<RegionStyleMode>(o, "regionStyle"),
                    boardTheme = if (board != null && board.isPro && !isPro) BoardTheme.DEFAULT else board,
                    soundEnabled = boolOrNull(o, "soundEnabled"),
                    hapticsEnabled = boolOrNull(o, "hapticsEnabled"),
                    dynamicColor = boolOrNull(o, "dynamicColor"),
                )
            }
            return ParsedExtras(results, daily, settings)
        } catch (e: JSONException) {
            throw InvalidBackupException("Malformed backup file", e)
        } catch (e: RuntimeException) {
            // Includes DateTimeParseException and ClassCastException from wrongly typed fields.
            throw InvalidBackupException("Malformed backup file", e)
        }
    }

    private fun optNonNegLong(o: JSONObject, key: String): Long? {
        if (!o.has(key) || o.isNull(key)) return null
        val v = o.get(key) as? Number ?: throw InvalidBackupException("Invalid $key")
        val l = v.toLong()
        if (l < 0 || v.toDouble() != l.toDouble()) throw InvalidBackupException("Invalid $key")
        return l
    }

    private fun optNonNegInt(o: JSONObject, key: String): Int? {
        val l = optNonNegLong(o, key) ?: return null
        if (l > Int.MAX_VALUE) throw InvalidBackupException("Invalid $key")
        return l.toInt()
    }

    private fun boolOrNull(o: JSONObject, key: String): Boolean? {
        if (!o.has(key) || o.isNull(key)) return null
        return o.get(key) as? Boolean ?: throw InvalidBackupException("Invalid $key")
    }

    /** The enum constant named by [key], null when absent or not a known name (dropped, not fatal). */
    private inline fun <reified E : Enum<E>> enumOrNull(o: JSONObject, key: String): E? {
        if (!o.has(key) || o.isNull(key)) return null
        val name = o.get(key) as? String ?: throw InvalidBackupException("Invalid $key")
        return enumValues<E>().firstOrNull { it.name == name }
    }

    /** Cleared level ids from a v2+ backup, or null when the file has none. Unknown ids are dropped. */
    internal fun parseCompleted(text: String): Set<String>? {
        try {
            val array = JSONObject(text).optJSONArray("completedLevels") ?: return null
            if (array.length() > MAX_LEVELS) throw InvalidBackupException("Too many levels")
            val known = Catalog.allIds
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
        const val FORMAT_VERSION = 3
        const val MAX_LEVELS = 10_000
        const val MAX_RESULTS = 10_000
        const val MAX_DATES = 5_000
        const val MAX_IMPORT_BYTES = 10 * 1024 * 1024
        const val MAX_TITLE_CHARS = 500
        const val MAX_ITEMS = 100_000
        private const val CHUNK_SIZE = 8192
        private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')
    }
}
