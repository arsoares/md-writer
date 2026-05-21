package app.knownobject.mdwriter

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate

class MdWriterApplication : Application() {

    /**
     * Single repository instance for the app lifetime.
     * To switch to Google Drive: replace [LocalDocumentRepository] with a Drive implementation
     * that satisfies [DocumentRepository]. No Fragment code changes required.
     */
    val documentRepository: DocumentRepository by lazy {
        LocalDocumentRepository(this)
    }

    val appPreferences: AppPreferences by lazy {
        AppPreferences(this)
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
