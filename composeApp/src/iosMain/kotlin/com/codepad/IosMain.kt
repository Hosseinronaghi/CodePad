package com.codepad

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSNotificationCenter

/** The Swift host owns security-scoped URLs and document pickers. */
object AppleFiles {
    internal var opened: ((OpenedFile?) -> Unit)?=null
    internal var saved: ((String?) -> Unit)?=null
    internal var autosave:(()->Unit)?=null
    internal var lastName:String?=null
    internal var error:String?=null
    var pendingName=""
        internal set
    var content=""
        internal set
    var baseline=""
        internal set
    var path=""
        internal set
    fun finishOpen(name:String,text:String,token:String){
        val cb=opened
        opened=null
        cb?.invoke(if(token.isBlank())null else OpenedFile(name,text,token))
    }
    fun finishSave(name:String,token:String,reason:String){
        val cb=saved
        saved=null
        lastName=name
        error=reason.ifBlank { null }
        content="";baseline="";path=""
        cb?.invoke(token.ifBlank { null })
    }
    fun checkpoint(){autosave?.invoke()}
    internal fun request(action:String){NSNotificationCenter.defaultCenter.postNotificationName(action,null)}
}

private class IosDraftGateway : FileGateway {
    private val prefs = NSUserDefaults.standardUserDefaults
    override fun getPreference(key:String,defaultValue:String)=prefs.stringForKey(key) ?: defaultValue
    override fun setPreference(key:String,value:String){prefs.setObject(value,forKey=key)}
    override fun readDrafts()=prefs.dictionaryRepresentation().keys.filterIsInstance<String>().filter { it.startsWith("recovery_") }.mapNotNull{key->
        val id=key.removePrefix("recovery_").toLongOrNull() ?: return@mapNotNull null
        val raw=prefs.stringForKey(key) ?: return@mapNotNull null
        if(raw.startsWith("CP4:"))runCatching{decodeDraft(id,raw.drop(4))}.getOrNull()
        else DraftSnapshot(id,"recovered-$id.txt",raw,null)
    }
    override fun writeDraft(id:Long,snapshot:DraftSnapshot):Boolean {
        prefs.setObject("CP4:"+snapshot.encode(),forKey="recovery_$id")
        return true
    }
    override fun deleteDraft(id:Long){prefs.removeObjectForKey("recovery_$id")}
    override var flush:()->Unit
        get()=AppleFiles.autosave ?: {}
        set(value){AppleFiles.autosave=value}
    override val supportsOpen=true
    override val supportsFolders=false
    override val error get()=AppleFiles.error
    override fun displayName(token:String)=AppleFiles.lastName
    override fun open(onResult:(OpenedFile?)->Unit){
        AppleFiles.opened=onResult
        AppleFiles.request("CodePadOpen")
    }
    override fun save(document:EditorDocument,onResult:(String?)->Unit)=persist(document,document.fileToken.orEmpty(),onResult)
    override fun saveAs(document:EditorDocument,onResult:(String?)->Unit)=persist(document,"",onResult)
    private fun persist(d:EditorDocument,token:String,cb:(String?)->Unit) {
        if(d.encoding!="UTF-8"){AppleFiles.error="iOS · UTF-8 only";cb(null);return}
        AppleFiles.saved=cb
        AppleFiles.pendingName=d.name
        AppleFiles.content=d.field.text
        AppleFiles.baseline=d.savedText
        AppleFiles.path=token
        AppleFiles.request("CodePadSave")
    }
}
fun MainViewController()=ComposeUIViewController { CodePadApp(remember{IosDraftGateway()}) }
