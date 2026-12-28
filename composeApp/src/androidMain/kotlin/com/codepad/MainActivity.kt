package com.codepad

import android.net.Uri
import android.provider.DocumentsContract as DC
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var gateway: FileGateway? = null
    override fun onStop() { gateway?.flush?.invoke(); super.onStop() }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { val files = rememberAndroidFileGateway(); SideEffect { gateway = files }; CodePadApp(files) }
    }
}
@Composable
fun rememberAndroidFileGateway(): FileGateway {
    val context = androidx.compose.ui.platform.LocalContext.current
    val io = rememberCoroutineScope()
    var openCallback by remember { mutableStateOf<((OpenedFile?) -> Unit)?>(null) }
    var folderCallback by remember { mutableStateOf<((String?) -> Unit)?>(null) }
    var saveCallback by remember { mutableStateOf<((String?) -> Unit)?>(null) }
    var pendingContent by remember { mutableStateOf("") }
    var pendingEncoding by remember { mutableStateOf("UTF-8") }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        folderCallback?.invoke(uri?.toString())
        folderCallback = null
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val finish = openCallback
        openCallback=null
        io.launch {
        val result = withContext(Dispatchers.IO){uri?.let {
            runCatching {
                val fileBytes = context.contentResolver.openInputStream(it)!!.use { stream -> stream.bounded() }
                val selectedEncoding = context.getSharedPreferences("codepad_settings", android.content.Context.MODE_PRIVATE).getString("default_encoding", "UTF-8") ?: "UTF-8"
                val decoded = decodeText(fileBytes, selectedEncoding)
                val text = decoded.text
                val name = context.contentResolver.query(it, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                } ?: "document.txt"
                if (!isSupportedText(text)) error("Binary file")
                runCatching { context.contentResolver.takePersistableUriPermission(it, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                OpenedFile(name, text, it.toString(), decoded.encoding)
            }.getOrNull()
        }
        }
        finish?.invoke(result)
        }
    }
    val creator = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        val done=saveCallback ?: return@rememberLauncherForActivityResult
        val content=pendingContent
        val charset=pendingEncoding
        saveCallback=null;pendingContent=""
        io.launch {
        val saved=withContext(Dispatchers.IO){uri?.let {
            runCatching {
                val encoded = encodeText(content, charset)
                require(encoded.size <= MAX_BYTES)
                context.contentResolver.openOutputStream(it, "wt")!!.use { stream -> stream.write(encoded) }
                check(context.contentResolver.openInputStream(it)!!.bounded().contentEquals(encoded))
                runCatching { context.contentResolver.takePersistableUriPermission(it,3) }
                it.toString()
            }.getOrNull()
        }
        }
        done(saved)
        }
    }
    return remember(opener, creator, folderPicker) {
        object : FileGateway {
            private val prefs = context.getSharedPreferences("codepad_settings", android.content.Context.MODE_PRIVATE)
            override fun getPreference(key: String, defaultValue: String): String = prefs.getString(key, defaultValue) ?: defaultValue
            override fun setPreference(key: String, value: String) { prefs.edit().putString(key, value).apply() }
            private val draftsDir = java.io.File(context.filesDir, "recovery")
            private val store = LocalStore(draftsDir)
            override fun readDrafts() = store.drafts()
            override fun writeDraft(id: Long, snapshot: DraftSnapshot) = store.write(snapshot)
            override fun deleteDraft(id: Long) = store.delete(id)
            override fun revisions(token: String) = store.revisions(token)
            override var flush: () -> Unit = {}
            override var error: String? = null
            override fun chooseFolder(onResult: (String?) -> Unit) {
                folderCallback = onResult
                folderPicker.launch(null)
            }
            override fun listFolder(path: String): List<FolderEntry> = runCatching {
                val treeUri = Uri.parse(path)
                val documentId = if (android.provider.DocumentsContract.isDocumentUri(context, treeUri))
                    android.provider.DocumentsContract.getDocumentId(treeUri)
                else android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                val childUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
                val columns = arrayOf(
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE
                )
                val entries = mutableListOf<FolderEntry>()
                context.contentResolver.query(childUri, columns, null, null, null)?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val childId = cursor.getString(0)
                        val name = cursor.getString(1)
                        val mime = cursor.getString(2)
                        val childDocument = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        entries.add(FolderEntry(name, childDocument.toString(), mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR))
                    }
                }
                entries.sortedWith(compareBy<FolderEntry> { !it.directory }.thenBy { it.name.lowercase() })
            }.getOrDefault(emptyList())
            override fun readEntry(path: String): OpenedFile? = runCatching {
                val uri = Uri.parse(path)
                val bytes = context.contentResolver.openInputStream(uri)!!.use { it.bounded() }
                val encoding = getPreference("default_encoding", "UTF-8")
                val decoded = decodeText(bytes, encoding)
                val name = context.contentResolver.query(uri,
                    arrayOf(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else "document.txt"
                } ?: "document.txt"
                OpenedFile(name, decoded.text, path, decoded.encoding)
            }.getOrNull()
            private fun parentUri(path:String):Uri {
                val uri=Uri.parse(path)
                return if(DC.isDocumentUri(context,uri))uri else DC.buildDocumentUriUsingTree(uri,DC.getTreeDocumentId(uri))
            }
            override val supportsArchive=true
            override fun archive(path:String,extract:Boolean,folder:String)=runCatching {
                val root=parentUri(folder)
                if(extract)unpackEntry(context.contentResolver,root,path)
                else packTree(this,context.contentResolver,root,context.cacheDir)
                true
            }.getOrDefault(false)
            override fun renameEntry(path:String,name:String)=runCatching {
                validLeaf(name) && DC.renameDocument(context.contentResolver,Uri.parse(path),name)!=null
            }.getOrDefault(false)
            override fun transfer(path:String,to:String,name:String,move:Boolean)=runCatching {
                require(validLeaf(name) && listFolder(to).none{it.name==name})
                val r=context.contentResolver
                val src=Uri.parse(path)
                val bytes=r.openInputStream(src)!!.bounded()
                val dest=DC.createDocument(r,parentUri(to),r.getType(src) ?: "application/octet-stream",name) ?: return false
                check(identity(dest.toString())!=identity(path))
                r.openOutputStream(dest,"wt")!!.use { it.write(bytes) }
                check(r.openInputStream(dest)!!.bounded().contentEquals(bytes))
                !move || (r.openInputStream(src)!!.bounded().contentEquals(bytes) && deleteEntry(path))
            }.getOrDefault(false)
            override fun createFolder(path: String, name: String): Boolean = runCatching {
                require(validLeaf(name) && name.isNotBlank() && '/' !in name && '\\' !in name)
                android.provider.DocumentsContract.createDocument(context.contentResolver,
                    parentUri(path), android.provider.DocumentsContract.Document.MIME_TYPE_DIR, name) != null
            }.getOrDefault(false)
            override fun deleteEntry(path: String): Boolean = runCatching {
                android.provider.DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(path))
            }.getOrDefault(false)
            override fun updates(){
                runCatching {context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,Uri.parse(releases)))}
            }
            @Composable override fun OnBack(enabled:Boolean,action:()->Unit){
                androidx.activity.compose.BackHandler(enabled=enabled,onBack=action)
            }
            override val embeddedWeb=true
            override val cloud=WebSync()
            override val javascriptOnly=true
            override val supportsExecution get()=runCatching{androidx.javascriptengine.JavaScriptSandbox.isSupported()}.getOrDefault(false)
            override fun execute(document:EditorDocument,onResult:(String)->Unit) {
                val source=document.field.text
                io.launch { onResult(withContext(Dispatchers.IO){evaluateJs(context.applicationContext,source)}) }
            }
            @Composable override fun Render(page:String) {
                androidx.compose.ui.viewinterop.AndroidView(factory={ ctx -> android.webkit.WebView(ctx).apply {
                    settings.javaScriptEnabled=false
                    settings.allowFileAccess=false
                    settings.allowContentAccess=false
                    settings.blockNetworkLoads=true
                    webViewClient=object:android.webkit.WebViewClient(){
                        override fun shouldOverrideUrlLoading(view:android.webkit.WebView,request:android.webkit.WebResourceRequest)=true
                    }
                }},update={view->
                    if(view.tag!=page){view.tag=page;view.loadDataWithBaseURL(null,page,"text/html","UTF-8",null)}
                },onRelease={it.destroy()})
            }
            override val supportsOpen = true
            override fun open(onResult: (OpenedFile?) -> Unit) {
                openCallback = onResult
                opener.launch(arrayOf("*/*"))
            }
            override fun displayName(token: String) = runCatching {
                context.contentResolver.query(Uri.parse(token), arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
            override fun identity(token: String) = runCatching {
                Uri.parse(token).let { it.authority + "|" + android.provider.DocumentsContract.getDocumentId(it) }
            }.getOrDefault(token)
            override fun saveAs(document: EditorDocument, onResult: (String?) -> Unit) {
                error = null
                pendingContent = document.field.text
                pendingEncoding = document.encoding
                saveCallback = onResult
                creator.launch(document.name)
            }
            override fun save(document: EditorDocument, onResult: (String?) -> Unit) {
                error = null
                val token = document.fileToken
                if (token != null) {
                    val snapshot=document.field.text
                    val charset=document.encoding
                    io.launch {
                    val result = withContext(Dispatchers.IO) { runCatching {
                        val encoded = encodeText(snapshot, charset)
                        require(encoded.size <= MAX_BYTES)
                        val uri = Uri.parse(token)
                        val old = context.contentResolver.openInputStream(uri)!!.bounded()
                        checkBase(document,old)
                        store.backup(token,old,document.savedEncoding)
                        context.contentResolver.openOutputStream(uri,"wt")!!.use { it.write(encoded) }
                        check(context.contentResolver.openInputStream(uri)!!.bounded().contentEquals(encoded)) { "Verification failed" }
                        token
                    }.onFailure { error = it.message ?: "Save failed" }.getOrNull()
                    }
                    onResult(result)
                    }
                } else {
                    pendingContent = document.field.text
                    pendingEncoding = document.encoding
                    saveCallback = onResult
                    creator.launch(document.name)
                }
            }
        }
    }
}
