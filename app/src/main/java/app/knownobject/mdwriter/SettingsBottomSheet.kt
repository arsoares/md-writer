package app.knownobject.mdwriter

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import app.knownobject.mdwriter.databinding.FragmentSettingsSheetBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SettingsBottomSheet : BottomSheetDialogFragment() {

    private var _binding: FragmentSettingsSheetBinding? = null
    private val binding get() = _binding!!

    private val prefs: AppPreferences
        get() = (requireActivity().application as MdWriterApplication).appPreferences

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Set initial selection ────────────────────────────────────────────
        // Check BEFORE attaching listeners so programmatic check() doesn't fire them.

        binding.themeGroup.check(
            when (prefs.theme) {
                AppTheme.MD_WRITER     -> R.id.radio_md_writer
                AppTheme.SYSTEM_COLORS -> R.id.radio_system_colors
            }
        )

        binding.appearanceGroup.check(
            when (prefs.nightMode) {
                AppNightMode.FOLLOW_SYSTEM -> R.id.radio_follow_system
                AppNightMode.ALWAYS_LIGHT  -> R.id.radio_always_light
                AppNightMode.ALWAYS_DARK   -> R.id.radio_always_dark
            }
        )

        // ── Theme listener ───────────────────────────────────────────────────
        binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val newTheme = when (checkedId) {
                R.id.radio_md_writer     -> AppTheme.MD_WRITER
                R.id.radio_system_colors -> AppTheme.SYSTEM_COLORS
                else -> return@setOnCheckedChangeListener
            }
            if (newTheme == prefs.theme) return@setOnCheckedChangeListener
            prefs.theme = newTheme
            // Recreate so MainActivity.onCreate() re-evaluates whether to apply DynamicColors.
            // The fragment manager restores the sheet automatically after recreate().
            requireActivity().recreate()
        }

        // ── Appearance listener ──────────────────────────────────────────────
        binding.appearanceGroup.setOnCheckedChangeListener { _, checkedId ->
            val newMode = when (checkedId) {
                R.id.radio_follow_system -> AppNightMode.FOLLOW_SYSTEM
                R.id.radio_always_light  -> AppNightMode.ALWAYS_LIGHT
                R.id.radio_always_dark   -> AppNightMode.ALWAYS_DARK
                else -> return@setOnCheckedChangeListener
            }
            if (newMode == prefs.nightMode) return@setOnCheckedChangeListener
            prefs.nightMode = newMode
            // AppCompatDelegate handles the activity recreation automatically.
            AppCompatDelegate.setDefaultNightMode(
                when (newMode) {
                    AppNightMode.FOLLOW_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    AppNightMode.ALWAYS_LIGHT  -> AppCompatDelegate.MODE_NIGHT_NO
                    AppNightMode.ALWAYS_DARK   -> AppCompatDelegate.MODE_NIGHT_YES
                }
            )
        }

        // Pad the sheet content above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom)
            insets
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val TAG = "settings_sheet"
    }
}
