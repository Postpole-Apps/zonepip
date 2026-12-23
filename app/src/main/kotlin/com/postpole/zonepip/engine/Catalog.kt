package com.postpole.zonepip.engine

/** A level the app can offer: a stable id, a title and the board. */
class CatalogLevel(val id: String, val title: String, val difficulty: Difficulty?, val level: Level)

/**
 * The level catalog: a few hand-made tutorial levels, then packs of generated levels per
 * difficulty. Generated levels are derived from fixed seeds, so level N is always the same.
 */
object Catalog {
    const val PACK_SIZE = 20

    private val TUTORIAL_TEXT = listOf(
        "Meet the grid" to "zonepip 1\nsize 4\nAABB\nCABB\nCDDB\nCDDD",
        "Corners and rows" to "zonepip 1\nsize 5\nADDDD\nDDBDD\nDDDDC\nDDDEE\nDEEEE",
        "Same idea, new angle" to "zonepip 1\nsize 5\nDDDDA\nEDDDD\nEDDBD\nEEDDD\nEECDD",
    )

    val tutorial: List<CatalogLevel> by lazy {
        TUTORIAL_TEXT.mapIndexed { i, (title, text) ->
            CatalogLevel("tutorial-${i + 1}", title, null, LevelFormat.parse(text))
        }
    }

    private fun seedFor(difficulty: Difficulty, index: Int): Long = 1000L * (difficulty.ordinal + 1) + index

    private fun idFor(difficulty: Difficulty, index: Int) = "${difficulty.name.lowercase()}-${index + 1}"

    /** Generated level [index] (0-based) of [difficulty]'s pack. */
    fun generated(difficulty: Difficulty, index: Int): CatalogLevel {
        require(index in 0 until PACK_SIZE) { "index must be 0 until $PACK_SIZE" }
        val g = Generator.generate(difficulty, seedFor(difficulty, index))
        return CatalogLevel(idFor(difficulty, index), "Level ${index + 1}", difficulty, g.level)
    }

    /** Every level id in play order: tutorials, then each difficulty pack. Cheap: nothing is generated. */
    val orderedIds: List<String> by lazy {
        TUTORIAL_TEXT.indices.map { "tutorial-${it + 1}" } +
            Difficulty.entries.flatMap { d -> (0 until PACK_SIZE).map { idFor(d, it) } }
    }

    /** Level ids of a Pro [pack] in play order. Cheap: nothing is generated. */
    fun packIds(pack: Pack): List<String> = (0 until Pack.SIZE).map { Pack.idFor(pack, it) }

    /** Every id the app knows: the free sequence plus the Pro packs (used to validate restored progress). */
    val allIds: Set<String> by lazy { orderedIds.toSet() + Pack.entries.flatMap(::packIds) }

    /** Generated level [index] (0-based) of a Pro [pack]. */
    fun generated(pack: Pack, index: Int): CatalogLevel {
        require(index in 0 until Pack.SIZE) { "index must be 0 until ${Pack.SIZE}" }
        val level = Generator.generate(pack, packSeed(index), pack.sizeFor(index))
        return CatalogLevel(Pack.idFor(pack, index), "Level ${index + 1}", null, level)
    }

    private fun packSeed(index: Int): Long = 5000L + index

    /** The id after [id] in play order (within its pack for pack levels), or null at the end or for an unknown id. */
    fun nextId(id: String): String? {
        Pack.parse(id)?.let { (pack, index) -> return packIds(pack).getOrNull(index + 1) }
        return orderedIds.getOrNull(orderedIds.indexOf(id) + 1).takeIf { id in orderedIds }
    }

    /** Look up a level by id, or null if the id is unknown. */
    fun byId(id: String): CatalogLevel? {
        Pack.parse(id)?.let { (pack, index) -> return generated(pack, index) }
        tutorial.firstOrNull { it.id == id }?.let { return it }
        for (d in Difficulty.entries) {
            for (i in 0 until PACK_SIZE) if (idFor(d, i) == id) return generated(d, i)
        }
        return null
    }
}
