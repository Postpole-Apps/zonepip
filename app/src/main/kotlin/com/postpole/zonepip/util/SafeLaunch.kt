package com.postpole.zonepip.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.postpole.zonepip.R

/**
 * Runs [launch] (a startActivity / ActivityResultLauncher.launch call) and converts
 * [ActivityNotFoundException] and [SecurityException] into a failure result instead of crashing.
 */
fun launchSafely(launch: () -> Unit): Result<Unit> = try {
    launch()
    Result.success(Unit)
} catch (e: ActivityNotFoundException) {
    Result.failure(e)
} catch (e: SecurityException) {
    Result.failure(e)
}

/** Like [launchSafely], and shows a short localized message when nothing can handle the request. */
fun Context.launchSafelyOrToast(launch: () -> Unit): Boolean {
    val result = launchSafely(launch)
    if (result.isFailure) {
        Toast.makeText(this, R.string.no_app_to_handle, Toast.LENGTH_SHORT).show()
    }
    return result.isSuccess
}

/** Starts an external [intent] without ever crashing; see [launchSafelyOrToast]. */
fun Context.startExternalActivity(intent: Intent): Boolean =
    launchSafelyOrToast { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

/** A per-app config string (see `res/values/app_config.xml`), or null when it is blank so its row can be hidden. */
fun configValueOrNull(value: String): String? = value.trim().takeIf { it.isNotEmpty() }
