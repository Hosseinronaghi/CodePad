package com.codepad

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardOpenOption.CREATE_NEW
import java.util.zip.*

internal fun pack(dir:File):File {
    val dst=File(dir,dir.name+".zip")
    require(dir.isDirectory && !dst.exists())
    val tmp=File.createTempFile(".export-",".tmp",dir)
    try{
        ZipOutputStream(tmp.outputStream()).use { out ->
            dir.walkTopDown().onEnter{!Files.isSymbolicLink(it.toPath()) && it.name !in listOf(".git",".gradle","build")}
                .filter{it!=tmp && it.isFile && !Files.isSymbolicLink(it.toPath())}.forEach{
                    out.putNextEntry(ZipEntry(it.relativeTo(dir).invariantSeparatorsPath))
                    it.inputStream().use{stream->stream.copyTo(out)}
                    out.closeEntry()
                }
        }
        Files.move(tmp.toPath(),dst.toPath())
        return dst
    } finally {tmp.delete()}
}
internal fun unpack(file:File):File {
    val dst=File(file.parentFile,file.nameWithoutExtension)
    require(!dst.exists() && validLeaf(dst.name))
    val tmp=Files.createTempDirectory(file.parentFile.toPath(),".extract-")
    try{
        var remaining=128L*1024*1024
        var entries=0
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            while(true){
                val item=zip.nextEntry ?: break
                require(++entries<=4096)
                val parts=item.name.removeSuffix("/").split('/')
                require(parts.all(::validLeaf))
                val target=tmp.resolve(item.name).normalize()
                require(target.startsWith(tmp))
                if(item.isDirectory) Files.createDirectories(target)
                else {
                    Files.createDirectories(target.parent)
                    Files.newOutputStream(target,CREATE_NEW).use{out->
                        val buffer=ByteArray(16384)
                        while(true){
                            val n=zip.read(buffer)
                            if(n<0)break
                            remaining-=n
                            require(remaining>=0)
                            out.write(buffer,0,n)
                        }
                    }
                }
            }
        }
        require(entries>0)
        Files.move(tmp,dst.toPath())
        return dst
    } finally {tmp.toFile().deleteRecursively()}
}
