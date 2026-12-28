package com.codepad

import kotlinx.serialization.json.*

val encodings = listOf("UTF-8","UTF-8-BOM","UTF-16LE","UTF-16LE-BOM","UTF-16BE","UTF-16BE-BOM","Windows-1256","Windows-1252","ISO-8859-1")

fun DraftSnapshot.encode() = buildJsonObject {
    put("name", name)
    put("text", text)
    put("encoding", encoding)
    put("cursor", cursor)
    token?.let { put("token", it) }
    base?.let { put("base", it) }
    put("originalEncoding", originalEncoding)
}.toString()

fun decodeDraft(id: Long, raw: String): DraftSnapshot {
    if (raw.startsWith("{") && '\n' !in raw) {
        val j = Json.parseToJsonElement(raw).jsonObject
        fun get(k: String) = j[k]?.jsonPrimitive?.content
        return DraftSnapshot(id, requireNotNull(get("name")), requireNotNull(get("text")), get("token"),
            get("encoding") ?: "UTF-8", get("cursor")?.toIntOrNull() ?: 0, get("base"), get("originalEncoding") ?: "UTF-8")
    }
    val lines = raw.split('\n', limit=4)
    require(lines.size >= 3)
    val versioned = lines.size == 4 && lines[2] in encodings
    // A legacy draft has no verified baseline. Its first save must use a picker.
    return DraftSnapshot(id, lines[0], if (versioned) lines[3] else raw.split('\n',limit=3)[2],
        null, if (versioned) lines[2] else "UTF-8")
}

fun EditorDocument.snapshot() = DraftSnapshot(id, name, field.text, fileToken, encoding,
    field.selection.start, savedText, savedEncoding)

fun DraftSnapshot.restore(): EditorDocument {
    val result = EditorDocument(id, name, base.orEmpty(), if (base != null) token else null, originalEncoding)
    result.encoding = encoding
    result.edit(androidx.compose.ui.text.input.TextFieldValue(text, androidx.compose.ui.text.TextRange(cursor.coerceIn(0,text.length))))
    return result
}
