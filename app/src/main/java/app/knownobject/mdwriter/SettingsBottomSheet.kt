package app.knownobject.mdwriter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.documentfile.provider.DocumentFile
import app.knownobject.mdwriter.databinding.FragmentSettingsSheetBinding
import com.google.android.material.bottomsheet.BottomSheetDialogFragment

class SettingsBottomSheet : BottomSheetDialogFragment() {

    private var _binding: FragmentSettingsSheetBinding? = null
    private val binding get() = _binding!!

    private val prefs: AppPreferences
        get() = (requireActivity().application as MdWriterApplication).appPreferences

    // ── SAF folder picker ────────────────────────────────────────────────────
    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            requireContext().contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
            prefs.driveUri = uri.toString()
            prefs.storageLocation = StorageLocation.GOOGLE_DRIVE
        } else {
            // User cancelled — revert to local if no folder was previously saved
            if (prefs.driveUri == null) {
                prefs.storageLocation = StorageLocation.LOCAL
                binding.storageGroup.check(R.id.radio_local_storage)
            }
        }
        updateDriveFolderRow()
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsSheetBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ── Set initial selections BEFORE attaching listeners ────────────────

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

        binding.storageGroup.check(
            when (prefs.storageLocation) {
                StorageLocation.LOCAL        -> R.id.radio_local_storage
                StorageLocation.GOOGLE_DRIVE -> R.id.radio_google_drive
            }
        )

        updateDriveFolderRow()

        // ── Theme listener ───────────────────────────────────────────────────
        binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val newTheme = when (checkedId) {
                R.id.radio_md_writer     -> AppTheme.MD_WRITER
                R.id.radio_system_colors -> AppTheme.SYSTEM_COLORS
                else -> return@setOnCheckedChangeListener
            }
            if (newTheme == prefs.theme) return@setOnCheckedChangeListener
            prefs.theme = newTheme
            // Recreate so MainActivity.onCreate() re-evaluates DynamicColors.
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
            AppCompatDelegate.setDefaultNightMode(
                when (newMode) {
                    AppNightMode.FOLLOW_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    AppNightMode.ALWAYS_LIGHT  -> AppCompatDelegate.MODE_NIGHT_NO
                    AppNightMode.ALWAYS_DARK   -> AppCompatDelegate.MODE_NIGHT_YES
                }
            )
        }

        // ── Storage listener ─────────────────────────────────────────────────
        binding.storageGroup.setOnCheckedChangeListener { _, checkedId ->
            when (checkedId) {
                R.id.radio_local_storage -> {
                    if (prefs.storageLocation == StorageLocation.LOCAL) return@setOnCheckedChangeListener
                    prefs.storageLocation = StorageLocation.LOCAL
                    updateDriveFolderRow()
                }
                R.id.radio_google_drive -> {
                    // Launch picker immediately; listener saves prefs on result
                    folderPicker.launch(null)
                }
            }
        }

        binding.btnChangeFolder.setOnClickListener { folderPicker.launch(null) }

        // Pad the sheet content above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom)
            insets
        }
    }

    private fun updateDriveFolderRow() {
        val isDrive = prefs.storageLocation == StorageLocation.GOOGLE_DRIVE
        binding.driveFolderRow.isVisible = isDrive
        if (!isDrive) return

        val uriStr = prefs.driveUri
        binding.driveFolderLabel.text = if (uriStr != null) {
            val name = DocumentFile.fromTreeUri(requireContext(), Uri.parse(uriStr))?.name
            name ?: getString(R.string.drive_folder_none)
        } else {
            getString(R.string.drive_folder_none)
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
