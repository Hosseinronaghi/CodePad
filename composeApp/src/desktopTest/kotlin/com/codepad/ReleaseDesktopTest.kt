package com.codepad

import kotlin.test.*
import java.nio.file.Files

class ReleaseDesktopTest {
    @Test fun persistentShellKeepsState(){
        val session=DesktopShell()
        val tmp=Files.createTempDirectory("cp-shell-").toFile()
        try {
            session.start(tmp.path)
            session.send("value=CodePad")
            session.send("printf '%s' \"$"+"value\"")
            repeat(60){if(!session.output().contains("CodePad"))Thread.sleep(50)}
            assertTrue(session.output().contains("CodePad"))
        } finally {session.stop();tmp.deleteRecursively()}
        assertFalse(session.running)
    }
    @Test fun nativeTypeChecker(){
        assertTrue(typeReport("Test.java","class Test { int x = true; }").contains("error"))
        assertTrue(typeReport("Test.java","class Test { int x = 2; }").contains("✓"))
    }
    @Test fun mustUseHttps(){
        val client=WebSync()
        assertFails{client.connect("http://server/doc","owner","password",null)}
        assertFails{client.connect("https://user@server/doc","","",null)}
        assertFails{client.sync("disconnected")}
        assertFails{DesktopCloud().backups("../../")}
    }
}
