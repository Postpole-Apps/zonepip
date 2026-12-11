package com.postpole.template.review

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ReviewPolicyTest {
    @get:Rule val tmp = TemporaryFolder()

    private var now = 1_000L

    private fun policy() = ReviewPolicy(
        PreferenceDataStoreFactory.create { File(tmp.root, "r.preferences_pb") },
        requiredActions = 3,
        minIntervalMs = 100,
        clock = { now },
    )

    @Test fun prompts_onlyAfterRequiredActions() = runBlocking {
        val p = policy()
        assertFalse(p.recordPositiveAction())
        assertFalse(p.recordPositiveAction())
        assertTrue(p.recordPositiveAction())
    }

    @Test fun counterAndLastPromptSurviveRestart() = runBlocking {
        val file = File(tmp.root, "restart.preferences_pb")
        fun open(scope: CoroutineScope) = ReviewPolicy(
            PreferenceDataStoreFactory.create(scope = scope) { file },
            requiredActions = 3,
            minIntervalMs = 100,
            clock = { now },
        )

        val scope1 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val p1 = open(scope1)
        repeat(2) { p1.recordPositiveAction() }
        scope1.coroutineContext[Job]!!.cancelAndJoin()

        val scope2 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val p2 = open(scope2)
        assertEquals(2, p2.actionCount())
        assertTrue(p2.recordPositiveAction()) // third action, prompt shown, last-prompt time stored
        scope2.coroutineContext[Job]!!.cancelAndJoin()

        val scope3 = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val p3 = open(scope3)
        assertEquals(0, p3.actionCount())
        repeat(3) { assertFalse(p3.recordPositiveAction()) } // still rate limited after restart
        assertEquals(3, p3.actionCount())
        scope3.coroutineContext[Job]!!.cancelAndJoin()
    }

    @Test fun rateLimited_afterPrompt()= runBlocking {
        val p = policy()
        repeat(2) { p.recordPositiveAction() }
        assertTrue(p.recordPositiveAction())
        repeat(5) { assertFalse(p.recordPositiveAction()) } // enough actions, but too soon
        assertEquals(5, p.actionCount())
        now += 100
        assertTrue(p.recordPositiveAction())
        assertEquals(0, p.actionCount())
    }
}
