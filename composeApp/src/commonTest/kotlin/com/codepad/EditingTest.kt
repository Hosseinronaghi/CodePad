package com.codepad
import kotlin.test.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

class EditingTest {
    @Test fun multiEditAndMacro(){
        val edited=replaceRanges("abcabc",listOf(TextRange(3,4),TextRange(0,1)),"✓")
        assertEquals("✓bc✓bc",edited.text)
        val macro=EditMacro()
        macro.toggle()
        macro.record(TextFieldValue("a",TextRange(1)),TextFieldValue("a!",TextRange(2)))
        macro.toggle()
        assertEquals("b!",macro.play(TextFieldValue("b",TextRange(1)))?.text)
    }
}
