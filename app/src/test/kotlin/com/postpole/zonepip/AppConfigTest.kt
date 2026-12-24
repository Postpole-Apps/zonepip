package com.postpole.zonepip

import com.postpole.zonepip.util.configValueOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test
import java.io.File
import java.net.URI

/** Checks the per-app values in `res/values/app_config.xml` (parsed from the source file). */
class AppConfigTest {
    private val xml: String = listOf("src/main/res/values/app_config.xml", "app/src/main/res/values/app_config.xml")
        .map(::File).first { it.exists() }.readText()

    private fun value(name: String): String =
        Regex("""<string\s+name="$name"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.get(1)?.trim() ?: error("$name missing from app_config.xml")

    private val url get() = value("privacy_policy_url")
    private val email get() = value("support_email")

    @Test
    fun privacyUrlIsHttpsWithHost() {
        val uri = URI(url)
        assertEquals("https", uri.scheme)
        assertFalse("privacy_policy_url needs a host", uri.host.isNullOrBlank())
    }

    @Test
    fun supportEmailHasAValidShape() {
        assertTrue("support_email is not a valid address: $email", Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""").matches(email))
    }

    @Ignore("enable before release")
    @Test
    fun valuesAreNotTheTemplatePlaceholders() {
        assertFalse("privacy_policy_url is still the template placeholder", URI(url).host.endsWith("example.com"))
        assertFalse("support_email is still the template placeholder", email.endsWith("@example.com"))
    }

    @Test
    fun blankConfigValuesHideTheirRows() {
        assertNull(configValueOrNull(""))
        assertNull(configValueOrNull("   "))
        assertNotNull(configValueOrNull(url))
        assertEquals("https://x.test/p", configValueOrNull(" https://x.test/p "))
    }
}
