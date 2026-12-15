package com.postpole.zonepip.ui.settings

import android.content.Intent
import android.net.Uri

/** Builds the "Send feedback" email intent, or null when [supportEmail] is blank (row is hidden). */
fun buildFeedbackIntent(
    supportEmail: String,
    subject: String,
    versionName: String,
    levelId: String?,
): Intent? {
    val email = supportEmail.trim()
    if (email.isEmpty()) return null
    val body = "App version: $versionName\nLevel: ${levelId ?: "-"}\n\n"
    return Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:")
        putExtra(Intent.EXTRA_EMAIL, arrayOf(email))
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, body)
    }
}
