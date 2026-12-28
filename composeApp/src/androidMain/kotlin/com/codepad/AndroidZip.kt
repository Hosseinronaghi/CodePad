package com.codepad

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract as Documents
import java.util.zip.*

private fun ContentResolver.create(parent:Uri,mime:String,name:String):Uri {
    require(validLeaf(name))
    return requireNotNull(Documents.createDocument(this,parent,mime,name))
}

internal fun packTree(g:FileGateway,r:ContentResolver,root:Uri,cache:java.io.File) {
    val temp=java.io.File.createTempFile("codepad-",".zip",cache)
    try{
        var remaining=64L*1024*1024
        var entries=0
        val seen=mutableSetOf<String>()
        ZipOutputStream(temp.outputStream().buffered()).use { out->
            fun visit(path:String,prefix:String,depth:Int){
                require(depth<48 && seen.add(path))
                for(e in g.listFolder(path)){
                    require(validLeaf(e.name) && ++entries<=2000)
                    if(e.directory) {
                        if(e.name !in listOf(".git","build",".gradle"))visit(e.path,prefix+e.name+"/",depth+1)
                    } else {
                        val bytes=r.openInputStream(Uri.parse(e.path))!!.bounded()
                        remaining-=bytes.size
                        require(remaining>=0)
                        out.putNextEntry(ZipEntry(prefix+e.name))
                        out.write(bytes)
                        out.closeEntry()
                    }
                }
            }
            visit(root.toString(),"",0)
        }
        val dest=r.create(root,"application/zip","CodePad-"+System.currentTimeMillis()+".zip")
        r.openOutputStream(dest,"wt")!!.use { out->temp.inputStream().use {it.copyTo(out)} }
    }finally{temp.delete()}
}

internal fun unpackEntry(r:ContentResolver,parent:Uri,source:String){
    val folder=r.create(parent,Documents.Document.MIME_TYPE_DIR,"Extract-"+System.currentTimeMillis())
    val directories=mutableMapOf("" to folder)
    var remaining=64L*1024*1024
    var entries=0
    ZipInputStream(r.openInputStream(Uri.parse(source))!!.buffered()).use { zip->
        while(true){
            val item=zip.nextEntry ?: break
            val parts=item.name.removeSuffix("/").split('/')
            require(parts.size<48 && parts.all(::validLeaf) && ++entries<=2000)
            var key=""
            var dir=folder
            for(part in if(item.isDirectory)parts else parts.dropLast(1)){
                key+="/$part"
                dir=directories.getOrPut(key){r.create(dir,Documents.Document.MIME_TYPE_DIR,part)}
            }
            if(item.isDirectory)continue
            val dest=r.create(dir,"application/octet-stream",parts.last())
            r.openOutputStream(dest,"wt")!!.use{out->
                val buf=ByteArray(16384)
                while(true){
                    val n=zip.read(buf)
                    if(n<0)break
                    remaining-=n
                    require(remaining>=0)
                    out.write(buf,0,n)
                }
            }
        }
        require(entries>0)
    }
}
