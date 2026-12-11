package com.postpole.zonepip.engine

class LevelParseException(message: String) : Exception(message)

/** Text level format; see RULES.md. */
object LevelFormat {
    const val HEADER = "zonepip 1"

    fun parse(text: String): Level {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        if (lines.isEmpty() || lines[0] != HEADER) throw LevelParseException("Missing header '$HEADER'")
        val sizeLine = lines.getOrNull(1) ?: throw LevelParseException("Missing size line")
        val size = Regex("""size\s+(\d+)""").matchEntire(sizeLine)?.groupValues?.get(1)?.toIntOrNull()
            ?: throw LevelParseException("Bad size line: '$sizeLine'")
        if (size !in 1..Level.MAX_SIZE) throw LevelParseException("Size must be 1 to " + Level.MAX_SIZE)
        val rows = lines.drop(2)
        if (rows.size != size) throw LevelParseException("Expected $size rows, found " + rows.size)
        val regions = IntArray(size * size)
        for ((r, row) in rows.withIndex()) {
            if (row.length != size) throw LevelParseException("Row " + (r + 1) + " must have $size cells")
            for ((c, ch) in row.withIndex()) {
                val id = ch - 'A'
                if (id !in 0 until size) {
                    throw LevelParseException("Bad region '$ch' at row " + (r + 1) + ", column " + (c + 1))
                }
                regions[r * size + c] = id
            }
        }
        return Level(size, regions)
    }

    fun serialize(level: Level): String = buildString {
        append(HEADER).append('\n')
        append("size ").append(level.size).append('\n')
        for (r in 0 until level.size) {
            for (c in 0 until level.size) append('A' + level.regionOf(r, c))
            append('\n')
        }
    }
}
