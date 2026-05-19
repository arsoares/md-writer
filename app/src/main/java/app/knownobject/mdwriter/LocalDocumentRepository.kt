package app.knownobject.mdwriter

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Stores .txt files in Internal Storage → Documents → MD Writer via the MediaStore API.
 * No storage permissions are required because we only access files this app created.
 *
 * Replacing this class with a DriveDocumentRepository requires no changes outside this file
 * and [MdWriterApplication].
 */
class LocalDocumentRepository(private val context: Context) : DocumentRepository {

    companion object {
        private const val FOLDER = "Documents/MD Writer"
        private const val MIME_TYPE = "text/plain"
        private const val PREVIEW_BYTES = 600
        private const val MAX_FILENAME_CHARS = 200
        private val COLLECTION = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
    }

    override suspend fun listDocuments(): List<Document> = withContext(Dispatchers.IO) {
        val documents = mutableListOf<Document>()

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_MODIFIED
        )
        // LIKE on path so subfolders are excluded; extension filter instead of MIME_TYPE so
        // files added externally (where MediaStore may not have set MIME yet) are included.
        val selection =
            "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND " +
            "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf("$FOLDER/%", "%.txt")
        val sortOrder = "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"

        context.contentResolver.query(
            COLLECTION, projection, selection, selectionArgs, sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)

            while (cursor.moveToNext()) {
                val rawId = cursor.getLong(idCol)
                val name = stripMarkdownSyntax(cursor.getString(nameCol).removeSuffix(".txt"))
                val lastModified = cursor.getLong(dateCol) * 1000L

                val uri = ContentUris.withAppendedId(COLLECTION, rawId)
                val preview = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bytes = ByteArray(PREVIEW_BYTES)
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

                documents += Document(
                    id = rawId.toString(),
                    title = name,
                    preview = preview,
                    content = "",
                    lastModified = lastModified
                )
            }
        }
        documents
    }

    override suspend fun getDocument(id: String): Document? = withContext(Dispatchers.IO) {
        val uri = ContentUris.withAppendedId(COLLECTION, id.toLong())

        val content = runCatching {
            context.contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }
        }.getOrNull() ?: return@withContext null

        val title = content.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "Untitled"
        val preview = content.lines()
            .drop(content.lines().indexOfFirst { it.isNotBlank() } + 1)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .take(150)

        var lastModified = 0L
        context.contentResolver.query(
            uri,
            arrayOf(MediaStore.MediaColumns.DATE_MODIFIED),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) lastModified = cursor.getLong(0) * 1000L
        }

        Document(
            id = id,
            title = title,
            preview = preview,
            content = content,
            lastModified = lastModified
        )
    }

    override suspend fun saveDocument(document: Document): Document = withContext(Dispatchers.IO) {
        val content = document.content
        val firstLine = content.lines().firstOrNull { it.isNotBlank() }?.trim() ?: "Untitled"
        val fileName = "${sanitizeFilename(firstLine)}.txt"

        if (document.id.isEmpty()) {
            // New document — insert into MediaStore
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, MIME_TYPE)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "$FOLDER/")
            }
            val uri = context.contentResolver.insert(COLLECTION, values)
                ?: error("MediaStore insert failed")

            context.contentResolver.openOutputStream(uri)?.use {
                it.write(content.toByteArray(Charsets.UTF_8))
            }

            document.copy(id = ContentUris.parseId(uri).toString(), title = firstLine)
        } else {
            // Existing document — update content and rename if title changed
            val uri = ContentUris.withAppendedId(COLLECTION, document.id.toLong())

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            }
            context.contentResolver.update(uri, values, null, null)

            context.contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(content.toByteArray(Charsets.UTF_8))
            }

            document.copy(title = firstLine)
        }
    }

    override suspend fun deleteDocument(id: String): Unit = withContext(Dispatchers.IO) {
        val uri = ContentUris.withAppendedId(COLLECTION, id.toLong())
        context.contentResolver.delete(uri, null, null)
    }

    private fun sanitizeFilename(name: String): String =
        name.replace(Regex("""[/\\:*?"<>|]"""), "_")
            .trim()
            .take(MAX_FILENAME_CHARS)
            .ifBlank { "Untitled" }

    /**
     * Strips Markdown syntax markers from a single line so the library shows
     * clean text. Operates on one line at a time (no newlines in input).
     *
     * Stripping order matters: heading/list prefixes first, then inline marks.
     */
    private fun stripMarkdownSyntax(line: String): String =
        line
            .replace(Regex("^#{1,3} "), "")                         // # / ## / ###
            .replace(Regex("^- "), "")                               // unordered list bullet
            .replace(Regex("^\\d+\\. "), "")                        // ordered list "N. "
            .replace(Regex("""\*\*([^*]+)\*\*"""), "$1")            // **bold**
            .replace(Regex("""(?<!\*)\*(?!\*)([^*]+)\*(?!\*)"""), "$1") // *italic*
}
