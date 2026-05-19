package app.knownobject.mdwriter

/**
 * Storage-agnostic contract for document persistence.
 * Swap [LocalDocumentRepository] for a Drive implementation without touching any Fragment.
 */
interface DocumentRepository {

    /** Returns metadata + preview for all documents, sorted by most-recently-modified. */
    suspend fun listDocuments(): List<Document>

    /** Returns the full document including content. Null if not found. */
    suspend fun getDocument(id: String): Document?

    /**
     * Persist [document]. If [document.id] is empty a new file is created and the
     * returned [Document] will carry the newly assigned id. Otherwise the existing
     * file is overwritten and renamed to match the first line of content.
     */
    suspend fun saveDocument(document: Document): Document

    /** Permanently removes the document. */
    suspend fun deleteDocument(id: String)
}
