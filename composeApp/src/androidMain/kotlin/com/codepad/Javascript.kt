package com.codepad

import android.content.Context
import androidx.javascriptengine.JavaScriptSandbox
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonPrimitive

internal fun evaluateJs(context:Context,source:String):String {
    if(source.length>120000)return "JS · 120000 characters max"
    val result=runCatching {
        check(JavaScriptSandbox.isSupported())
        val pending=JavaScriptSandbox.createConnectedInstanceAsync(context)
        val sandbox=try {pending.get(8,TimeUnit.SECONDS)}
            catch(e:Exception){pending.cancel(true);throw e}
        try{
            val isolate=sandbox.createIsolate()
            try {
                val script="""(function(){
                    const out=[];
                    function log(...args){if(out.length<256)out.push(args.map(String).join(" ").slice(0,512))}
                    globalThis.console={log,info:log,warn:log,error:log};
                    try {
                        const result=(0,eval)(${JsonPrimitive(source)});
                        if(result!==undefined)log(result);
                    } catch(e) {log(String(e));}
                    return out.join("\n").slice(0,32000);
                })()"""
                isolate.evaluateJavaScriptAsync(script).get(5,TimeUnit.SECONDS).orEmpty().ifEmpty{"✓"}
            } finally {isolate.close()}
        } finally {sandbox.close()}
    }
    return result.getOrElse { "JS · "+it.javaClass.simpleName }
}
