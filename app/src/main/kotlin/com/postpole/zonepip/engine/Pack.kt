package com.postpole.zonepip.engine

/**
 * Pro level packs, generated on the device like the free difficulty packs. Level ids are
 * `<prefix>-<n>` (for example `large-1`) and never change: the level for an id is a pure function of
 * the pack and the index. The first [FREE_PREVIEW] levels of each pack are playable without Pro.
 */
enum class Pack(
    val idPrefix: String,
    val minSize: Int,
    val maxSize: Int,
    val minDepth: Int,
    val maxDepth: Int,
) {
    /**
     * Bigger boards: 9x9 up to 11x11, any deduction depth. 12x12 is left out on purpose: the
     * generator needs minutes per 12x12 level (about 0.2 s up to 11x11), too slow to run on a phone.
     */
    LARGE("large", 9, 11, 1, Deduction.NEEDS_SEARCH),

    /** The deepest generator band (depth 3 and up, see [Difficulty.HARD]) on 10x10 boards. */
    EXPERT("expert", 10, 10, 3, Deduction.NEEDS_SEARCH),
    ;

    /** Board size of level [index] (0-based): sizes grow evenly across the pack, smallest first. */
    fun sizeFor(index: Int): Int = minSize + index * (maxSize - minSize + 1) / SIZE

    companion object {
        const val SIZE = 20
        const val FREE_PREVIEW = 3

        fun idFor(pack: Pack, index: Int) = "${pack.idPrefix}-${index + 1}"

        /** Pack and 0-based index for a level [id], or null if [id] is not a pack level. */
        fun parse(id: String): Pair<Pack, Int>? {
            val pack = Pack.entries.firstOrNull { id.startsWith(it.idPrefix + "-") } ?: return null
            val number = id.removePrefix(pack.idPrefix + "-").toIntOrNull() ?: return null
            if (number !in 1..SIZE || id != idFor(pack, number - 1)) return null
            return pack to (number - 1)
        }
    }
}
