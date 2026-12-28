package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

data class Location(val path:String,val name:String,val line:Int,val sample:String)
fun validLeaf(name:String) = name.isNotBlank() && name.length<=180 && name!="." && name!=".." &&
    name.none{it in "/\\:" || it.code<32} && name==name.trim() && !name.endsWith('.')

fun FileGateway.rememberPath(key:String,path:String,remove:Boolean=false) {
    val old=getPreference(key,"").lines().filter{it.isNotBlank() && it!=path}
    if('\n' !in path && '\r' !in path) setPreference(key,(if(remove)old else listOf(path)+old).take(16).joinToString("\n").take(8000).let{
        if(it.length==8000) it.substringBeforeLast('\n',"") else it
    })
}
suspend fun searchProject(g:FileGateway,root:String,term:String):Pair<List<Location>,Boolean> = withContext(Dispatchers.Default) {
    val todo=ArrayDeque<String>()
    todo.add(root)
    val seen=mutableSetOf<String>()
    val found=mutableListOf<Location>()
    var count=0
    var limited=false
    loop@while(todo.isNotEmpty()){
        val dir=todo.removeFirst()
        if(!seen.add(dir))continue
        for(entry in g.listFolder(dir)){
            ensureActive()
            if(++count>2000 || found.size>=200){limited=true;break@loop}
            if(entry.directory){
                if(entry.name !in listOf(".git","build",".gradle","node_modules"))todo.addLast(entry.path)
            } else {
                val file=g.readEntry(entry.path) ?: continue
                file.text.lineSequence().forEachIndexed{i,line->
                    if(found.size<200 && line.contains(term,true))found.add(Location(entry.path,file.name,i,line.trim().take(100)))
                }
            }
        }
    }
    found to (limited || found.size>=200)
}

val templates=mapOf("index.html" to """<!doctype html>
<html lang="fa" dir="rtl">
<head><meta charset="UTF-8"><title>CodePad</title></head>
<body>
  <h1>سلام</h1>
</body>
</html>
""","main.py" to "print('سلام')\n","index.php" to "<?php\necho 'سلام';\n",
    "Main.java" to "public class Main {\n    public static void main(String[] args) {\n        System.out.println(\"Hello\");\n    }\n}\n",
    "main.lua" to "local p = {}\nfunction p.main(frame)\n    return frame.args[1]\nend\nreturn p\n",
    "article.wiki" to "== زندگی ==\n\n== منابع ==\n{{پانویس}}\n","README.md" to "# CodePad\n\n","data.json" to "{\n  \"title\": \"CodePad\"\n}\n")

@Composable fun ProjectDialog(s:Session,close:()->Unit){
    val g=s.gateway
    val root=s.folder
    val fail=tr("Could not complete the operation","عملیات انجام نشد")
    when(s.modal){
        "templates" -> Sheet(tr("New from template","فایل از روی الگو"),close){
            templates.forEach{(n,v)->TextButton({s.create(n,v);close()}){Text(n)}}
        }
        "recent" -> Sheet(tr("Recents and favorites","اخیر و برگزیده"),close){
            var rev by remember{mutableIntStateOf(0)}
            val path=s.active.fileToken
            val stars=remember(rev){g.getPreference("favorites","").lines()}
            if(path!=null)TextButton({
                g.rememberPath("favorites",path,path in stars);rev++
            }){Text(if(path in stars)tr("Unstar","حذف از برگزیده") else tr("Star file","افزودن به برگزیده"))}
            (stars+g.getPreference("recent","").lines()).filter{it.isNotBlank()}.distinct().forEach{token->
                TextButton({
                    val f=g.readEntry(token)
                    if(f!=null){s.accept(f);close()}else {close();s.notice=fail}
                }){Text((if(token in stars)"★ " else "")+(g.displayName(token) ?: token.substringAfterLast('/')))}
            }
        }
        "projectSearch" -> if(root!=null) Sheet(tr("Find in project","جست‌وجو در پروژه"),close){
            var term by remember { mutableStateOf("") }
            var result by remember { mutableStateOf<Pair<List<Location>,Boolean>?>(null) }
            var busy by remember{mutableStateOf(false)}
            val scope=rememberCoroutineScope()
            OutlinedTextField(term,{term=it},singleLine=true)
            Button({scope.launch{
                busy=true
                try {result=searchProject(g,root,term)}finally{busy=false}
            }},enabled=!busy&&term.isNotBlank()){Text(tr("Search","جست‌وجو"))}
            if(busy)LinearProgressIndicator()
            result?.let{ (list,limited)->
                Text(list.size.toString()+if(limited)tr(" · partial"," · محدود") else "")
                list.forEach{hit->TextButton({
                    val file=g.readEntry(hit.path)
                    if(file!=null){s.accept(file);s.active.goto(hit.line);s.showFiles=false}
                    else s.notice=fail
                    close()
                }){Text(hit.name+" · "+(hit.line+1)+"\n"+hit.sample,Modifier.fillMaxWidth())}}
            }
        }
    }
}
