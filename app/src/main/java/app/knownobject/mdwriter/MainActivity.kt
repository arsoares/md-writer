package app.knownobject.mdwriter

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import app.knownobject.mdwriter.databinding.ActivityMainBinding
import com.google.android.material.color.DynamicColors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        // Apply Material You dynamic colours BEFORE super.onCreate() so the theme is
        // wrapped before any view inflation occurs. No-op on Android < 12 or on devices
        // that don't ship dynamic colour support.
        if ((application as MdWriterApplication).appPreferences.theme == AppTheme.SYSTEM_COLORS) {
            DynamicColors.applyToActivityIfAvailable(this)
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
    }

    // Suppress the default fade/slide animation whenever the activity recreates itself
    // (theme switch, night-mode change). This prevents the flash/close-reopen effect.
    override fun recreate() {
        super.recreate()
        overridePendingTransition(0, 0)
    }

    override fun onResume() {
        super.onResume()
        overridePendingTransition(0, 0)
    }
}
