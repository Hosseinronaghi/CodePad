package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.serialization.json.*

private fun htmlEscape(value:String)=value.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;").replace("\"","&quot;")

fun webPage(text:String,ext:String,js:Boolean):String {
    val policy="default-src 'none'; img-src data:; style-src 'unsafe-inline'; font-src data:; script-src "+
        (if(js)"'unsafe-inline'" else "'none'")+"; form-action 'none'; base-uri 'none'; frame-src 'none'"
    val start="""<meta charset="utf-8"><meta http-equiv="Content-Security-Policy" content="$policy"><meta name="viewport" content="width=device-width,initial-scale=1"><style>body{font:16px system-ui;overflow-wrap:anywhere}svg{max-width:100%}pre{white-space:pre-wrap}</style>"""
    val content=when(ext){
        "js"->if(js)"<pre id='log'></pre><script>console.log=(...a)=>document.getElementById('log').textContent+=a.join(' ')+'\\n';\n$text\n</script>" else "<pre>"+htmlEscape(text)+"</pre>"
        "css"->"<style>$text</style><main><h1>CodePad</h1><p>Preview · پیش‌نمایش</p><button>OK</button></main>"
        "html","htm","svg"->text
        else ->"<pre>"+htmlEscape(text)+"</pre>"
    }
    val sandbox=if(js)"allow-scripts" else ""
    return """<!doctype html><meta charset="utf-8"><style>body,iframe{border:0;margin:0;width:100%;height:100vh;background:white}</style><iframe sandbox="$sandbox" referrerpolicy="no-referrer" srcdoc="${htmlEscape(start+content)}"></iframe>"""
}

@Composable fun PreviewPane(s:Session,mod:Modifier) {
    val d=s.active
    val ext=d.extension
    var source by remember(d.id){ mutableStateOf(d.field.text) }
    LaunchedEffect(d.field.text){delay(320);source=d.field.text}
    Surface(mod){
        Column {
            Row(Modifier.fillMaxWidth()){
                Text(tr("Preview","پیش‌نمایش"),Modifier.weight(1f).padding(10.dp),color=MaterialTheme.colorScheme.primary)
                if(ext in listOf("html","htm","svg","css","js") && s.gateway.canBrowse)
                    TextButton({s.modal="browser"}){Text(tr("Open","نمایش"))}
                TextButton({s.preview=false}){Text("×")}
            }
            if(source.length>200000)Text(tr("Preview limit reached","اندازهٔ پیش‌نمایش بیش از حد مجاز است"))
            else if(ext in listOf("html","htm","svg","css","js") && s.gateway.embeddedWeb) {
                s.gateway.Render(webPage(source,ext,false))
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)){
                when(ext){
                    "json" -> {
                        val tree=remember(source){runCatching{Json.parseToJsonElement(source)}.getOrNull()}
                        if(tree==null)Text(tr("Invalid JSON","ساختار JSON نامعتبر است")) else JsonNode("root",tree,0)
                    }
                    "md","markdown","wiki","wikitext" -> source.lineSequence().take(500).forEach { line->
                        val title=line.startsWith("#") || line.startsWith("==")
                        val str=line.trimStart('#','=').trimEnd('=').trimStart()
                        Text(if(line.startsWith("- "))"• "+line.drop(2) else str,
                            fontSize=if(title)20.sp else 14.sp,fontWeight=if(title)FontWeight.Bold else FontWeight.Normal,
                            color=if(title) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                    }
                    "html","htm","xml"->Text(remember(source){source.replace(Regex("(?i)<(br|/p|/div|/h[1-6])[^>]*>"),"\n").replace(Regex("<[^>]*>"),"")})
                    else ->Text(source,fontFamily=codeFont.current)
                }
            }
        }
    }
}

@Composable private fun JsonNode(label:String,node:JsonElement,depth:Int){
    var expanded by remember(label){mutableStateOf(depth==0)}
    val children=when(node){
        is JsonArray->node.take(100).mapIndexed{i,v->i.toString() to v}
        is JsonObject->node.entries.take(100).map{it.key to it.value}
        else ->null
    }
    if(children==null || depth>=12)Text("$label  "+node.toString().take(400),fontFamily=codeFont.current)
    else Column {
        Text((if(expanded)"▾ " else "▸ ")+label+"  (${children.size})",Modifier.clickable{expanded=!expanded}.padding(vertical=6.dp))
        if(expanded)Column(Modifier.padding(start=12.dp)){children.forEach{(n,v)->JsonNode(n,v,depth+1)}}
    }
}
