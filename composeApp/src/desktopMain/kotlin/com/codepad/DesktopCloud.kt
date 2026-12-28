package com.codepad

import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import java.util.concurrent.FutureTask

internal class DesktopCloud: WebSync() {
    override val providers=true
    private val valid=Regex("CodePad-(drive|onedrive|dropbox)-[a-f0-9]{12}")
    private val file=Regex("workspace-[0-9]{13}-[a-f0-9]{12}\\.json")
    private fun id()=UUID.randomUUID().toString().replace("-","").take(12)
    private fun call(vararg args:String, body:String?=null, login:Boolean=false):String {
        val proc=ProcessBuilder(listOf("rclone")+args).redirectError(ProcessBuilder.Redirect.DISCARD).start()
        val out=FutureTask{proc.inputStream.bounded().decodeToString(throwOnInvalidSequence=true)}
        val input=FutureTask{proc.outputStream.use{if(body!=null)it.write(body.toByteArray())}}
        thread(isDaemon=true){out.run()}
        thread(isDaemon=true){input.run()}
        try {
            check(proc.waitFor(if(login)180L else 60L,TimeUnit.SECONDS) && proc.exitValue()==0)
            input.get(2,TimeUnit.SECONDS)
            return out.get(2,TimeUnit.SECONDS)
        }finally{proc.destroyForcibly()}
    }
    override fun add(provider:String):String {
        require(provider in setOf("drive","onedrive","dropbox"))
        val remote="CodePad-$provider-"+id()
        require(remote !in accounts())
        val options=if(provider=="drive")arrayOf("scope=drive.file") else emptyArray()
        call("config","create",remote,provider,*options,"config_is_local=true",login=true)
        check(remote in accounts())
        call("lsd","$remote:","--max-depth","1")
        return remote
    }
    override fun accounts()=call("listremotes").lineSequence().map{it.trim().removeSuffix(":")}.filter{valid.matches(it)}.toList()
    override fun backups(account:String):List<String>{
        require(valid.matches(account))
        return call("lsf","$account:CodePad","--files-only").lines().filter{file.matches(it)}.sortedDescending().take(50)
    }
    override fun read(account:String,name:String):String{
        require(valid.matches(account) && file.matches(name))
        return call("cat","$account:CodePad/$name","--count","8388609")
    }
    override fun upload(account:String,text:String):String{
        require(valid.matches(account) && text.toByteArray().size<=MAX_BYTES)
        parsePortable(text)
        val name="workspace-${System.currentTimeMillis()}-${id()}.json"
        call("rcat","$account:CodePad/$name","--immutable",body=text)
        check(read(account,name)==text)
        return name
    }
}
