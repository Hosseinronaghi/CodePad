package com.codepad
import kotlin.test.*

class ServiceTest {
    @Test fun destinationsAreExplicit() {
        assertEquals("localhost",address("http://localhost:1234/v1/chat/completions",true).host)
        assertFails {address("http://remote.invalid/path",true)}
        assertFails {address("http://localhost:1234/path",false)}
        assertFails {address("https://user@remote.invalid/path")}
        assertFails {downloadRemote("sftp://remote.invalid/%0A","name")}
        assertFails {dav("ftp://remote.invalid/file","name","pass",null)}
        assertFails {dav("sftp://remote.invalid/file","name","","data")}
    }
}
