package com.codepad

import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import kotlinx.serialization.json.*

internal val wordsByLanguage = mapOf(
    "lua" to "local function end if then else elseif for do while until return true false nil require pairs ipairs repeat not and or in mw frame args",
    "sql" to "select update insert into values delete from where as join inner left right group order by limit having asc desc distinct table create primary key null union all and or",
    "wiki" to "ref references nowiki includeonly noinclude یادکرد وب پانویس منبع الگو پیوند رده پرونده",
    "py" to "def class return lambda for in if else elif try except with as import from True False None pass yield raise finally and not or print async await",
    "rs" to "let fn use mut const pub crate mod impl trait match struct enum if else for while return loop in self where unsafe move async await",
    "go" to "package import func type struct interface var const defer go select switch case map range for if return else chan",
    "json" to "true false null",
    "css" to "display grid flex color background padding margin font border width height gap root",
    "kt" to "fun val var object class data enum if when return suspend private override public open interface package import by try catch null is as in true false else for while",
    "js" to "const let var function class export import from default if for in of else try catch async await new this while switch case return true false null throw",
    "php" to "echo include require require_once function public private class static return foreach as if else while try catch namespace use implements extends new true false null",
    "java" to "class public private static void int long boolean double float char if else try catch extends implements return package import new interface final for while true false null this throws"
).mapValues { it.value.split(' ').toSet() }
fun language(ext:String)=when(ext){
    "wikitext","mediawiki"->"wiki"
    "ts","tsx","jsx"->"js"
    "kts"->"kt"
    else -> ext
}
val snippets=mapOf("wiki" to listOf("{{پانویس}}","<ref>{{یادکرد وب |عنوان= |نشانی= }}</ref>","[[رده:]]","[[پیوند|عنوان]]","== عنوان =="),
    "lua" to listOf("function p.main(frame)\n    return frame.args[1]\nend","local p = {}\n\nreturn p"),
    "html" to listOf("<div></div>","<a href=\"\"></a>","<img src=\"\" alt=\"\">"),
    "py" to listOf("def main():\n    pass","if __name__ == \"__main__\":\n    main()"),
    "php" to listOf("<?php\n\n?>","foreach (\$items as \$item) {\n\n}"),
    "js" to listOf("console.log();","function main() {\n\n}","const value = async () => {\n\n};"))
data class Mark(val row:Int,val label:String)
fun outline(src:String):List<Mark>{
    val rule=Regex("""^\s*(?:(?:public|private|internal|async|suspend|export|static|local|open|override)\s+)*(?:(?:fun|function|def|class|interface|enum|trait|struct|fn|func|object|void|module|namespace)\s+[\w.]+|#{1,6}\s+.+|={2,6}.+={2,6})""")
    return src.lineSequence().mapIndexedNotNull{i,l->if(rule.containsMatchIn(l))Mark(i,l.trim().take(100)) else null}.take(400).toList()
}

data class Analysis(val pairs:Map<Int,Int>,val errors:List<Mark>)
fun analyse(text:String,ext:String):Analysis{
    val stack=ArrayDeque<Pair<Int,Int>>()
    val pairs=mutableMapOf<Int,Int>()
    val errors=mutableListOf<Mark>()
    var quote=' '
    var escaped=false
    var line=0
    var comment=false
    var block=false
    val lang=language(ext)
    val opener="([{"
    val closer=")]}"
    var i=0
    while(i<text.length && errors.size<80){
        val at=i++
        val c=text[at]
        val next=text.getOrNull(i)
        if(c=='\n'){line++;comment=false;continue}
        if(comment)continue
        if(block){if(c=='*' && next=='/'){block=false;i++};continue}
        if(quote!=' '){
            if(escaped)escaped=false else if(c=='\\')escaped=true else if(c==quote)quote=' '
            continue
        }
        if(lang!="wiki"){
            if((c=='#' && lang in listOf("py","sh","php","yaml","yml")) ||
                (c=='-' && next=='-' && lang in listOf("lua","sql")) ||
                (c=='/'&& next=='/' && lang !in listOf("py","lua","sql"))){comment=true;continue}
            if(c=='/'&& next=='*'){block=true;i++;continue}
            if(c=='"' || c=='\'' || c.code==96){quote=c;continue}
        }
        if(c in opener)stack.addLast(at to line)
        if(c in closer){
            val last=stack.lastOrNull()
            if(last==null || text[last.first]!=opener[closer.indexOf(c)])errors+=Mark(line,"? $c")
            else {stack.removeLast();pairs[last.first]=at;pairs[at]=last.first}
        }
    }
    for((pos,n) in stack.takeLast(80))errors+=Mark(n,"${text[pos]} → ${closer[opener.indexOf(text[pos])]}")
    if(lang=="json")runCatching{Json.parseToJsonElement(text)}.onFailure{ errors+=Mark(0,it.message.orEmpty().take(180)) }
    return Analysis(pairs,errors)
}

fun formatCode(text:String,ext:String,size:Int):String {
    val eol=if("\r\n" in text)"\r\n" else "\n"
    if(ext=="json"){
        val result=Json{ prettyPrint=true }.encodeToString(JsonElement.serializer(),Json.parseToJsonElement(text))
        return result.replace("\n",eol)
    }
    if(ext !in listOf("java","js","ts","kt","cpp","c","css","php","cs","rs","go","dart"))return text
    val analysis=analyse(text,ext)
    require(analysis.errors.isEmpty())
    var level=0
    var start=0
    return text.split('\n').joinToString("\n"){line->
        val left=line.trimStart(' ','\t')
        val before=level
        line.forEachIndexed{i,c->if(start+i in analysis.pairs)when(c){'{'->level++;'}'->level--}}
        start+=line.length+1
        if(left.isBlank()) left else " ".repeat((before-(if(left.startsWith("}"))1 else 0)).coerceIn(0,40)*size)+left
    }
}

// Bounded longest common subsequence with a linear fallback for large comparisons.
fun compareLines(before:String,after:String):String {
    val a=before.lines()
    val b=after.lines()
    val cols=b.size+1
    val matrix=if((a.size+1L)*cols<=1_000_000)IntArray((a.size+1)*cols) else null
    if(matrix!=null)for(i in a.indices.reversed())for(j in b.indices.reversed()){
        val k=i*cols+j
        matrix[k]=if(a[i]==b[j])1+matrix[k+cols+1] else maxOf(matrix[k+1],matrix[k+cols])
    }
    return buildString {
        var i=0;var j=0
        while(i<a.size || j<b.size){
            if(i<a.size && j<b.size && a[i]==b[j]) {i++;j++;continue}
            if(length>100000){append("…");break}
            val k=i*cols+j
            if(j==b.size || i<a.size && (matrix==null && i<=j || matrix!=null && matrix[k+cols]>=matrix[k+1])){
                appendLine("- ${i+1}  ${a[i++].take(2000)}")
            }else appendLine("+ ${j+1}  ${b[j++].take(2000)}")
        }
    }
}

fun EditorDocument.replaceSelections(find:String,replacement:String){
    if(find.isEmpty())return
    val text=field.text.replace(find,replacement)
    edit(TextFieldValue(text,TextRange(field.selection.start.coerceAtMost(text.length))))
}
