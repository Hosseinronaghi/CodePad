package com.codepad

import androidx.compose.runtime.remember
import androidx.compose.ui.window.ComposeUIViewController
import platform.Foundation.NSUserDefaults

private class IosDraftGateway : FileGateway {
    override fun getPreference(key: String, defaultValue: String): String = NSUserDefaults.standardUserDefaults.stringForKey(key) ?: defaultValue
    override fun setPreference(key: String, value: String) { NSUserDefaults.standardUserDefaults.setObject(value, forKey = key) }
    private val prefs = NSUserDefaults.standardUserDefaults
    override fun readDrafts() = prefs.dictionaryRepresentation().keys.filterIsInstance<String>().filter { it.startsWith("recovery_") }.mapNotNull { key ->
        val id = key.removePrefix("recovery_").toLongOrNull() ?: return@mapNotNull null
        val raw = prefs.stringForKey(key) ?: return@mapNotNull null
        if (raw.startsWith("CP4:")) runCatching { decodeDraft(id,raw.drop(4)) }.getOrNull()
        else DraftSnapshot(id,"recovered-$id.txt",raw,null)
    }
    override fun writeDraft(id: Long, snapshot: DraftSnapshot): Boolean {
        NSUserDefaults.standardUserDefaults.setObject("CP4:" + snapshot.encode(), forKey = "recovery_$id")
        return true
    }
    override fun deleteDraft(id: Long) {
        NSUserDefaults.standardUserDefaults.removeObjectForKey("recovery_$id")
    }
    override val supportsOpen = false
    override fun open(onResult: (OpenedFile?) -> Unit) = onResult(null)
    override fun save(document: EditorDocument, onResult: (String?) -> Unit) {
        val key = "draft_${document.name}"
        NSUserDefaults.standardUserDefaults.setObject(document.field.text, forKey = key)
        onResult(key)
    }
}
fun MainViewController() = ComposeUIViewController {
    CodePadApp(remember { IosDraftGateway() })
}
