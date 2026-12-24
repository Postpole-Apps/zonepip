package com.postpole.zonepip.ui.pro

import com.postpole.zonepip.data.BoardTheme
import com.postpole.zonepip.engine.Catalog
import com.postpole.zonepip.engine.Pack
import com.postpole.zonepip.ui.levels.LevelProgress
import com.postpole.zonepip.ui.levels.LevelStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Free vs Pro gating of themes, packs and preview levels, including revoke. */
class ProAccessTest {

    @Test
    fun defaultThemeIsFree_otherThemesNeedPro() {
        assertFalse(BoardTheme.DEFAULT.isPro)
        assertEquals(3, BoardTheme.entries.count { it.isPro })
        BoardTheme.entries.forEach { assertTrue(ProAccess.isThemeUnlocked(it, isPro = true)) }
        BoardTheme.entries.forEach { assertEquals(!it.isPro, ProAccess.isThemeUnlocked(it, isPro = false)) }
    }

    @Test
    fun freeUser_neverGetsALockedTheme_proUserGetsTheChoice() {
        BoardTheme.entries.forEach { assertEquals(it, ProAccess.effectiveTheme(it, isPro = true)) }
        assertEquals(BoardTheme.CLASSIC, ProAccess.effectiveTheme(BoardTheme.TIDE, isPro = false))
        assertEquals(BoardTheme.CLASSIC, ProAccess.effectiveTheme(BoardTheme.CLASSIC, isPro = false))
    }

    @Test
    fun freeUser_playsOnlyTheFirstThreeLevelsOfEachPack() {
        for (pack in Pack.entries) {
            val ids = Catalog.packIds(pack)
            assertEquals(Pack.SIZE, ids.size)
            ids.forEachIndexed { i, id ->
                assertEquals("$id free", i < 3, ProAccess.isLevelUnlocked(id, isPro = false))
                assertTrue("$id pro", ProAccess.isLevelUnlocked(id, isPro = true))
            }
        }
    }

    @Test
    fun nonPackLevels_areNeverGated() {
        Catalog.orderedIds.forEach { assertTrue(ProAccess.isLevelUnlocked(it, isPro = false)) }
        assertTrue(ProAccess.isLevelUnlocked("daily-2026-01-01", isPro = false))
    }

    @Test
    fun packEntries_lockBeyondPreviewForFree_andUnlockForPro() {
        val ids = Catalog.packIds(Pack.LARGE)
        val free = LevelProgress.packEntries(ids, emptySet(), isPro = false)
        assertTrue("the preview is not Pro-locked", free.take(3).none { it.proLocked })
        assertTrue(free[0].playable)
        assertFalse("level 2 waits for level 1", free[1].playable)
        assertTrue(free.drop(3).all { it.proLocked && !it.playable })

        val pro = LevelProgress.packEntries(ids, emptySet(), isPro = true)
        assertTrue(pro.none { it.proLocked })
        assertTrue(pro[0].playable)
    }

    @Test
    fun revoke_relocks_butClearedLevelsStayCleared() {
        val ids = Catalog.packIds(Pack.EXPERT)
        val cleared = ids.take(6).toSet()

        val asPro = LevelProgress.packEntries(ids, cleared, isPro = true)
        assertTrue(asPro[6].playable)

        val revoked = LevelProgress.packEntries(ids, cleared, isPro = false)
        assertTrue("progress is kept", revoked.take(6).all { it.status == LevelStatus.CLEARED })
        assertTrue("beyond the preview re-locks", revoked.drop(3).all { it.proLocked })
        assertFalse(revoked[6].playable)
        assertTrue("the preview stays playable", revoked.take(3).none { it.proLocked })
    }

    @Test
    fun packIdsAreStableAndParse() {
        assertEquals("large-1", Pack.idFor(Pack.LARGE, 0))
        assertEquals("expert-20", Pack.idFor(Pack.EXPERT, 19))
        assertEquals(Pack.LARGE to 6, Pack.parse("large-7"))
        assertEquals(Pack.EXPERT to 0, Pack.parse("expert-1"))
        assertNull(Pack.parse("large-0"))
        assertNull(Pack.parse("large-21"))
        assertNull(Pack.parse("large-07"))
        assertNull(Pack.parse("easy-1"))
        assertEquals("large-2", Catalog.nextId("large-1"))
        assertNull(Catalog.nextId("large-20"))
    }

    @Test
    fun featureIds() {
        assertEquals("theme_dusk", ProAccess.featureId(BoardTheme.DUSK))
        assertEquals("pack_large", ProAccess.featureId(Pack.LARGE))
        assertEquals("pack_expert", ProAccess.featureId(Pack.EXPERT))
    }
}
