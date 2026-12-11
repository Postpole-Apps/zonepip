package com.postpole.zonepip.engine

/** A level in the catalog. [id] is stable: "tutorial-1", "easy-12", and so on. */
class CatalogEntry(val id: String, val title: String, val difficulty: Difficulty, val level: Level)

/**
 * Hand-made tutorial levels plus deterministic generated packs. Generated level number `i`
 * (1-based) of a difficulty always uses seed `i`, so a level id is a permanent address.
 */
object Catalog {
    private val TUTORIAL_TEXT = listOf(
        "Your first zone" to """
            zonepip 1
            size 4
            BBBB
            ACCD
            CCDD
            CCDD
        """,
        "Closing in" to """
            zonepip 1
            size 5
            ADDDD
            DDBDD
            DDDDC
            DDDEE
            DEEEE
        """,
        "Wider board" to """
            zonepip 1
            size 6
            AAABBB
            DDBBCC
            DDEECF
            DDDEEF
            DDEEFF
            DEEFFF
        """,
    )

    val tutorials: List<CatalogEntry> by lazy {
        TUTORIAL_TEXT.mapIndexed { i, (title, text) ->
            CatalogEntry("tutorial-" + (i + 1), title, Difficulty.EASY, LevelFormat.parse(text.trimIndent()))
        }
    }

    /** Generated level [number] (1-based) of [difficulty]. */
    fun generated(difficulty: Difficulty, number: Int): CatalogEntry {
        require(number >= 1) { "level numbers start at 1" }
        val made = LevelGenerator.generate(difficulty, number.toLong())
        return CatalogEntry(difficulty.name.lowercase() + "-" + number, "Level $number", difficulty, made.level)
    }

    /** The first [count] generated levels of [difficulty]. */
    fun pack(difficulty: Difficulty, count: Int): List<CatalogEntry> =
        (1..count).map { generated(difficulty, it) }

    /** Looks an entry up by id; null when the id is unknown. */
    fun find(id: String): CatalogEntry? {
        tutorials.firstOrNull { it.id == id }?.let { return it }
        val parts = id.split('-')
        if (parts.size != 2) return null
        val difficulty = Difficulty.values().firstOrNull { it.name.lowercase() == parts[0] } ?: return null
        val number = parts[1].toIntOrNull()?.takeIf { it >= 1 } ?: return null
        return generated(difficulty, number)
    }
}
