package app.knownobject.mdwriter

import android.content.Context

/**
 * Thin wrapper around SharedPreferences for app-wide feature flags and settings.
 * Access via [MdWriterApplication.appPreferences].
 */
class AppPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * When `true` the editor shows a toolbar with the document title and a back arrow.
     * When `false` (default) the editor is full-screen with no chrome.
     */
    var showEditorToolbar: Boolean
        get() = prefs.getBoolean(KEY_SHOW_EDITOR_TOOLBAR, false)
        set(value) = prefs.edit().putBoolean(KEY_SHOW_EDITOR_TOOLBAR, value).apply()

    companion object {
        private const val PREFS_NAME = "md_writer_prefs"
        private const val KEY_SHOW_EDITOR_TOOLBAR = "show_editor_toolbar"
    }
}
