package com.codepad
import kotlin.test.*
import androidx.compose.ui.text.input.TextFieldValue
class SessionTest {
    private class Gateway:FileGateway {
        val records=mutableMapOf<Long,DraftSnapshot>()
        override val supportsOpen=true
        override fun open(onResult:(OpenedFile?)->Unit)=onResult(null)
        override fun save(document:EditorDocument,onResult:(String?)->Unit)=onResult(document.fileToken)
        override fun readDrafts()=records.values.toList()
        override fun writeDraft(id:Long,snapshot:DraftSnapshot):Boolean{records[id]=snapshot;return true}
        override fun deleteDraft(id:Long){records.remove(id)}
    }
    @Test fun restoreAndKeepOtherTabs(){
        val g=Gateway()
        val s=Session(g)
        val f=OpenedFile("file.txt","old","path")
        s.accept(f)
        s.active.edit(TextFieldValue("new"))
        s.accept(f)
        assertEquals(1,s.docs.size)
        s.create()
        s.flush()
        val t=Session(g)
        t.accept(f)
        assertEquals("new",t.active.field.text)
        assertTrue(t.active.isDirty)
        t.close(t.docs.last())
        t.save()
        assertFalse(t.active.isDirty)
        assertEquals(1,g.records.size)
    }
    @Test fun webPreviewDoesNotGrantScriptAccessByDefault(){
        val html=webPage("<h1>سلام</h1>","html",false)
        assertFalse(html.contains("allow-scripts"))
        assertTrue(html.contains("&lt;h1&gt;"))
    }
}
