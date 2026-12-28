package com.codepad

import androidx.compose.runtime.remember
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.swing.JFileChooser

private class DesktopGateway : FileGateway {
    private val prefs = java.util.prefs.Preferences.userNodeForPackage(DesktopGateway::class.java)
    override fun getPreference(key: String, defaultValue: String): String = prefs.get(key, defaultValue)
    override fun setPreference(key: String, value: String) { prefs.put(key, value) }
    private val draftsDir = File(System.getProperty("user.home"), ".codepad/recovery")
    private val store = LocalStore(draftsDir)
    override fun readDrafts() = store.drafts()
    override fun writeDraft(id: Long, snapshot: DraftSnapshot) = store.write(snapshot)
    override fun deleteDraft(id: Long) = store.delete(id)
    override fun revisions(token: String) = store.revisions(token)
    override var flush: () -> Unit = {}
    override var error: String? = null
    override fun chooseFolder(onResult: (String?) -> Unit) {
        val chooser = JFileChooser().apply { fileSelectionMode = JFileChooser.DIRECTORIES_ONLY }
        onResult(if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.canonicalPath else null)
    }
    override fun listFolder(path: String): List<FolderEntry> = runCatching {
        File(path).listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase() })
            ?.filterNot { Files.isSymbolicLink(it.toPath()) }?.map { FolderEntry(it.name, it.canonicalPath, it.isDirectory) } ?: emptyList()
    }.getOrDefault(emptyList())
    override fun readEntry(path: String): OpenedFile? = runCatching {
        val file = File(path)
        require(file.isFile)
        val result = decodeText(file.inputStream().bounded(), getPreference("default_encoding", "UTF-8"))
        OpenedFile(file.name, result.text, file.canonicalPath, result.encoding)
    }.getOrNull()
    override fun renameEntry(path:String,name:String)=transfer(path,File(path).parent,name,true)
    override fun transfer(path:String,to:String,name:String,move:Boolean) = runCatching {
        require(validLeaf(name))
        val src=File(path).toPath()
        val dest=File(to,name).toPath()
        require(!Files.isSymbolicLink(src) && !Files.exists(dest))
        if(move) Files.move(src,dest) else Files.copy(src,dest)
        true
    }.getOrDefault(false)
    override val supportsArchive=true
    override fun archive(path:String,extract:Boolean,folder:String) = runCatching {
        if(extract)unpack(File(path)) else pack(File(path))
        true
    }.getOrDefault(false)
    override fun createFolder(path: String, name: String): Boolean {
        if (name.isBlank() || name == "." || name == ".." || name.any { it == '/' || it == '\\' }) return false
        return runCatching { File(path, name).mkdir() }.getOrDefault(false)
    }
    override fun deleteEntry(path: String): Boolean = runCatching {
        val file = File(path)
        file.isFile && file.delete()
    }.getOrDefault(false)
    override var dropped:(OpenedFile)->Unit = {}
    override val services=true
    override val terminal=DesktopShell()
    override val cloud=DesktopCloud()
    override fun inspectCode(name:String,text:String)=typeReport(name,text)
    override fun command(dir:String?,tool:String,input:String)=console(dir,tool,input)
    override fun ask(endpoint:String,model:String,key:String,task:String,code:String)=askService(endpoint,model,key,task,code)
    override fun remote(endpoint:String,user:String,pass:String,upload:String?)=dav(endpoint,user,pass,upload)
    override fun updates(){runCatching{java.awt.Desktop.getDesktop().browse(java.net.URI(releases))}}
    override val canBrowse=true
    override fun openWeb(page:String)=runCatching {
        val temp=File.createTempFile("codepad-preview-",".html")
        temp.deleteOnExit()
        temp.writeText(page)
        java.awt.Desktop.getDesktop().browse(temp.toURI())
        true
    }.getOrDefault(false)
    override val supportsExecution = true
    override fun execute(document: EditorDocument, onResult: (String) -> Unit) {
        // Executes user-authored code only after the Run button is pressed.
        // This is NOT a security sandbox; use only trusted source files.
        val code = document.field.text
        val extension = document.extension
        Thread {
            val directory = Files.createTempDirectory("codepad-execute-").toFile()
            try {
                val output = when (extension) {
                    "py","js","lua","rb","sh" -> {
                        val tool=mapOf("py" to (if(System.getProperty("os.name").startsWith("Windows"))"python" else "python3"),
                            "js" to "node","lua" to "lua","rb" to "ruby","sh" to "bash").getValue(extension)
                        val file=File(directory,"main.$extension")
                        file.writeText(code)
                        runProgram(listOf(tool,file.absolutePath),directory)
                    }
                    "c","cpp","rs","go" -> {
                        val file=File(directory,"main.$extension")
                        file.writeText(code)
                        val binary=File(directory,"main"+if(System.getProperty("os.name").startsWith("Windows"))".exe" else "")
                        val tool=mapOf("c" to "gcc","cpp" to "g++","rs" to "rustc","go" to "go").getValue(extension)
                        val args=if(extension=="go") listOf(tool,"build","-o",binary.absolutePath,file.absolutePath) else listOf(tool,file.absolutePath,"-o",binary.absolutePath)
                        val result=runProgram(args,directory)
                        if(result.first==0)runProgram(listOf(binary.absolutePath),directory) else result
                    }
                    "php" -> {
                        val source = File(directory, "snippet.php")
                        source.writeText(code, Charsets.UTF_8)
                        runProgram(listOf("php", source.absolutePath), directory)
                    }
                    "java" -> {
                        val className = Regex("\\bpublic\\s+class\\s+(\\w+)").find(code)?.groupValues?.get(1)
                            ?: Regex("\\bclass\\s+(\\w+)").find(code)?.groupValues?.get(1)
                            ?: "Main"
                        if (!className.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) "Invalid Java class name"
                        else {
                            val source = File(directory, className + ".java")
                            source.writeText(code, Charsets.UTF_8)
                            val compile = runProgram(listOf("javac", source.absolutePath), directory)
                            if (compile.first != 0) compile.second
                            else runProgram(listOf("java", "-cp", directory.absolutePath, className), directory).second
                        }
                    }
                    else -> "Supported: PHP, Java, Python, JS, C, C++, Rust, Go, Ruby, Lua, Bash."
                }
                onResult(if (output is Pair<*, *>) output.second.toString() else output.toString())
            } catch (e: Exception) {
                onResult(e.message ?: "Unable to execute code; check installed PHP/JDK runtime.")
            } finally {
                directory.deleteRecursively()
            }
        }.start()
    }
    override val supportsOpen = true
    override fun open(onResult: (OpenedFile?) -> Unit) {
        val chooser = JFileChooser()
        if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
            val file = chooser.selectedFile
            onResult(runCatching {
                val decoded = decodeText(file.inputStream().bounded(), getPreference("default_encoding", "UTF-8"))
                OpenedFile(file.name, decoded.text, file.canonicalPath, decoded.encoding)
            }.getOrNull())
        } else onResult(null)
    }
    override fun displayName(token: String) = File(token).name
    override fun saveAs(document: EditorDocument, onResult: (String?) -> Unit) = persist(document,true,onResult)
    override fun save(document: EditorDocument, onResult: (String?) -> Unit) = persist(document,false,onResult)
    private fun persist(document: EditorDocument, choose: Boolean, done: (String?) -> Unit) {
        error = null
        val path = document.fileToken
        val file = if (!choose && path != null) File(path) else {
            val picker = JFileChooser().apply { selectedFile = File(document.name) }
            if (picker.showSaveDialog(null) != JFileChooser.APPROVE_OPTION) return done(null)
            if (picker.selectedFile.exists() && javax.swing.JOptionPane.showConfirmDialog(null,
                "Replace " + picker.selectedFile.name + "?", "CodePad", javax.swing.JOptionPane.YES_NO_OPTION) != 0) return done(null)
            picker.selectedFile
        }
        done(runCatching {
            val target = file.canonicalFile
            val data = encodeText(document.field.text,document.encoding)
            require(data.size <= MAX_BYTES)
            if (!choose && path != null) require(target.isFile) { "Missing file" }
            if (target.exists()) {
                val previous = target.inputStream().bounded()
                if (target.path == path) checkBase(document,previous)
                store.backup(target.path,previous,document.savedEncoding)
            }
            atomicWriteBytes(target,data)
            target.path
        }.onFailure { error = it.message ?: "Save failed" }.getOrNull())
    }
}

internal fun runProgram(command: List<String>, folder: File): Pair<Int, String> {
    val process = ProcessBuilder(command).directory(folder).redirectErrorStream(true).start()
    process.outputStream.close()
    val output = StringBuffer()
    val reader = Thread {
        process.inputStream.bufferedReader().use { stream ->
            val chars=CharArray(4096)
            while (true) {
                val n=stream.read(chars)
                if(n<0)break
                if(output.length<100000)output.append(chars,0,minOf(n,100000-output.length))
            }
        }
    }
    reader.isDaemon = true
    reader.start()
    val done = process.waitFor(10, java.util.concurrent.TimeUnit.SECONDS)
    if (!done) {
        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
        reader.join(1000)
        return -1 to "Execution timed out after 10 seconds."
    }
    reader.join(1000)
    return process.exitValue() to output.toString()
}

fun main() = application {
    val gateway = remember { DesktopGateway() }
    Window(onCloseRequest = { gateway.flush(); exitApplication() }, title = "CodePad") {
        androidx.compose.runtime.DisposableEffect(window) {
            val previous=window.dropTarget
            window.dropTarget=java.awt.dnd.DropTarget(window,object:java.awt.dnd.DropTargetAdapter(){
                override fun drop(event:java.awt.dnd.DropTargetDropEvent) {
                    val flavor=java.awt.datatransfer.DataFlavor.javaFileListFlavor
                    if(!event.isDataFlavorSupported(flavor)){event.rejectDrop();return}
                    event.acceptDrop(java.awt.dnd.DnDConstants.ACTION_COPY)
                    val files=(event.transferable.getTransferData(flavor) as List<*>).filterIsInstance<File>().take(20)
                    event.dropComplete(true)
                    Thread {
                        for(file in files)gateway.readEntry(file.path)?.let{doc->java.awt.EventQueue.invokeLater{gateway.dropped(doc)}}
                    }.start()
                }
            })
            onDispose {window.dropTarget=previous}
        }
        CodePadApp(gateway)
    }
}
