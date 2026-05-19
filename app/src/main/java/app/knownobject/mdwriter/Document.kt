package app.knownobject.mdwriter

data class Document(
    val id: String,          // opaque — local uses MediaStore _ID, Drive will use Drive fileId
    val title: String,       // derived from first non-blank line of content
    val preview: String,     // first ~150 chars after the title line, for list display
    val content: String,     // full text; empty string when loaded from list (not opened yet)
    val lastModified: Long   // epoch millis
)
