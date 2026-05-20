package app.knownobject.mdwriter

import android.app.Application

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
}
