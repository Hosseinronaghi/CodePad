package com.codepad

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.TextFieldValue

class EditorDocument(val id: Long, initialName: String, initialText: String = "", initialToken: String? = null, initialEncoding: String = "UTF-8") {
    var fold by mutableStateOf<FoldMap?>(null)
    val macro=EditMacro()
    val ranges=androidx.compose.runtime.mutableStateListOf<androidx.compose.ui.text.TextRange>()
    val bookmarks = androidx.compose.runtime.mutableStateListOf<Int>()
    var vertical by mutableStateOf(0)
    var horizontal by mutableStateOf(0)
    var encoding by mutableStateOf(initialEncoding)
    var savedEncoding by mutableStateOf(initialEncoding)
        private set
    var name by mutableStateOf(initialName)
    var field by mutableStateOf(TextFieldValue(initialText))
        private set
    var savedText by mutableStateOf(initialText)
        private set
    var fileToken by mutableStateOf(initialToken)
        private set
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set
    val isDirty: Boolean get() = this.field.text != savedText || encoding != savedEncoding
    val extension: String get() = name.substringAfterLast('.', "").lowercase()

    fun edit(next: TextFieldValue) {
        if (next == field) return
        val hidden=fold
        if(hidden!=null) {
            if(next.text!=field.text){
                val prefix=field.text.commonPrefixWith(next.text).length
                val suffix=field.text.commonSuffixWith(next.text).length.coerceAtMost(minOf(field.text.length,next.text.length)-prefix)
                if(hidden.intersects(prefix,field.text.length-suffix)){
                    fold=null
                    return
                }
                if(prefix<=hidden.from) {
                    val delta=next.text.length-field.text.length
                    fold=FoldMap(hidden.from+delta,hidden.until+delta)
                }
            }
            if(fold?.intersects(next.selection.min,next.selection.max)==true)fold=null
        }
        macro.record(field,next)
        if (next.text != field.text) {
            ranges.clear()
            while (undoStack.isNotEmpty() && (undoStack.size >= 200 || undoStack.sumOf { it.text.length.toLong() } + field.text.length > 4_000_000)) undoStack.removeFirst()
            undoStack.addLast(field)
            redoStack.clear()
        }
        field = next
        syncHistory()
    }
    fun undo() {
        fold=null
        if (undoStack.isEmpty()) return
        redoStack.addLast(field)
        ranges.clear()
        field = undoStack.removeLast()
        syncHistory()
    }
    fun redo() {
        fold=null
        if (redoStack.isEmpty()) return
        undoStack.addLast(field)
        ranges.clear()
        field = redoStack.removeLast()
        syncHistory()
    }
    fun markSaved(token: String, savedSnapshot: String, newName: String = name, charset: String = encoding) {
        name = newName
        savedEncoding = charset
        fileToken = token
        savedText = savedSnapshot
    }
    private fun syncHistory() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }
}
data class DraftSnapshot(val id: Long, val name: String, val text: String, val token: String?, val encoding: String = "UTF-8",
    val cursor: Int = 0, val base: String? = null, val originalEncoding: String = encoding)
data class Revision(val date: String, val text: String)
data class FolderEntry(val name: String, val path: String, val directory: Boolean)
interface FileGateway {
    fun chooseFolder(onResult: (String?) -> Unit) = onResult(null)
    fun listFolder(path: String): List<FolderEntry> = emptyList()
    fun readEntry(path: String): OpenedFile? = null
    val embeddedWeb get()=false
    val canBrowse get()=false
    fun openWeb(page:String):Boolean=false
    @androidx.compose.runtime.Composable fun Render(page:String) {}
    val services get()=false
    val terminal:ShellSession? get()=null
    val cloud:CloudClient? get()=null
    val javascriptOnly get()=false
    fun inspectCode(name:String,text:String):String=error("No compiler")
    fun command(dir:String?,tool:String,input:String):String=error("Unavailable")
    fun ask(endpoint:String,model:String,key:String,task:String,code:String):String=error("Unavailable")
    fun remote(endpoint:String,user:String,pass:String,upload:String?):String=error("Unavailable")
    fun updates() {}
    val supportsExecution: Boolean get() = false
    fun execute(document: EditorDocument, onResult: (String) -> Unit) { onResult("Code execution is not available on this platform.") }
    fun renameEntry(path:String,name:String):Boolean=false
    fun transfer(path:String, to:String,name:String,move:Boolean):Boolean=false
    fun archive(path:String,extract:Boolean,folder:String):Boolean=false
    val supportsArchive get()=false
    fun createFolder(path: String, name: String): Boolean = false
    fun deleteEntry(path: String): Boolean = false
    fun getPreference(key: String, defaultValue: String): String = defaultValue
    fun setPreference(key: String, value: String) {}
    fun readDrafts(): List<DraftSnapshot> = emptyList()
    fun writeDraft(id: Long, snapshot: DraftSnapshot): Boolean = false
    fun revisions(token: String): List<Revision> = emptyList()
    fun displayName(token: String): String? = null
    fun identity(token: String) = token
    var flush: () -> Unit
        get() = {}
        set(value) {}
    val supportsFolders get() = supportsOpen
    val error: String? get() = null
    fun deleteDraft(id: Long) {}
    var dropped: (OpenedFile)->Unit
        get() = {}
        set(value) {}
    @androidx.compose.runtime.Composable fun OnBack(enabled:Boolean,action:()->Unit) {}
    val supportsOpen: Boolean
    fun open(onResult: (OpenedFile?) -> Unit)
    fun save(document: EditorDocument, onResult: (String?) -> Unit)
    fun saveAs(document: EditorDocument, onResult: (String?) -> Unit) = save(document, onResult)
}
data class OpenedFile(val name: String, val text: String, val token: String?, val encoding: String = "UTF-8")
fun isSupportedText(text: String): Boolean = '\u0000' !in text
