package com.codepad

import java.io.File
import java.nio.file.Files
import java.util.zip.*
import kotlin.test.*

class StoreTest {
    @Test fun archiveAndHistory(){
        val tmp=Files.createTempDirectory("cp-test").toFile()
        try {
            val src=File(tmp,"src").apply{mkdir()}
            val doc=File(src,"file.txt")
            atomicWriteBytes(doc,"سلام".toByteArray())
            assertEquals("سلام",File(unpack(pack(src)),"file.txt").readText())
            val s=LocalStore(tmp)
            repeat(8){s.backup("a","$it".toByteArray(),"UTF-8")}
            assertEquals(listOf("7","6","5","4","3"),s.revisions("a").map{it.text})
            val d=EditorDocument(1,"a","سلام")
            checkBase(d,doc.readBytes())
            assertFails{checkBase(d,byteArrayOf())}
            assertTrue(s.write(d.snapshot()))
            File(tmp,"1.tmp").writeText("broken")
            assertEquals(listOf(d.snapshot()),s.drafts())
            val bad=File(tmp,"bad.zip")
            ZipOutputStream(bad.outputStream()).use{it.putNextEntry(ZipEntry("../outside"));it.write(65)}
            assertFails { unpack(bad) }
            assertFalse(File(tmp,"outside").exists())
        } finally {tmp.deleteRecursively()}
    }
}
