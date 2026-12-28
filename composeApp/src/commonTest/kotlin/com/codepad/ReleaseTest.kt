package com.codepad

import kotlin.test.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

class ReleaseTest {
    @Test fun hiddenSourceIsSavedAndEditable(){
        val text="head\nfun f(){\n  x()\n}\nend"
        val m=foldMapper(text,detectFoldBlocks(text).first())!!
        assertEquals("head\nfun f(){…\nend",m.project(AnnotatedString(text)).text)
        for(i in 0..m.originalToTransformed(text.length))assertEquals(i,m.originalToTransformed(m.transformedToOriginal(i)))
        val d=EditorDocument(1,"a.kt",text)
        d.fold=m
        d.insert("top\n")
        assertEquals("top\n"+text,d.snapshot().text)
        assertEquals(m.from+4,d.fold!!.from)
        d.edit(TextFieldValue("top\n"+text.replace("x()","hidden")))
        assertNull(d.fold)
        assertEquals("top\n"+text,d.field.text)
        d.undo()
        assertEquals(text,d.field.text)
    }
    @Test fun endsAndCrLf(){
        val text="f {\r\n}\r\nend"
        val m=foldMapper(text,detectFoldBlocks(text).first())!!
        assertEquals("f {…\r\nend",m.project(AnnotatedString(text)).text)
        val d=EditorDocument(1,"a.kt",text)
        d.fold=m
        d.edit(TextFieldValue(text,TextRange(m.from+1)))
        assertNull(d.fold)
    }
    @Test fun neverOverwritesTwoChanges(){
        assertFailsWith<IllegalStateException>{syncDecision("base","local","server")}
        assertEquals("two",syncDecision("one","one","two"))
        assertEquals("two",syncDecision("one","two","one"))
        assertEquals("",syncDecision("one","","one"))
        assertEquals("سه",syncDecision("دو","سه","سه"))
    }
}
