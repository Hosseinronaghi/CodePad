package com.codepad

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier

@Composable fun LanguageDialogs(s:Session,p:Prefs,close:()->Unit){
    val d=s.editing
    val src=d.field.text
    val lang=language(d.extension)
    val empty=tr("No results","موردی پیدا نشد")
    when(s.modal){
        "outline","check"->Sheet(if(s.modal=="check")tr("Basic diagnostics","بررسی اولیه") else tr("Outline","فهرست"),close){
            val list=remember(src){if(s.modal=="check")analyse(src,lang).errors else outline(src)}
            if(list.isEmpty())Text(empty)
            list.forEach{m->TextButton({d.goto(m.row);close()}){Text("${m.row+1} · ${m.label}",Modifier.fillMaxWidth())}}
        }
        "snippets"->Sheet(tr("Snippets","قطعه‌کدها"),close){
            var custom by remember{mutableStateOf(p.get("snippet_$lang",""))}
            OutlinedTextField(custom,{custom=it.take(1000)},label={Text(tr("Personal snippet","قطعه‌کد شخصی"))})
            Button({p.set("snippet_$lang",custom);d.insert(custom);close()},enabled=custom.isNotEmpty()){Text(tr("Save and insert","ثبت و درج"))}
            (snippets[lang] ?: templates.values.toList()).forEach{v->TextButton({d.insert(v);close()}){Text(v,fontFamily=codeFont.current)}}
        }
        "multi"->Sheet(tr("Multiple selections","انتخاب‌های متعدد"),close){
            var replacement by remember{mutableStateOf("")}
            Text("× "+d.ranges.size)
            OutlinedTextField(replacement,{replacement=it},label={Text(tr("New text","متن جدید"))})
            Button({d.edit(replaceRanges(src,d.ranges.toList(),replacement));d.ranges.clear();close()}){Text(tr("Apply","اعمال"))}
            TextButton({d.ranges.clear();close()}){Text(tr("Clear selections","پاک کردن انتخاب‌ها"))}
        }
        "occurrences"->Sheet(tr("Replace exact matches","جایگزینی موارد یکسان"),close){
            val word=src.substring(d.field.selection.min,d.field.selection.max)
            var replacement by remember{mutableStateOf(word)}
            if(word.isBlank())Text(tr("Select text first","ابتدا متن را انتخاب کنید"))
            else{
                Text(countMatches(src,word).toString()+" × "+word.take(50))
                OutlinedTextField(replacement,{replacement=it})
                Button({d.replaceSelections(word,replacement);close()}){Text(tr("Apply","اعمال"))}
            }
        }
        "diff","format"->Sheet(tr("Changes","تغییرات"),close){
            var other by remember { mutableStateOf<EditorDocument?>(null) }
            val format=s.modal=="format"
            if(!format) {
                TextButton({other=null}){Text(tr("Last save","آخرین ذخیره"))}
                s.docs.filter{it!=d}.forEach { x->TextButton({other=x}){Text(x.name)} }
            }
            val target=remember(src,other){if(format)runCatching{formatCode(src,lang,p.get("indent","4").toInt())}.getOrNull() else other?.field?.text ?: d.savedText}
            if(target==null)Text(tr("Check syntax first","ابتدا ساختار را بررسی کنید"))
            else {
                if(format && target!=src)Button({d.edit(TextFieldValue(target));close()}){Text(tr("Apply","اعمال"))}
                Text(remember(target,src){compareLines(if(format)src else target,if(format)target else src)}.ifEmpty{empty},fontFamily=codeFont.current)
            }
        }
    }
}
