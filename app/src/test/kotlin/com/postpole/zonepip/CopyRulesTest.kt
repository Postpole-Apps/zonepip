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
    fun strings_makeNoConnectivityClaimsAndNeverPluraliseTheName() {
        val files = File(mainDir(), "res").listFiles { f -> f.isDirectory && f.name.startsWith("values") }
            .orEmpty()
            .map { File(it, "strings.xml") }
            .filter { it.isFile }
        assertTrue("expected res/values/strings.xml", files.any { it.parentFile.name == "values" })
        val claims = Regex("""\b(offline|online|internet|cloud|sync\w*|server\w*)\b""", RegexOption.IGNORE_CASE)
        val plural = Regex("""\bZonepips\b""", RegexOption.IGNORE_CASE)
        val entry = Regex("""<string\s+name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
        for (file in files) {
            for (m in entry.findAll(file.readText())) {
                val (name, value) = m.destructured
                assertTrue(
                    "${file.path}: string \"$name\" makes a connectivity claim (${claims.find(value)?.value})",
                    claims.find(value) == null,
                )
                assertTrue("${file.path}: string \"$name\" uses the plural name", plural.find(value) == null)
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
