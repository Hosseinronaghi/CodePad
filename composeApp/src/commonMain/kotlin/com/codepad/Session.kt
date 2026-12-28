package com.codepad

import androidx.compose.runtime.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import kotlinx.coroutines.*

class Session(val gateway: FileGateway) {
    val docs = mutableStateListOf<EditorDocument>()
    var id by mutableLongStateOf(1L)
    private var next = 1L
    var modal by mutableStateOf("")
    var folder by mutableStateOf<String?>(null)
    var showFiles by mutableStateOf(false)
    var refresh by mutableIntStateOf(0)
    var output by mutableStateOf("")
    var preview by mutableStateOf(false)
    var secondFocused by mutableStateOf(false)
    val editing get()=compare?.takeIf{secondFocused && !preview && it!=active} ?: active
    var compare by mutableStateOf<EditorDocument?>(null)
    val parents = mutableStateListOf<String>()
    var focus by mutableStateOf(false)
    var search by mutableStateOf(false)
    var replace by mutableStateOf(false)
    var closing by mutableStateOf<EditorDocument?>(null)
    fun requestClose(d:EditorDocument) { if(d.isDirty) closing=d else close(d) }
    var notice by mutableStateOf("")
    var busy by mutableStateOf(false)
    val active get() = docs.firstOrNull { it.id==id } ?: docs.first()
    init {
        val recovered = gateway.readDrafts()
        docs.addAll(recovered.distinctBy { it.id }.map { it.restore() })
        next = (docs.maxOfOrNull { it.id } ?: 0L)+1
        if (docs.isEmpty()) create() else id = docs.firstOrNull { it.id.toString()==gateway.getPreference("active","") }?.id ?: docs.first().id
    }
    fun create(name:String = "untitled-$next.txt", content:String="") {
        val doc = EditorDocument(next++,name,initialEncoding=gateway.getPreference("default_encoding","UTF-8"))
        if (content.isNotEmpty()) doc.edit(androidx.compose.ui.text.input.TextFieldValue(content))
        docs.add(doc)
        id=doc.id
    }
    fun existing(path:String) = docs.firstOrNull { it.fileToken?.let(gateway::identity)==gateway.identity(path) }
    fun accept(file:OpenedFile?) {
        file ?: return
        file.token?.let{gateway.rememberPath("recent",it)}
        val found = file.token?.let(::existing)
        if(found!=null) { id=found.id; return }
        val d = EditorDocument(next++,file.name,file.text,file.token,file.encoding)
        if(docs.size==1 && active.fileToken==null && !active.isDirty && active.field.text.isEmpty()) {
            gateway.deleteDraft(id)
            docs.clear()
        }
        docs.add(d)
        id=d.id
    }
    fun close(d:EditorDocument) {
        if(busy) return
        gateway.deleteDraft(d.id)
        docs.remove(d)
        if(compare==d) compare=null
        if(docs.isEmpty()) create() else if(id==d.id) id=docs.last().id
    }
    fun flush() {
        for(d in docs) if(!gateway.writeDraft(d.id,d.snapshot())) notice="Recovery failed"
        gateway.setPreference("active",id.toString())
    }
    fun save(d:EditorDocument=editing, copy:Boolean=false, done:()->Unit={}) {
        if(busy) return
        val text=d.field.text
        val charset=d.encoding
        if(!gateway.writeDraft(d.id,d.snapshot())) { notice="Recovery failed"; return }
        busy=true
        val callback:(String?)->Unit = { token ->
            busy=false
            if(token!=null) {
                gateway.rememberPath("recent",token)
                refresh++
                d.markSaved(token,text,gateway.displayName(token) ?: d.name,charset)
                notice=if(gateway.writeDraft(d.id,d.snapshot())) "Saved" else "Recovery failed"
                if(!d.isDirty) done()
            } else notice=gateway.error ?: "Save cancelled or failed"
        }
        try {
            if(copy) gateway.saveAs(d,callback) else gateway.save(d,callback)
        } catch (_:Exception) {
            busy=false
            notice="Save failed"
        }
    }
}

@Composable
fun ObserveSession(s: Session, interval:Long,writeThrough:Boolean) {
    DisposableEffect(s) {
        s.gateway.dropped = s::accept
        s.gateway.flush = s::flush
        onDispose { s.gateway.terminal?.stop();s.gateway.cloud?.disconnect();s.flush(); s.gateway.flush={};s.gateway.dropped={} }
    }
    s.docs.forEach { d ->
        key(d.id) {
            val snapshot=d.snapshot()
            LaunchedEffect(snapshot,interval,writeThrough) {
                delay(interval)
                if(d !in s.docs)return@LaunchedEffect
                if(!s.gateway.writeDraft(d.id,snapshot)) s.notice="Recovery failed"
                else if(writeThrough && !s.busy && d.isDirty && d.fileToken!=null && s.gateway.supportsFolders && d.field.composition==null && d.snapshot()==snapshot) {
                    s.save(d)
                }
            }
        }
    }
}
