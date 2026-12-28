package com.codepad

import java.io.File
import java.nio.file.Files
import kotlin.concurrent.thread

/** Stateful line-oriented shell with a capped transcript. No history is persisted. */
internal class DesktopShell:ShellSession {
    @Volatile private var child:Process?=null
    private val buffer=StringBuilder()
    override val running get()=child?.isAlive==true
    override fun output()=synchronized(buffer){buffer.toString()}
    @Synchronized override fun start(dir:String?) {
        check(!running)
        val windows=System.getProperty("os.name").startsWith("Windows")
        val cmd=if(windows)listOf("cmd.exe","/d","/q") else listOf("/bin/sh")
        val cwd=File(dir ?: System.getProperty("user.home"))
        val session=ProcessBuilder(cmd).directory(cwd).redirectErrorStream(true).start()
        child=session
        synchronized(buffer){buffer.clear()}
        thread(isDaemon=true){
            runCatching {
                session.inputStream.bufferedReader().use { r ->
                    val chunks=CharArray(2048)
                    while(true){
                        val n=r.read(chunks)
                        if(n<0)break
                        synchronized(buffer) {
                            if(child===session){
                                buffer.append(chunks,0,n)
                                if(buffer.length>64000)buffer.delete(0,buffer.length-64000)
                            }
                        }
                    }
                }
            }
        }
    }
    override fun send(line:String) {
        require(line.length<4096 && '\n' !in line && '\r' !in line)
        val session=requireNotNull(child)
        check(session.isAlive)
        session.outputStream.apply{write((line+System.lineSeparator()).toByteArray());flush()}
    }
    @Synchronized override fun stop(){
        val session=child
        child=null
        if(session!=null){
            runCatching{session.descendants().use {children->children.forEach{it.destroyForcibly()}}}
            session.destroyForcibly()
        }
        synchronized(buffer){buffer.clear()}
    }
}

internal fun typeReport(name:String,text:String):String {
    require(text.length<=250000 && validLeaf(name))
    val dir=Files.createTempDirectory("codepad-inspect").toFile()
    try {
        val src=File(dir,name)
        src.writeText(text)
        val cmd=when(src.extension.lowercase()){
            "py"->listOf("pyright","--outputjson",src.absolutePath)
            "js","ts","jsx","tsx"->listOf("tsc","--noEmit","--strict","--allowJs","--checkJs","--pretty","false","--target","es2020",src.absolutePath)
            "java"->listOf("javac","-proc:none","-encoding","UTF-8","-Xlint",src.absolutePath)
            "c","cpp"->listOf(if(src.extension=="c")"clang" else "clang++","-Wall","-Wextra","-fsyntax-only",src.absolutePath)
            "kt"->listOf("kotlinc",src.absolutePath,"-d",File(dir,"out.jar").path)
            else->return "Python · JavaScript · TypeScript · Java · C/C++ · Kotlin"
        }
        val (exit,out)=runProgram(cmd,dir)
        return "[${cmd.first()} · $exit]\n"+out.ifBlank { if(exit==0)"✓" else "×" }
    }finally{dir.deleteRecursively()}
}
