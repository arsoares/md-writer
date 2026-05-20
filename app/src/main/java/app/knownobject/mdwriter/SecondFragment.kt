package app.knownobject.mdwriter

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import app.knownobject.mdwriter.databinding.FragmentSecondBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext

class SecondFragment : Fragment() {

    private var _binding: FragmentSecondBinding? = null
    private val binding get() = _binding!!

    private val repository: DocumentRepository
        get() = (requireActivity().application as MdWriterApplication).documentRepository

    private val prefs: AppPreferences
        get() = (requireActivity().application as MdWriterApplication).appPreferences

    private var currentDocumentId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecondBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        applyToolbarFlag(prefs.showEditorToolbar)

        // Pin to Roboto Mono (system monospace on API 21+); this ensures StyleSpans for
        // bold/italic also resolve to the Roboto Mono Bold/Italic variants.
        binding.editor.typeface = android.graphics.Typeface.MONOSPACE

        binding.editor.addTextChangedListener(MarkdownTextWatcher(binding.editor))

        val documentId = arguments?.getString("documentId") ?: ""
        currentDocumentId = documentId

        if (documentId.isNotEmpty()) {
            loadDocument(documentId)
        } else {
            binding.editor.requestFocus()
            binding.editor.post {
                WindowCompat.getInsetsController(requireActivity().window, binding.editor)
                    .show(WindowInsetsCompat.Type.ime())
            }
        }
    }

    /**
     * Applies the editor-toolbar feature flag.
     *
     * - `true`  → toolbar visible with document title + back arrow; toolbar absorbs the
     *             status-bar inset so the editor sits below it.
     * - `false` → toolbar gone (collapses to 0-height in ConstraintLayout); the root view
     *             absorbs the status-bar inset directly so the editor still clears the
     *             status bar.
     *
     * Toggle via [AppPreferences.showEditorToolbar] — no code changes needed here.
     */
    private fun applyToolbarFlag(showToolbar: Boolean) {
        binding.toolbar.isVisible = showToolbar

        if (showToolbar) {
            ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { v, insets ->
                v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
                insets
            }
            ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
                val ime  = insets.getInsets(WindowInsetsCompat.Type.ime())
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.updatePadding(bottom = maxOf(ime.bottom, bars.bottom))
                insets
            }
            binding.toolbar.setNavigationOnClickListener {
                findNavController().navigateUp()
            }
            binding.editor.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val firstLine = s?.lines()?.firstOrNull { it.isNotBlank() }?.trim()
                    binding.toolbar.title = firstLine?.take(60) ?: getString(R.string.untitled_document)
                }
            })
        } else {
            // No toolbar — root absorbs the top system bar inset directly.
            ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
                val ime  = insets.getInsets(WindowInsetsCompat.Type.ime())
                val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                v.updatePadding(
                    top    = bars.top,
                    bottom = maxOf(ime.bottom, bars.bottom)
                )
                insets
            }
        }
    }

    private fun loadDocument(id: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            val doc = repository.getDocument(id) ?: return@launch
            binding.editor.setText(doc.content)
            if (binding.toolbar.isVisible) binding.toolbar.title = doc.title
            binding.editor.setSelection(binding.editor.text?.length ?: 0)
            binding.editor.requestFocus()
            binding.editor.post {
                WindowCompat.getInsetsController(requireActivity().window, binding.editor)
                    .show(WindowInsetsCompat.Type.ime())
            }
        }
    }

    override fun onPause() {
        super.onPause()
        val content = _binding?.editor?.text?.toString()
        if (content.isNullOrBlank()) return

        // runBlocking here is intentional: the Navigation Component calls FirstFragment.onResume()
        // immediately after onPause(), so the save must complete synchronously before the library
        // list refreshes. Writing a small text file via MediaStore takes < 10ms in practice.
        runBlocking {
            withContext(Dispatchers.IO + NonCancellable) {
                runCatching {
                    val saved = repository.saveDocument(
                        Document(
                            id = currentDocumentId,
                            title = "", preview = "",
                            content = content,
                            lastModified = System.currentTimeMillis()
                        )
                    )
                    currentDocumentId = saved.id
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
