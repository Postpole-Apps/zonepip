package com.postpole.zonepip

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyRulesTest {

    // Built from pieces so this file never contains a banned name itself.
    private val banned = listOf(
        "Arr" + "ows",
        "Puzzle" + " Escape",
        "Puzzle" + "Escape",
        "Arrow" + "scape",
    )

    private fun mainDir(): File =
        listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }

    @Test
    fun appName_isZonepip() {
        val strings = File(mainDir(), "res/values/strings.xml").readText()
        val match = Regex("""<string name="app_name">(.*?)</string>""").find(strings)
        assertEquals("Zonepip", match?.groupValues?.get(1))
    }

    @Test
    fun bannedNames_neverAppearInMainSourcesOrResources() {
        val files = mainDir().walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "xml") }
            .toList()
        assertTrue(files.isNotEmpty())
        for (file in files) {
            val text = file.readText()
            for (name in banned) {
                assertTrue(
                    "${file.path} contains a banned name",
                    !text.contains(name, ignoreCase = true),
                )
            }
        }
    }

    @Test
    fun bannedNames_neverAppearInFilePaths() {
        for (file in mainDir().walkTopDown()) {
            for (name in banned) {
                assertTrue("${file.path} has a banned name", !file.name.contains(name, ignoreCase = true))
            }
        }
    }
}
