package com.codepad
import androidx.compose.ui.text.input.TextFieldValue
import kotlin.test.*

class RecoveryTest {
    @Test fun migratedDraftCannotOverwriteAnUnknownFile() {
        val old = decodeDraft(4,"a\npath\nUTF-16LE-BOM\nسلام\n")
        assertNull(old.token)
        assertEquals("سلام\n",old.text)
        assertEquals("UTF-16LE-BOM",old.encoding)
    }
    @Test fun editsDuringPickerRemainDirty() {
        val d = EditorDocument(3,"a.txt","1","old")
        d.edit(TextFieldValue("2"))
        d.markSaved("new","1","src.lua")
        assertTrue(d.isDirty)
        assertEquals("lua",d.extension)
        val snapshot = d.snapshot()
        assertEquals(snapshot,decodeDraft(3,snapshot.encode()).restore().snapshot())
    }
    @Test fun emptyDraftOverExistingDocument() {
        val s = DraftSnapshot(2,"file\n2","", "xyz","UTF-8",0,"old")
        assertTrue(decodeDraft(2,s.encode()).restore().isDirty)
    }
}
