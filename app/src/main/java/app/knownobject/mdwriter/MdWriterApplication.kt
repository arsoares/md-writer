package app.knownobject.mdwriter

import android.app.Application
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate

class MdWriterApplication : Application() {

    val appPreferences: AppPreferences by lazy { AppPreferences(this) }

    private val localRepository: LocalDocumentRepository by lazy {
        LocalDocumentRepository(this)
    }

    /**
     * Returns the active repository based on the saved storage preference.
     * Checked on every access so a settings change takes effect immediately
     * without restarting the app.
     */
    val documentRepository: DocumentRepository
        get() {
            val prefs = appPreferences
            if (prefs.storageLocation == StorageLocation.GOOGLE_DRIVE) {
                val uriStr = prefs.driveUri
                if (uriStr != null) return SafDocumentRepository(this, Uri.parse(uriStr))
            }
            return localRepository
        }

    override fun onCreate() {
        super.onCreate()
        // Restore saved night-mode before any Activity inflates its theme.
        AppCompatDelegate.setDefaultNightMode(
            when (appPreferences.nightMode) {
                AppNightMode.FOLLOW_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                AppNightMode.ALWAYS_LIGHT  -> AppCompatDelegate.MODE_NIGHT_NO
                AppNightMode.ALWAYS_DARK   -> AppCompatDelegate.MODE_NIGHT_YES
            }
        )
    }
}
