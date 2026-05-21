package app.knownobject.mdwriter

import android.content.Context

enum class AppTheme { MD_WRITER, SYSTEM_COLORS }

enum class AppNightMode { FOLLOW_SYSTEM, ALWAYS_LIGHT, ALWAYS_DARK }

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

    /**
     * [AppTheme.MD_WRITER] uses the app's built-in purple palette (default).
     * [AppTheme.SYSTEM_COLORS] applies Material You dynamic colours on Android 12+.
     */
    var theme: AppTheme
        get() = AppTheme.values().getOrElse(prefs.getInt(KEY_THEME, 0)) { AppTheme.MD_WRITER }
        set(value) = prefs.edit().putInt(KEY_THEME, value.ordinal).apply()

    /**
     * Night-mode preference persisted across app restarts.
     * Applied in [MdWriterApplication.onCreate] via [AppCompatDelegate.setDefaultNightMode].
     */
    var nightMode: AppNightMode
        get() = AppNightMode.values().getOrElse(prefs.getInt(KEY_NIGHT_MODE, 0)) { AppNightMode.FOLLOW_SYSTEM }
        set(value) = prefs.edit().putInt(KEY_NIGHT_MODE, value.ordinal).apply()

    companion object {
        private const val PREFS_NAME             = "md_writer_prefs"
        private const val KEY_SHOW_EDITOR_TOOLBAR = "show_editor_toolbar"
        private const val KEY_THEME              = "theme"
        private const val KEY_NIGHT_MODE         = "night_mode"
    }
}
