package com.postpole.zonepip

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards `docs/store/privacy/index.html`, which the maintainer uploads unchanged to Firebase Hosting. */
class PrivacyPolicyPageTest {
    private val html: String = listOf("../docs/store/privacy/index.html", "docs/store/privacy/index.html")
        .map(::File).first { it.exists() }.readText()

    private val config: String = listOf("src/main/res/values/app_config.xml", "app/src/main/res/values/app_config.xml")
        .map(::File).first { it.exists() }.readText()

    @Test
    fun hasNoPlaceholdersOrTemplateAddresses() {
        listOf("TODO", "TBD", "example.com", "[", "{{", "lorem").forEach {
            assertFalse("privacy page still contains '$it'", html.contains(it, ignoreCase = true))
        }
    }

    @Test
    fun namesTheAppDeveloperAndContact() {
        listOf("Zonepip: Region Grid Logic", "com.postpole.zonepip", "Postpole (Ajith S Parackal)", "admin@postpole.com")
            .forEach { assertTrue("missing '$it'", html.contains(it)) }
    }

    @Test
    fun usesTheSingularAppName() {
        assertFalse(Regex("""Zonepips\b""").containsMatchIn(html))
    }

    @Test
    fun configPointsAtTheSupportEmailUsedInThePage() {
        assertTrue(config.contains("admin@postpole.com"))
        assertTrue(config.contains("https://pocket-ledger-postpole.web.app/zonepip/privacy"))
    }
}
