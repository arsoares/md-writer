package app.knownobject.mdwriter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import app.knownobject.mdwriter.databinding.ItemDocumentBinding

data class DocumentItem(
    val id: String,
    val title: String,
    val preview: String,
    val date: String
)

class DocumentAdapter(
    items: List<DocumentItem>,
    private val onClick: (DocumentItem) -> Unit
) : RecyclerView.Adapter<DocumentAdapter.ViewHolder>() {

    private val items: MutableList<DocumentItem> = items.toMutableList()

    fun getItemAt(position: Int): DocumentItem = items[position]

    fun removeItem(position: Int) {
        items.removeAt(position)
        notifyItemRemoved(position)
    }

    inner class ViewHolder(private val binding: ItemDocumentBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(item: DocumentItem) {
            binding.docTitle.text = item.title.ifBlank { "Untitled" }
            binding.docPreview.text = item.preview
            binding.docDate.text = item.date
            binding.root.setOnClickListener { onClick(item) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemDocumentBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(items[position])

    override fun getItemCount() = items.size
}
