package com.postpole.zonepip.ui.levels

import org.junit.Assert.assertEquals
import org.junit.Test

class LevelProgressTest {
    private val ids = listOf("a", "b", "c", "d")

    private fun statuses(done: Set<String>) = LevelProgress.entries(ids, done).map { it.status }

    @Test
    fun freshInstall_firstIsCurrent_restLocked() {
        assertEquals(
            listOf(LevelStatus.CURRENT, LevelStatus.LOCKED, LevelStatus.LOCKED, LevelStatus.LOCKED),
            statuses(emptySet()),
        )
    }

    @Test
    fun clearingUnlocksNextSequentially() {
        assertEquals(
            listOf(LevelStatus.CLEARED, LevelStatus.CLEARED, LevelStatus.CURRENT, LevelStatus.LOCKED),
            statuses(setOf("a", "b")),
        )
    }

    @Test
    fun allCleared_noCurrent() {
        assertEquals(List(4) { LevelStatus.CLEARED }, statuses(ids.toSet()))
    }

    @Test
    fun continue_prefersPlayableSavedLevel() {
        assertEquals("a", LevelProgress.continueTarget(ids, setOf("a", "b"), "a"))
        assertEquals("c", LevelProgress.continueTarget(ids, setOf("a", "b"), "c"))
    }

    @Test
    fun continue_ignoresLockedOrMissingSaved() {
        assertEquals("c", LevelProgress.continueTarget(ids, setOf("a", "b"), "d"))
        assertEquals("a", LevelProgress.continueTarget(ids, emptySet(), null))
    }

    @Test
    fun continue_whenAllCleared_opensLast() {
        assertEquals("d", LevelProgress.continueTarget(ids, ids.toSet(), null))
    }
}
