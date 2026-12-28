package com.codepad
import kotlin.test.*
import java.io.File
import java.net.InetSocketAddress
import com.sun.net.httpserver.*
import java.security.KeyStore
import javax.net.ssl.*
import java.util.concurrent.atomic.AtomicBoolean

class CloudCheck {
    @Test fun transfers(){
        val client=DesktopCloud()
        val remote="CodePad-drive-123456abcdef"
        assertTrue(remote in client.accounts())
        val content="""{"format":"CodePad/1","tabs":[{"name":"متن.txt","encoding":"UTF-8","text":"درود"}],"preferences":{}}"""
        val a=client.upload(remote,content)
        val b=client.upload(remote,content)
        assertNotEquals(a,b)
        assertEquals(setOf(a,b),client.backups(remote).toSet())
        assertEquals(content,client.read(remote,a))
    }
    @Test fun conditionalWrites(){
        val pass="temporary".toCharArray()
        val key=KeyStore.getInstance("PKCS12")
        File(System.getenv("TLS_TEST")).inputStream().use{key.load(it,pass)}
        val km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm())
        km.init(key,pass)
        val tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm())
        tm.init(key)
        val tls=SSLContext.getInstance("TLS")
        tls.init(km.keyManagers,tm.trustManagers,null)
        val prior=HttpsURLConnection.getDefaultSSLSocketFactory()
        val server=HttpsServer.create(InetSocketAddress("127.0.0.1",0),0)
        server.httpsConfigurator=HttpsConfigurator(tls)
        var value:String?=null
        var rev=0
        val race=AtomicBoolean(false)
        server.createContext("/doc"){exchange->
            val headers=exchange.requestHeaders
            var status=200
            if(exchange.requestMethod=="PUT"){
                if(race.getAndSet(false)){rev++;value="intervening"}
                if(if(value==null)headers.getFirst("If-None-Match")=="*" else headers.getFirst("If-Match")=="\"$rev\""){
                    rev++
                    value=exchange.requestBody.reader().readText()
                }else status=412
            }
            val raw=value.orEmpty().toByteArray()
            exchange.responseHeaders.set("ETag","\"$rev\"")
            exchange.sendResponseHeaders(status,raw.size.toLong())
            exchange.responseBody.use{it.write(raw)}
        }
        try {
            server.start()
            HttpsURLConnection.setDefaultSSLSocketFactory(tls.socketFactory)
            val url="https://127.0.0.1:"+server.address.port+"/doc"
            val first=WebSync()
            val second=WebSync()
            assertEquals("سلام",first.connect(url,"","","سلام"))
            assertFails{second.connect(url,"","","duplicate")}
            assertEquals("سلام",second.connect(url,"","",null))
            assertEquals("new",first.sync("new"))
            assertEquals("new",second.sync("سلام"))
            assertEquals("other",second.sync("other"))
            assertFails{first.sync("local")}
            assertEquals("other",value)
            race.set(true)
            assertFails{second.sync("unsafe")}
            assertEquals("intervening",value)
        } finally {server.stop(0);HttpsURLConnection.setDefaultSSLSocketFactory(prior)}
    }
}
