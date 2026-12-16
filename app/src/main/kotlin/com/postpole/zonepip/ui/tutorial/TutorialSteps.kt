package com.postpole.zonepip.ui.tutorial

import com.postpole.zonepip.R
import com.postpole.zonepip.engine.Cell

/** The four tutorial steps, on the hand-made tutorial levels of [com.postpole.zonepip.engine.Catalog]. */
object TutorialSteps {
    val all: List<TutorialStep> = listOf(
        // 1: place a marker (tutorial-1, 4x4).
        TutorialStep(
            levelId = "tutorial-1",
            prefill = emptyList(),
            actions = listOf(TutorialAction.Place(Cell(0, 1))),
            instruction = R.string.tutorial_step1,
            result = R.string.tutorial_step1_result,
        ),
        // 2: rows, columns and regions get satisfied (tutorial-1 with one marker down).
        TutorialStep(
            levelId = "tutorial-1",
            prefill = listOf(Cell(0, 1)),
            actions = listOf(TutorialAction.Place(Cell(1, 3))),
            instruction = R.string.tutorial_step2,
            result = R.string.tutorial_step2_result,
        ),
        // 3: touching cells (diagonals too) become blocked (tutorial-2, 5x5).
        TutorialStep(
            levelId = "tutorial-2",
            prefill = listOf(Cell(0, 0)),
            actions = listOf(TutorialAction.Place(Cell(1, 2))),
            instruction = R.string.tutorial_step3,
            result = R.string.tutorial_step3_result,
        ),
        // 4: a "not here" note, then undo (tutorial-2 with three markers down).
        TutorialStep(
            levelId = "tutorial-2",
            prefill = listOf(Cell(0, 0), Cell(1, 2), Cell(2, 4)),
            actions = listOf(TutorialAction.Note(Cell(3, 3)), TutorialAction.Undo),
            instruction = R.string.tutorial_step4,
            result = R.string.tutorial_step4_result,
        ),
    )
}
