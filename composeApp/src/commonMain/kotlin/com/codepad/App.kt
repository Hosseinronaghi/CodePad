package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import com.codepad.assets.*
import org.jetbrains.compose.resources.Font
import kotlinx.coroutines.delay

@Composable fun Tool(image:ImageVector, name:String, action:()->Unit) {
    IconButton(onClick=action) { Icon(image,name,modifier=Modifier.size(21.dp)) }
}
@Composable fun CodePadApp(gateway:FileGateway) {
    val s=remember(gateway){Session(gateway)}
    val p=remember(gateway){Prefs(gateway)}
    ObserveSession(s,(p.get("interval","1").toLongOrNull() ?: 1)*1000,p.flag("write_through",false))
    val d=s.editing
    val family=FontFamily(Font(Res.font.vazirmatn))
    val font=FontFamily(Font(Res.font.jetbrainsmono))
    val scheme=palette(p,isSystemInDarkTheme())
    MaterialTheme(colorScheme=scheme,typography=Typography(bodyLarge=TextStyle(fontFamily=family,fontSize=15.sp),
        bodyMedium=TextStyle(fontFamily=family,fontSize=14.sp),labelLarge=TextStyle(fontFamily=family,fontSize=14.sp),
        titleLarge=TextStyle(fontFamily=family,fontSize=20.sp))) {
        CompositionLocalProvider(rtl provides p.fa, codeFont provides font,
            LocalLayoutDirection provides if(p.fa) LayoutDirection.Rtl else LayoutDirection.Ltr) {
            BoxWithConstraints(Modifier.fillMaxSize().background(scheme.background).safeDrawingPadding().imePadding()
                .onPreviewKeyEvent { ev->
                    if(ev.type!=KeyEventType.KeyDown) false
                    else if(ev.key==Key.Escape){s.focus=false;s.search=false;s.showFiles=false;true}
                    else if(!ev.isCtrlPressed && !ev.isMetaPressed) false else {
                        when(ev.key) {
                            Key.S -> s.save(copy=ev.isShiftPressed)
                            Key.O -> if(gateway.supportsOpen) gateway.open(s::accept)
                            Key.N -> s.create()
                            Key.W -> s.requestClose(d)
                            Key.B -> s.showFiles=!s.showFiles
                            Key.F -> { s.search=true; s.replace=false }
                            Key.H -> { s.search=true; s.replace=true }
                            Key.P -> s.modal="commands"
                            Key.G -> s.modal="go"
                            Key.Z -> if(ev.isShiftPressed) d.redo() else d.undo()
                            Key.Y -> d.redo()
                            else -> return@onPreviewKeyEvent false
                        }
                        true
                    }
                }) {
                val wide=maxWidth>=760.dp
                gateway.OnBack((s.showFiles && !wide) || s.focus || s.search || s.preview){
                    when {
                        s.showFiles && !wide -> s.showFiles=false
                        s.search -> s.search=false
                        s.focus -> s.focus=false
                        else -> s.preview=false
                    }
                }
                var panel by remember{mutableFloatStateOf(232f)}
                val density=LocalDensity.current.density
                LaunchedEffect(wide) { s.secondFocused=false; s.showFiles=wide && gateway.supportsFolders }
                Column(Modifier.fillMaxSize()){
                    if(!s.focus) {
                        Row(Modifier.fillMaxWidth().background(scheme.surface).height(50.dp),verticalAlignment=Alignment.CenterVertically) {
                            if(gateway.supportsFolders) Tool(Icons.Default.Menu,tr("Project","پروژه")){s.showFiles=!s.showFiles}
                            Text("CodePad",color=scheme.primary,fontSize=18.sp,maxLines=1,modifier=Modifier.weight(1f).padding(horizontal=4.dp))
                            if(wide) {
                                TextButton({s.create()}){Text(tr("New","جدید"))}
                                if(gateway.supportsOpen) TextButton({gateway.open(s::accept)}){Text(tr("Open","باز کردن"))}
                                TextButton({d.undo()},enabled=d.canUndo){Text(tr("Undo","واگرد"))}
                                TextButton({d.redo()},enabled=d.canRedo){Text(tr("Redo","بازانجام"))}
                                Tool(Icons.Default.Settings,tr("Settings","تنظیمات")){s.modal="settings"}
                            }
                            Tool(Icons.Default.Search,tr("Find","جست‌وجو")){s.search=!s.search}
                            Button({s.save()},enabled=!s.busy,shape=MaterialTheme.shapes.small,contentPadding=PaddingValues(horizontal=12.dp,vertical=2.dp)){Text(tr("Save","ذخیره"))}
                            Tool(Icons.Default.MoreVert,tr("Commands","فرمان‌ها")){s.modal="commands"}
                        }
                        HorizontalDivider()
                    }
                    Row(Modifier.weight(1f)) {
                        if(wide && s.showFiles && !s.focus) {
                            Box(Modifier.width(panel.dp).fillMaxHeight().background(scheme.surface)){Explorer(s,false)}
                            Box(Modifier.width(7.dp).fillMaxHeight().pointerInput(density,p.fa){
                                detectHorizontalDragGestures { _,dx->panel=(panel+(if(p.fa)-dx else dx)/density).coerceIn(176f,330f) }
                            }){VerticalDivider()}
                        }
                        Column(Modifier.weight(1f)) {
                            if(!s.focus) Tabs(s)
                            if(s.search) SearchBar(s,d)
                            if(s.preview && !wide)PreviewPane(s,Modifier.fillMaxWidth().weight(.75f))
                            Row(Modifier.weight(1f)) {
                                key(s.active.id){EditorPane(s.active,p,Modifier.weight(1f)){s.secondFocused=false}}
                                val other=s.compare
                                if(s.preview && wide)PreviewPane(s,Modifier.weight(1f).fillMaxHeight()) else if(wide && other!=null && other!=s.active){
                                    VerticalDivider()
                                    key("second",other.id){EditorPane(other,p,Modifier.weight(1f)){s.secondFocused=true}}
                                }
                            }
                            if(!wide && p.flag("symbols") && !s.focus) ExtraKeys(d,p)
                        }
                    }
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        val pos=remember(d.field.text,d.field.selection){cursorLocation(d.field.text,d.field.selection.start)}
                        Row(Modifier.fillMaxWidth().background(scheme.surface).height(34.dp).padding(horizontal=10.dp),verticalAlignment=Alignment.CenterVertically){
                            Text("Ln ${pos.first}  Col ${pos.second}",Modifier.clickable{s.modal="go"},fontFamily=font,fontSize=11.sp,color=scheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(if(d.macro.recording && !s.focus)"● REC" else if(s.focus) tr("Exit focus","خروج از تمرکز") else if(d.isDirty) tr("Edited","ویرایش‌شده") else d.extension.uppercase(),
                                Modifier.weight(1f).clickable{s.focus=!s.focus},maxLines=1,color=scheme.onSurfaceVariant,fontSize=12.sp)
                            Text(d.encoding+" · "+if("\r\n" in d.field.text)"CRLF" else "LF",Modifier.clickable{s.modal="encoding"},color=scheme.primary,fontSize=11.sp)
                        }
                    }
                }
                if(!wide && s.showFiles && !s.focus) {
                    Box(Modifier.fillMaxSize().background(Color.Black.copy(.5f)).clickable{s.showFiles=false})
                    Surface(Modifier.fillMaxHeight().fillMaxWidth(.88f)){Explorer(s,true)}
                }
                if(s.notice.isNotEmpty()){
                    LaunchedEffect(s.notice){delay(4200);s.notice=""}
                    Surface(Modifier.align(Alignment.BottomCenter).padding(12.dp).clickable{s.notice=""},shape=MaterialTheme.shapes.medium,color=scheme.inverseSurface){
                        Text(when(s.notice){
                            "Saved"->tr("Saved","ذخیره شد")
                            "Changed externally"->tr("File changed. Use Save As.","فایل تغییر کرده است. با نام دیگر ذخیره کنید.")
                            "Save cancelled or failed"->tr("Not saved","ذخیره نشد")
                            "Recovery failed"->tr("Recovery write failed","ثبت پیش‌نویس ناموفق بود")
                            else->s.notice
                        },Modifier.padding(12.dp),color=scheme.inverseOnSurface)
                    }
                }
                Dialogs(s,p,wide)
            }
        }
    }
}

@Composable fun Tabs(s:Session) {
    val list=rememberLazyListState()
    val scheme=MaterialTheme.colorScheme
    LaunchedEffect(s.id){list.scrollToItem(s.docs.indexOf(s.active).coerceAtLeast(0))}
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        LazyRow(Modifier.fillMaxWidth().height(43.dp).background(scheme.surface),state=list) {
            items(s.docs,key={it.id}) { d ->
                val selected=s.id==d.id
                Column(Modifier.width(IntrinsicSize.Max).pointerInput(d.id){
                    var dy=0f
                    detectVerticalDragGestures(onDragStart={dy=0f},onDragEnd={if(dy < -28.dp.toPx())s.requestClose(d)}){_,delta->dy+=delta}
                }.background(if(selected) scheme.background else scheme.surface)) {
                    Box(Modifier.height(2.dp).fillMaxWidth().background(if(selected)scheme.primary else Color.Transparent))
                    Row(Modifier.clickable{s.secondFocused=false;s.id=d.id}.padding(start=12.dp),verticalAlignment=Alignment.CenterVertically){
                        if(d.isDirty) Text("● ",color=scheme.primary,fontSize=10.sp)
                        Text(d.name,Modifier.widthIn(max=190.dp),color=if(selected)scheme.onSurface else scheme.onSurfaceVariant,
                            maxLines=1,fontFamily=codeFont.current,fontSize=12.sp,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        Tool(Icons.Default.Close,tr("Close","بستن")+" "+d.name){s.requestClose(d)}
                    }
                }
            }
        }
    }
}

@Composable fun SearchBar(s:Session,d:EditorDocument) {
    var q by remember { mutableStateOf("") }
    var replacement by remember { mutableStateOf("") }
    var regex by remember { mutableStateOf(false) }
    var ignore by remember { mutableStateOf(true) }
    val result=remember(q,regex,ignore,d.field.text){findMatches(d.field.text,q,regex,ignore)}
    fun step(reverse:Boolean){
        val selection=d.field.selection
        val h=if(reverse) result.hits.lastOrNull{ it.start<selection.min } ?: result.hits.lastOrNull()
            else nextHit(result.hits,selection.max)
        if(h!=null)d.edit(d.field.copy(selection=TextRange(h.start,h.end)))
    }
    Column(Modifier.background(MaterialTheme.colorScheme.surface).heightIn(max=226.dp).verticalScroll(rememberScrollState())){
        Row(verticalAlignment=Alignment.CenterVertically){
            OutlinedTextField(q,{q=it},Modifier.weight(1f),placeholder={Text(tr("Find","یافتن"))},singleLine=true,isError=result.error!=null)
            Text(result.hits.size.toString())
            Tool(Icons.Default.KeyboardArrowUp,tr("Previous","قبلی")){step(true)}
            Tool(Icons.Default.KeyboardArrowDown,tr("Next","بعدی")){step(false)}
            Tool(Icons.Default.Close,tr("Close","بستن")){s.search=false}
        }
        Row(Modifier.horizontalScroll(rememberScrollState())){
            FilterChip(regex,{regex=!regex},{Text(".* Regex")})
            FilterChip(!ignore,{ignore=!ignore},{Text("Aa")})
            TextButton({s.replace=!s.replace}){Text(tr("Replace","جایگزینی"))}
        }
        if(s.replace) Row {
            OutlinedTextField(replacement,{replacement=it},Modifier.weight(1f),singleLine=true)
            TextButton({
                val r=replaceMatches(d.field.text,q,replacement,regex,ignore)
                if(r.error==null) d.edit(TextFieldValue(r.text))
                s.notice=r.error ?: r.count.toString()
            }){Text(tr("Replace all","جایگزینی همه"))}
        }
    }
}
