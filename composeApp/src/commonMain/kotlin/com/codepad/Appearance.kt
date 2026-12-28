package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*

val codeFont = compositionLocalOf<FontFamily> { FontFamily.Monospace }
val rtl = compositionLocalOf { false }
@Composable fun tr(en:String,fa:String) = if(rtl.current) fa else en
class Prefs(val g: FileGateway) {
    private val values = mutableStateMapOf<String,String>()
    fun get(k:String,initial:String) = values[k] ?: g.getPreference(k,initial)
    fun color(k:String,base:Color):Color {
        val hex=get(k,"")
        return if(hex.matches(Regex("[a-fA-F0-9]{6}"))) Color(0xff000000L+hex.toLong(16)) else base
    }
    fun set(k:String,v:String) { values[k]=v; g.setPreference(k,v) }
    fun flag(k:String,on:Boolean=true) = get(k,on.toString())=="true"
    var size: Int
        get()=get("font_size","14").toIntOrNull()?.coerceIn(10,30) ?: 14
        set(v) = set("font_size",v.coerceIn(10,30).toString())
    var fa: Boolean
        get()=get("language","fa")=="fa"
        set(v)=set("language",if(v)"fa" else "en")
}
fun palette(p:Prefs,system:Boolean): ColorScheme {
    val mode=p.get("theme","system")
    val light=mode=="light" || mode=="sepia" || mode=="system" && !system
    val bg=when(mode){
        "amoled" -> Color.Black
        "graphite" -> Color(0xff202124)
        "sepia" -> Color(0xfff5f0e6)
        "custom" -> Color(0xff000000L + (p.get("custom","182436").toLongOrNull(16) ?: 0x182436L))
        else -> if(light) Color(0xfff8fafc) else Color(0xff0d141e)
    }
    val darkPanel=when(mode){
        "graphite" -> Color(0xff2a2b2f)
        "amoled" -> Color(0xff080808)
        else -> Color(0xff131e2c)
    }
    return if(light) lightColorScheme(background=bg,primary=Color(0xff007254),surface=if(mode=="sepia")Color(0xffeee6d4) else Color.White,
        onSurface=Color(0xff172335),surfaceVariant=Color(0xffe6edf2),primaryContainer=Color(0xffd5f3e9),onPrimaryContainer=Color(0xff005d49))
    else darkColorScheme(background=bg,primary=Color(0xff5fe1ba),surface=darkPanel,
        onSurface=Color(0xffe0eaf5),onSurfaceVariant=Color(0xffafbed1),surfaceVariant=Color(0xff233040),
        primaryContainer=Color(0xff163d39),onPrimaryContainer=Color(0xff8affdb),outlineVariant=Color(0xff29384a))
}
@Composable fun Sheet(title:String, close:()->Unit, content:@Composable ColumnScope.()->Unit) {
    AlertDialog(onDismissRequest=close,title={Text(title,fontSize=18.sp)},text={
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(4.dp),content=content)
    },confirmButton={TextButton(onClick=close){ Text(tr("Close","بستن")) }})
}
@Composable fun Options(p:Prefs,title:String,key:String,initial:String,labels:List<Pair<String,String>>) {
    Text(title,color=MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        labels.forEach { (k,label) ->
            FilterChip(selected=p.get(key,initial)==k,onClick={p.set(key,k)},label={ Text(label) })
        }
    }
}
@Composable fun Settings(p:Prefs,close:()->Unit) {
    Sheet(tr("Settings","تنظیمات"),close) {
        Text("CodePad · "+edition,color=MaterialTheme.colorScheme.primary)
        Options(p,tr("Language","زبان"),"language","fa",listOf("fa" to "فارسی","en" to "English"))
        Options(p,tr("Appearance","ظاهر"),"theme","system",listOf(
            "system" to tr("System","سیستم"),"dark" to "Midnight","light" to tr("Light","روشن"),
            "graphite" to "Graphite","amoled" to "AMOLED","sepia" to "Sepia","custom" to tr("Custom","سفارشی")))
        if(p.get("theme","system")=="custom"){
            var hex by remember { mutableStateOf(p.get("custom","182436")) }
            OutlinedTextField(hex,{ v->hex=v.take(6); if(hex.matches(Regex("[0-9a-fA-F]{6}")))p.set("custom",hex)},label={Text(tr("Dark canvas RGB","رنگ زمینهٔ تیره RGB"))})
        }
        if(p.get("theme","system")=="custom"){
            for((k,label) in listOf("ink" to tr("Text","متن"),"cursor" to tr("Caret","نشانگر"),"keyword" to tr("Keywords","واژه‌های کلیدی"),"numberColor" to tr("Numbers","اعداد"))){
                var value by remember(k){mutableStateOf(p.get(k,""))}
                OutlinedTextField(value,{v->value=v.take(6);if(value.isEmpty()||value.matches(Regex("[a-fA-F0-9]{6}")))p.set(k,value)},label={Text(label+" RGB")},singleLine=true)
            }
        }
        Text(tr("Code size","اندازهٔ کد")+"  "+p.size)
        Slider(p.size.toFloat(),{p.size=it.toInt()},valueRange=10f..30f,steps=19)
        Options(p,tr("Recovery interval (seconds)","فاصلهٔ ثبت پیش‌نویس به ثانیه"),"interval","1",listOf("1","3","5","15","30").map { it to it })
        Options(p,tr("Indent","تورفتگی"),"indent","4",listOf("2","4","8").map {it to it})
        for((k,label) in listOf("line_numbers" to tr("Line numbers","شمارهٔ خط"),"word_wrap" to tr("Wrap lines","شکستن خطوط"),
            "write_through" to tr("Save changes to original files after idle","ذخیرهٔ خودکار روی فایل اصلی پس از مکث"),"auto_brackets" to tr("Close brackets","بستن خودکار پرانتز"),"auto_indent" to tr("Auto indent","تورفتگی خودکار"),
            "completion" to tr("Suggestions","پیشنهاد واژه"),"symbols" to tr("Extra keys","کلیدهای کدنویسی"),"map" to tr("Minimap","نمای کوچک کد"))){
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                Text(label,Modifier.weight(1f));Switch(p.flag(k,k!="map" && k!="write_through"),{p.set(k,it.toString())})
            }
        }
        Options(p,tr("Default encoding","کدگذاری پیش‌فرض"),"default_encoding","UTF-8",encodings.filterNot { it.endsWith("-BOM") }.map {it to it})
        Text(tr("Extra keys, separated by spaces","کلیدهای دلخواه با فاصله"))
        OutlinedTextField(p.get("keys","Tab {} () [] ; = / $ #"),{p.set("keys",it.take(100))})
    }
}
