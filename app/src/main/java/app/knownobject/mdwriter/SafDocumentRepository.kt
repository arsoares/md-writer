package app.knownobject.mdwriter

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores .txt files in an arbitrary folder chosen via the Storage Access Framework.
 * The folder URI must have been granted a persistable read/write permission before
 * this class is instantiated (see [SettingsBottomSheet]).
 *
 * Document IDs are the string form of each file's content URI, since there is no
 * integer MediaStore _ID in SAF.
 */
class SafDocumentRepository(
    private val context: Context,
    private val treeUri: Uri
) : DocumentRepository {

    private val treeDoc: DocumentFile?
        get() = DocumentFile.fromTreeUri(context, treeUri)

    override suspend fun listDocuments(): List<Document> = withContext(Dispatchers.IO) {
        val root = treeDoc ?: return@withContext emptyList()
        root.listFiles()
            .filter { it.isFile && it.name?.endsWith(".txt") == true }
            .mapNotNull { file ->
                val name = stripMarkdownSyntax(
                    file.name?.removeSuffix(".txt") ?: return@mapNotNull null
                )
                val preview = runCatching {
                    context.contentResolver.openInputStream(file.uri)?.use { stream ->
                        val bytes = ByteArray(600)
                        val read = stream.read(bytes)
                        if (read <= 0) return@use ""
                        val text = String(bytes, 0, read, Charsets.UTF_8)
                        val lines = text.lines()
                        val titleIndex = lines.indexOfFirst { it.isNotBlank() }
                        lines.drop(titleIndex + 1)
                            .filter { it.isNotBlank() }
                            .map { stripMarkdownSyntax(it) }
                            .joinToString(" ")
                            .take(150)
                    } ?: ""
                }.getOrDefault("")
                Document(
                    id = file.uri.toString(),
                    title = name,
                    preview = preview,
                    content = "",
                    lastModified = file.lastModified()
                )
            }
            .sortedByDescending { it.lastModified }
    }

    override suspend fun getDocument(id: String): Document? = withContext(Dispatchers.IO) {
        val uri = Uri.parse(id)
        val content = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull() ?: return@withContext null

        val lines = content.lines()
        val titleIndex = lines.indexOfFirst { it.isNotBlank() }
        val title = if (titleIndex >= 0) lines[titleIndex].trim() else "Untitled"
        val lastModified = DocumentFile.fromSingleUri(context, uri)?.lastModified() ?: 0L

        Document(id = id, title = title, preview = "", content = content, lastModified = lastModified)
    }

    override suspend fun saveDocument(document: Document): Document = withContext(Dispatchers.IO) {
        val content = document.content
        val firstLine = content.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "Untitled"
        val fileName = "${sanitizeFilename(firstLine)}.txt"

        if (document.id.isEmpty()) {
            val root = treeDoc ?: error("SAF tree not available — permission may have been revoked")
            val file = root.createFile("text/plain", fileName)
                ?: error("Failed to create file in SAF tree")
            context.contentResolver.openOutputStream(file.uri)?.use {
                it.write(content.toByteArray(Charsets.UTF_8))
            }
            document.copy(id = file.uri.toString(), title = firstLine)
        } else {
            val uri = Uri.parse(document.id)
            DocumentFile.fromSingleUri(context, uri)?.renameTo(fileName)
            context.contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(content.toByteArray(Charsets.UTF_8))
            }
            document.copy(title = firstLine)
        }
    }

    override suspend fun deleteDocument(id: String): Unit = withContext(Dispatchers.IO) {
        DocumentFile.fromSingleUri(context, Uri.parse(id))?.delete()
    }

    private fun sanitizeFilename(name: String): String =
        name.replace(Regex("""[/\\:*?"<>|]"""), "_").trim().take(200).ifBlank { "Untitled" }

    private fun stripMarkdownSyntax(line: String): String =
        line
            .replace(Regex("^#{1,3} "), "")
            .replace(Regex("^- "), "")
            .replace(Regex("^\\d+\\. "), "")
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")
            .replace(Regex("""(?<!\*)\*(?!\*)([^*]+)\*(?!\*)"""), "$1")
}
