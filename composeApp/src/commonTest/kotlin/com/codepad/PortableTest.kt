package com.codepad
import kotlin.test.*

class PortableTest {
    @Test fun noBindingsFromBackup(){
        val data="""{"format":"CodePad/1","tabs":[{"name":"a.txt","text":"hello","encoding":"UTF-8","token":"outside"}],"preferences":{"indent":"2"}}"""
        assertNull(parsePortable(data).tabs.first().token)
        assertFails{parsePortable(data.replace("a.txt","../a.txt"))}
        assertFails{parsePortable(data.replace("\"2\"","\"99\""))}
    }
}
