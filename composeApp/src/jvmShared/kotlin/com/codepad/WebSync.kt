package com.codepad

import java.net.HttpURLConnection
import java.util.Base64

internal open class WebSync:CloudClient {
    open override val providers=false
    override fun add(provider:String):String=error("Unavailable")
    override fun accounts():List<String> =emptyList()
    override fun backups(account:String):List<String> =emptyList()
    override fun upload(account:String,text:String):String=error("Unavailable")
    override fun read(account:String,name:String):String=error("Unavailable")
    private var target:String?=null
    private var authorization:String?=null
    private var tag:String?=null
    private var baseline:String?=null
    @Synchronized override fun disconnect(){target=null;authorization=null;tag=null;baseline=null}
    private fun request(url:String,credential:String?,body:String?=null,expected:String?=null):Pair<String,String?> {
        val uri=java.net.URI(url)
        require(uri.scheme=="https" && !uri.host.isNullOrBlank() && uri.userInfo==null && uri.fragment==null && uri.query==null)
        val c=uri.toURL().openConnection() as HttpURLConnection
        try {
            c.connectTimeout=10000;c.readTimeout=16000;c.instanceFollowRedirects=false;c.useCaches=false
            if(credential!=null)c.setRequestProperty("Authorization",credential)
            if(body!=null) {
                val bytes=body.toByteArray()
                require(bytes.size<=MAX_BYTES)
                c.requestMethod="PUT"
                c.doOutput=true
                c.setFixedLengthStreamingMode(bytes.size)
                c.setRequestProperty("Content-Type","text/plain; charset=utf-8")
                if(expected==null)c.setRequestProperty("If-None-Match","*") else c.setRequestProperty("If-Match",expected)
                c.outputStream.use{it.write(bytes)}
            }
            if(c.responseCode==412)error("Conflict")
            check(c.responseCode in 200..299){"HTTP "+c.responseCode}
            val etag=c.getHeaderField("ETag")?.takeIf{it.length>2 && it.startsWith('"') && it.endsWith('"') && it.none{ch->ch.code<32}}
            val result=if(body!=null)"" else {
                val raw=c.inputStream.bounded()
                val plain=raw.decodeToString(throwOnInvalidSequence=true)
                require(isSupportedText(plain))
                plain
            }
            return result to etag
        }finally{c.disconnect()}
    }
    @Synchronized override fun connect(url:String,user:String,password:String,create:String?):String {
        val auth=if(user.isEmpty())null else "Basic "+Base64.getEncoder().encodeToString("$user:$password".toByteArray())
        if(create!=null)request(url,auth,create)
        val (text,revision)=request(url,auth)
        if(create!=null && create!=text)error("Conflict")
        checkNotNull(revision){"Strong ETag required"}
        target=url;authorization=auth;tag=revision;baseline=text
        return text
    }
    @Synchronized override fun sync(local:String):String {
        val url=requireNotNull(target)
        val (remote,version)=request(url,authorization)
        checkNotNull(version){"Strong ETag required"}
        val result=syncDecision(requireNotNull(baseline),local,remote)
        if(result!=remote){
            check(tag==version){"Conflict"}
            request(url,authorization,result,version)
            val (checkText,updated)=request(url,authorization)
            check(checkText==result){"Conflict"}
            tag=checkNotNull(updated){"Strong ETag required"}
        } else tag=version
        baseline=result
        return result
    }
}
