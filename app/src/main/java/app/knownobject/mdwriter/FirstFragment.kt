package app.knownobject.mdwriter

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.knownobject.mdwriter.databinding.FragmentFirstBinding
import com.google.android.material.color.MaterialColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FirstFragment : Fragment() {

    private var _binding: FragmentFirstBinding? = null
    private val binding get() = _binding!!

    private val repository: DocumentRepository
        get() = (requireActivity().application as MdWriterApplication).documentRepository

    private val dateFormat = SimpleDateFormat("M/d/yyyy", Locale.getDefault())

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFirstBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { v, insets ->
            v.updatePadding(top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.bottomNav) { v, insets ->
            v.updatePadding(bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom)
            insets
        }

        binding.recyclerView.layoutManager = LinearLayoutManager(requireContext())
        attachSwipeToDelete()

        binding.swipeRefresh.setColorSchemeColors(
            MaterialColors.getColor(requireContext(), com.google.android.material.R.attr.colorPrimary, Color.MAGENTA)
        )
        binding.swipeRefresh.setOnRefreshListener { syncDocuments() }

        binding.fabNewDocument.setOnClickListener { openDocument(id = "") }

        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_settings -> {
                    // Guard against duplicate: after activity.recreate() the sheet is restored in
                    // the fragment manager with the same tag. Calling show() again while the tag
                    // is registered silently fails, so only show if not already present.
                    val existing = parentFragmentManager
                        .findFragmentByTag(SettingsBottomSheet.TAG) as? SettingsBottomSheet
                    if (existing == null || !existing.isAdded) {
                        SettingsBottomSheet().show(parentFragmentManager, SettingsBottomSheet.TAG)
                    }
                    true
                }
                else -> false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        syncDocuments()
    }

    private fun syncDocuments() {
        binding.swipeRefresh.isRefreshing = true
        viewLifecycleOwner.lifecycleScope.launch {
            val docs = repository.listDocuments()
            val items = docs.map { doc ->
                DocumentItem(
                    id = doc.id,
                    title = doc.title,
                    preview = doc.preview,
                    date = dateFormat.format(Date(doc.lastModified))
                )
            }
            binding.recyclerView.adapter = DocumentAdapter(items) { item ->
                openDocument(id = item.id)
            }
            binding.swipeRefresh.isRefreshing = false
        }
    }

    private fun attachSwipeToDelete() {
        val errorColor = MaterialColors.getColor(
            requireContext(), com.google.android.material.R.attr.colorError, Color.RED
        )
        val deleteIcon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_delete)!!
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = errorColor }
        val cardRadius = resources.displayMetrics.density * 16f  // matches item_document corner radius

        val touchHelper = ItemTouchHelper(object : ItemTouchHelper.SimpleCallback(
            0, ItemTouchHelper.LEFT
        ) {
            override fun onMove(
                rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder
            ) = false

            override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
                val position = viewHolder.adapterPosition
                if (position == RecyclerView.NO_POSITION) return
                val adapter = binding.recyclerView.adapter as? DocumentAdapter ?: return
                val item = adapter.getItemAt(position)
                adapter.removeItem(position)
                viewLifecycleOwner.lifecycleScope.launch {
                    repository.deleteDocument(item.id)
                }
            }

            override fun onChildDraw(
                c: Canvas, recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder,
                dX: Float, dY: Float, actionState: Int, isCurrentlyActive: Boolean
            ) {
                val itemView = viewHolder.itemView
                val swipeFraction = (-dX / itemView.width).coerceIn(0f, 1f)
                if (swipeFraction == 0f) {
                    super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
                    return
                }

                // Rounded-rect background matching the card's right-side corners
                val bgLeft = itemView.right + dX
                val bgRight = itemView.right.toFloat()
                val bgTop = itemView.top.toFloat()
                val bgBottom = itemView.bottom.toFloat()
                val rect = RectF(bgLeft, bgTop, bgRight, bgBottom)
                c.drawRoundRect(rect, cardRadius, cardRadius, bgPaint)
                // Square off the left edge of the background so it flows under the sliding card
                if (bgLeft < bgRight - cardRadius) {
                    c.drawRect(RectF(bgLeft, bgTop, bgLeft + cardRadius, bgBottom), bgPaint)
                }

                // Icon: fades in during first 40% of swipe, then scales up slightly near threshold
                val iconAlpha = ((swipeFraction / 0.4f) * 255).toInt().coerceIn(0, 255)
                val iconScale = if (swipeFraction > 0.75f) {
                    1f + (swipeFraction - 0.75f) * 0.2f  // subtle grow near trigger point
                } else 1f

                val iconSize = deleteIcon.intrinsicHeight
                val iconMargin = (resources.displayMetrics.density * 24).toInt()
                val iconTop = itemView.top + (itemView.height - iconSize) / 2
                val iconBottom = iconTop + iconSize
                val iconRight = itemView.right - iconMargin
                val iconLeft = iconRight - iconSize

                deleteIcon.alpha = iconAlpha
                deleteIcon.setBounds(iconLeft, iconTop, iconRight, iconBottom)

                val cx = (iconLeft + iconRight) / 2f
                val cy = (iconTop + iconBottom) / 2f
                c.save()
                c.scale(iconScale, iconScale, cx, cy)
                deleteIcon.draw(c)
                c.restore()

                super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
            }
        })

        touchHelper.attachToRecyclerView(binding.recyclerView)
    }

    private fun openDocument(id: String) {
        findNavController().navigate(
            R.id.action_FirstFragment_to_SecondFragment,
            bundleOf("documentId" to id)
        )
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
