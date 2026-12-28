package com.codepad

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.TextFieldValue
import kotlinx.serialization.json.*

private val prefKeys=listOf("theme","language","custom","default_encoding","auto_indent","auto_brackets","font_size","indent","keys",
    "map","completion","line_numbers","symbols","word_wrap","interval","ink","cursor","keyword","numberColor")
fun Session.portable()=buildJsonObject{
    put("format","CodePad/1")
    putJsonArray("tabs"){
        docs.forEach { doc->
            addJsonObject {
                put("name",doc.name);put("text",doc.field.text);put("encoding",doc.encoding)
                put("cursor",doc.field.selection.start)
            }
        }
    }
    putJsonObject("preferences"){
        prefKeys.forEach { k->gateway.getPreference(k,"").takeIf{it.isNotBlank()}?.let{put(k,it)} }
    }
}.toString()

data class Backup(val tabs:List<DraftSnapshot>,val preferences:Map<String,String>)
fun parsePortable(raw:String):Backup{
    val j=Json.parseToJsonElement(raw).jsonObject
    require(j["format"]?.jsonPrimitive?.content=="CodePad/1")
    val tabs=j.getValue("tabs").jsonArray
    require(tabs.size in 1..100)
    val prefs=j.getValue("preferences").jsonObject.mapValues {it.value.jsonPrimitive.content}
    require(prefs.all{(k,v)->k in prefKeys && v.length<150 && when(k){
        "indent"->v in setOf("2","4","8")
        "interval"->v in setOf("1","3","5","15","30")
        "font_size"->(v.toIntOrNull() ?: 0) in 10..30
        "custom","ink","cursor","keyword","numberColor"->v.matches(Regex("[a-fA-F0-9]{6}"))
        "default_encoding"->v in encodings
        else ->true
    }})
    return Backup(tabs.mapIndexed{i,t->
        val entry=t.jsonObject
        val name=entry.getValue("name").jsonPrimitive.content
        require(validLeaf(name))
        val txt=entry.getValue("text").jsonPrimitive.content
        val charset=entry.getValue("encoding").jsonPrimitive.content
        require(charset in encodings && isSupportedText(txt))
        DraftSnapshot(i.toLong(),name,txt,null,charset,entry["cursor"]?.jsonPrimitive?.intOrNull ?: 0)
    },prefs)
}

@Composable fun PortableDialog(s:Session,p:Prefs,close:()->Unit){
    if(s.modal!="backup")return
    val error=tr("Invalid or oversized backup","پشتیبان نامعتبر یا بیش از حد بزرگ")
    val ok=tr("Backup exported","پشتیبان ذخیره شد")
    val g=s.gateway
    var pending by remember{mutableStateOf<Backup?>(null)}
    Sheet(tr("Transfer workspace","انتقال فضای کار"),close){
        Text(tr("The backup contains plain text from all tabs and editor preferences. Choose a private destination. Imported tabs open as detached copies.",
            "متن تمام تب‌ها و تنظیمات بدون رمزگذاری ذخیره می‌شوند. مقصد خصوصی انتخاب کنید. تب‌های واردشده به فایل اصلی متصل نیستند."))
        Button({
            val raw=s.portable()
            close()
            if(raw.encodeToByteArray().size>8*1024*1024 || s.docs.size>100)s.notice=error
            else g.saveAs(EditorDocument(0,"CodePad-backup.json",raw)){if(it!=null)s.notice=ok}
        }){Text(tr("Export JSON","خروجی JSON"))}
        if(g.supportsOpen)TextButton({
            g.open{file->
                if(file!=null)runCatching{parsePortable(file.text)}.onSuccess{pending=it}.onFailure{close();s.notice=error}
            }
        }){Text(tr("Select backup","انتخاب پشتیبان"))}
        pending?.let{backup->
            Text(tr("Import tabs and settings?","تب‌ها و تنظیمات وارد شوند؟")+" ("+backup.tabs.size+")")
            Button({
                backup.preferences.forEach{(k,v)->p.set(k,v)}
                backup.tabs.forEach{
                    s.create(it.name,it.text)
                    s.active.encoding=it.encoding
                    s.active.edit(TextFieldValue(it.text,androidx.compose.ui.text.TextRange(it.cursor.coerceIn(0,it.text.length))))
                }
                s.flush()
                close()
            }){Text(tr("Import copies","ورود نسخه‌های جداگانه"))}
        }
    }
}
