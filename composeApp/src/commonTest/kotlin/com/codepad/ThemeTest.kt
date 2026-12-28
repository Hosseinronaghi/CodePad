package com.codepad
import kotlin.test.*

class ThemeTest {
    @Test fun syntaxStylesNeverAlterText() {
        for(ext in listOf("lua","wiki","js","php","sql","json")){
            for(light in listOf(false,true)){
                val raw="local x = 33 -- سلام\n{{پانویس}}\n[[پیوند|عنوان]]\n'★'"
                assertEquals(raw,highlighted(raw,ext,light).text)
            }
        }
    }
    @Test fun lineEndingAndIndentation(){
        val before=androidx.compose.ui.text.input.TextFieldValue("a\r\n{",androidx.compose.ui.text.TextRange(4))
        val after=androidx.compose.ui.text.input.TextFieldValue("a\r\n{\n",androidx.compose.ui.text.TextRange(5))
        assertEquals("a\r\n{\r\n  ",indentInput(before,after,2).text)
    }
}
