package com.codepad
import kotlin.test.*

class LanguageTest {
    @Test fun diagnostics(){
        assertEquals(1,analyse("a{}","js").pairs[2])
        assertTrue(analyse("local a = '{' -- }\n","lua").errors.isEmpty())
        assertTrue(analyse("{]","json").errors.isNotEmpty())
        assertEquals(1,outline("local function a()\nend").size)
        assertTrue(detectFoldBlocks("// {\n}").isEmpty())
    }
    @Test fun formatting(){
        assertEquals("{\r\n  a\r\n}",formatCode("{\r\na\r\n}","js",2))
        assertEquals("+ 2  b\n",compareLines("a\nc","a\nb\nc"))
        assertFalse(validLeaf(".."))
        assertTrue(validLeaf("یادداشت.md"))
    }
}
