package com.postpole.zonepip.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.postpole.zonepip.analytics.Analytics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File

/** A stored value that could not be read; recorded as a non-fatal so Crashlytics groups them. */
class StoredDataException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * The app's preferences DataStore. A corrupt file is replaced with empty preferences (the app then
 * starts like a fresh install) and the failure is recorded once.
 */
fun createSafeDataStore(
    analytics: Analytics,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
    file: () -> File,
): DataStore<Preferences> = PreferenceDataStoreFactory.create(
    corruptionHandler = ReplaceFileCorruptionHandler { e ->
        analytics.recordNonFatal(StoredDataException("Settings file was corrupt and has been reset", e))
        emptyPreferences()
    },
    scope = scope,
    produceFile = file,
)
