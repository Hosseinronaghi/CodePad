package com.codepad

import androidx.compose.runtime.*
import kotlinx.coroutines.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.ui.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*

@Composable fun Dialogs(s:Session,p:Prefs,wide:Boolean) {
    val g=s.gateway
    val d=s.editing
    val close={s.modal=""}
    var value by remember(s.modal){mutableStateOf("")}
    val closing=s.closing
    if(closing!=null) AlertDialog(onDismissRequest={s.closing=null},title={Text(closing.name)},
        text={Text(tr("Save before closing?","تغییرات قبل از بستن ذخیره شوند؟"))},
        confirmButton={TextButton({s.closing=null;s.save(closing){s.close(closing)}}){Text(tr("Save","ذخیره"))}},
        dismissButton={Row {
            TextButton({s.closing=null}){Text(tr("Cancel","لغو"))}
            TextButton({s.close(closing);s.closing=null}){Text(tr("Discard","دور انداختن"),color=MaterialTheme.colorScheme.error)}
        }})
    PortableDialog(s,p,close)
    ServiceDialog(s,close)
    AdvancedTools(s,close)
    ProjectDialog(s,close)
    LanguageDialogs(s,p,close)
    when(s.modal){
        "settings"->Settings(p,close)
        "commands"->Sheet(tr("Commands","فرمان‌ها"),close){
            OutlinedTextField(value,{value=it},placeholder={Text(tr("Search commands","جست‌وجوی فرمان"))},singleLine=true)
            val a=mutableListOf<Pair<String,()->Unit>>()
            fun cmd(en:String,fa:String,op:()->Unit){if(value.isBlank()||en.contains(value,true)||fa.contains(value))a.add((if(p.fa)fa else en) to op)}
            cmd("New file","فایل جدید"){s.create()}
            if(g.supportsOpen)cmd("Open file","باز کردن فایل"){g.open(s::accept)}
            cmd("New from template","جدید از الگو"){s.modal="templates"}
            if(g.supportsFolders)cmd("Recents and favorites","اخیر و برگزیده"){s.modal="recent"}
            if(s.folder!=null)cmd("Find in project","جست‌وجو در پروژه"){s.modal="projectSearch"}
            cmd("Backup and restore","پشتیبان‌گیری و بازیابی"){s.modal="backup"}
            cmd("Save As","ذخیره با نام دیگر"){s.save(copy=true)}
            cmd("Undo","واگرد"){d.undo()}
            cmd("Redo","بازانجام"){d.redo()}
            cmd("Find and replace","جست‌وجو و جایگزینی"){s.search=true;s.replace=true}
            cmd("Go to line","رفتن به خط"){s.modal="go"}
            cmd("Bookmarks","نشانک‌ها"){s.modal="marks"}
            cmd("Encoding and line endings","کدگذاری و پایان خط"){s.modal="encoding"}
            cmd("Local history","تاریخچهٔ فایل"){s.modal="history"}
            cmd("Outline","فهرست توابع و بخش‌ها"){s.modal="outline"}
            cmd("Bracket and JSON checks","بررسی پرانتزها و JSON"){s.modal="check"}
            cmd("Format preview","پیش‌نمایش قالب‌بندی"){s.modal="format"}
            cmd("Snippets","قطعه‌کدها"){s.modal="snippets"}
            cmd("Compare","مقایسه با فایل دیگر"){s.modal="diff"}
            cmd(if(d.macro.recording)"Stop recording" else "Record macro",if(d.macro.recording)"پایان ضبط" else "ضبط ماکرو"){d.macro.toggle()}
            if(!d.macro.recording && d.macro.available)cmd("Replay macro","اجرای ماکرو"){
                d.macro.play(d.field)?.let(d::edit) ?: run {s.notice="Out of range"}
            }
            cmd("Add cursor or selection","افزودن مکان‌نما یا انتخاب"){
                val r=d.field.selection
                if(d.ranges.none{it==r || r.min<it.max && it.min<r.max})d.ranges.add(r)
                s.notice="× "+d.ranges.size
            }
            if(d.ranges.isNotEmpty())cmd("Edit selected ranges","ویرایش انتخاب‌های متعدد"){s.modal="multi"}
            cmd("Edit all occurrences","ویرایش همهٔ موارد انتخابی"){s.modal="occurrences"}
            cmd("Move tab left","انتقال تب به چپ"){val n=s.docs.indexOf(d);if(n>0)s.docs.add(n-1,s.docs.removeAt(n))}
            cmd("Move tab right","انتقال تب به راست"){val n=s.docs.indexOf(d);if(n<s.docs.lastIndex)s.docs.add(n+1,s.docs.removeAt(n))}
            cmd("Fold code","جمع کردن کد"){s.modal="fold"}
            if(wide && s.docs.size>1) cmd("Split editor","ویرایش دو ستونه"){s.secondFocused=false;s.compare=if(s.compare==null)s.docs.firstOrNull{it!=d} else null}
            cmd("Focus mode","حالت تمرکز"){s.focus=true}
            cmd("Preview","پیش‌نمایش زنده"){s.secondFocused=false;s.preview=!s.preview}
            if(g.supportsExecution && (!g.javascriptOnly || d.extension in listOf("js","mjs")))cmd("Run locally","اجرای محلی"){s.modal="run"}
            if(g.cloud!=null)cmd("Cloud sync","همگام‌سازی ابری"){s.modal="cloud"}
            if(g.services){
                cmd("Git and Terminal","گیت و ترمینال"){s.modal="console"}
                cmd("Type checks","بررسی نوع و خطای کامپایل"){s.modal="inspect"}
                if(g.terminal!=null)cmd("Interactive shell","ترمینال تعاملی"){s.modal="terminal"}
                cmd("WebDAV / SFTP / FTP","WebDAV / SFTP / FTP"){s.modal="dav"}
                cmd("AI assistant","دستیار کدنویسی"){s.modal="model"}
            }
            if(g.supportsFolders)cmd("View releases","بررسی نسخه‌های منتشرشده"){g.updates()}
            cmd("Settings","تنظیمات"){s.modal="settings"}
            a.forEach{(label,op)-> TextButton({close();op()},Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f))}}
        }
        "go"->Sheet(tr("Go to","رفتن به خط"),close){
            OutlinedTextField(value,{value=it.filter(Char::isDigit)},singleLine=true)
            Button({val n=value.toIntOrNull();if(n!=null && n>0){d.goto(n-1);close()}}){Text(tr("Go","برو"))}
        }
        "marks"->Sheet(tr("Tap line numbers to bookmark","برای نشانک روی شمارهٔ خط بزنید"),close){
            d.bookmarks.sorted().forEach{n->TextButton({d.goto(n);close()}){Text((n+1).toString()+"  "+d.field.text.lineSequence().elementAtOrNull(n).orEmpty().take(50))}}
        }
        "encoding"->Sheet(tr("Save as","ذخیره با کدگذاری"),close){
            Row{listOf("LF","CRLF").forEach{e->TextButton({
                d.edit(TextFieldValue(d.field.text.replace("\r\n","\n").replace("\n",if(e=="CRLF")"\r\n" else "\n")));close()
            }){Text(e)}}}
            encodings.forEach{e->FilterChip(d.encoding==e,{d.encoding=e;close()},{Text(e)})}
        }
        "history"->Sheet(tr("Open a copy","باز کردن نسخهٔ قبلی در تب جدید"),close){
            val list=remember(d.fileToken){d.fileToken?.let(g::revisions).orEmpty()}
            if(list.isEmpty())Text(tr("No earlier copies","نسخهٔ قبلی موجود نیست"))
            list.forEach{v->TextButton({s.create("copy-"+d.name,v.text);close()}){Text(v.date)}}
        }
        "fold"->Sheet(tr("Fold preview","پیش‌نمایش کد"),close){
            var collapsed by remember { mutableStateOf(setOf<Int>()) }
            Row(Modifier.horizontalScroll(rememberScrollState())){
                detectFoldBlocks(d.field.text).take(100).forEach{block->val i=block.startLine
                    FilterChip(i in collapsed,{collapsed=if(i in collapsed)collapsed-i else collapsed+i},{Text((i+1).toString())})
                }
            }
            val block=detectFoldBlocks(d.field.text).firstOrNull{it.startLine in collapsed}
            if(block!=null)Button({
                d.fold=null
                d.goto(block.startLine)
                d.fold=foldMapper(d.field.text,block)
                close()
            }){Text(tr("Edit with first selected block folded","ویرایش با اولین بخش انتخاب‌شدهٔ بسته"))}
            Text(foldedPreview(d.field.text,collapsed),fontFamily=codeFont.current)
        }
        "browser"->Sheet(tr("Browser preview","پیش‌نمایش در مرورگر"),close){
            Text(tr("Only enable scripts for trusted documents.","اجرای اسکریپت فقط برای فایل مورداعتماد."))
            for(enabled in listOf(false,true)) TextButton({
                close()
                if(!g.openWeb(webPage(d.field.text,d.extension,enabled)))s.notice="Preview failed"
            }){Text(if(enabled)tr("Allow JavaScript once","اجازهٔ یک‌باره به جاوااسکریپت") else tr("Static","بدون اجرای کد"))}
        }
        "run"->Sheet(tr("Local execution","اجرای محلی"),close){
            if(g.javascriptOnly) Text(tr("JavaScript · isolated · 5 seconds","جاوااسکریپت · محیط جداگانه · ۵ ثانیه"))
            Text(tr("Run trusted code only. It has your user permissions.","فقط کد مورداعتماد را اجرا کنید. کد به فایل‌های حساب شما دسترسی دارد."))
            Button({close();s.output="…";s.modal="output";g.execute(d){s.output=it}}){Text(tr("Run","اجرا"))}
        }
        "output"->Sheet(tr("Output","خروجی"),close){Text(s.output,fontFamily=codeFont.current)}
    }
}

fun EditorDocument.goto(n:Int) {
    var offset=0
    var i=0
    while(i<n) {
        val next=field.text.indexOf('\n',offset)
        if(next<0)break
        offset=next+1;i++
    }
    edit(field.copy(selection=TextRange(offset)))
}

@Composable fun Explorer(s:Session,compact:Boolean){
    val g=s.gateway
    val folder=s.folder
    val scope=rememberCoroutineScope()
    var list by remember(folder){mutableStateOf(emptyList<FolderEntry>())}
    var loading by remember(folder){mutableStateOf(false)}
    LaunchedEffect(folder,s.refresh){
        if(folder!=null) {
            loading=true
            list=withContext(Dispatchers.Default){g.listFolder(folder)}
            loading=false
        }
    }
    var query by remember(folder){ mutableStateOf("") }
    var remove by remember {mutableStateOf<FolderEntry?>(null)}
    fun compress(path:String,extract:Boolean) {
        val root=folder ?: return
        if(loading)return
        scope.launch {
            loading=true
            try {
                val ok=withContext(Dispatchers.Default){g.archive(path,extract,root)}
                s.notice=if(ok)"ZIP ✓" else "ZIP · ⚠"
                s.refresh++
            } finally {loading=false}
        }
    }
    var confirm by remember {mutableStateOf(false)}
    var adding by remember {mutableStateOf(false)}
    var name by remember {mutableStateOf("")}
    Column(Modifier.fillMaxSize().padding(8.dp)){
        Row(verticalAlignment=Alignment.CenterVertically){
            TextButton({g.chooseFolder{if(it!=null){s.parents.clear();s.folder=it;s.refresh++}}},Modifier.weight(1f)){Text(tr("Open folder","انتخاب پوشه"))}
            TextButton({s.showFiles=false}){Text("×")}
        }
        if(folder!=null) {
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TextButton({s.modal="projectSearch"}){Text(tr("Find","یافتن"))}
                if(g.supportsArchive) TextButton({compress(folder,false)}){Text("ZIP")}
                TextButton({s.folder=s.parents.removeAt(s.parents.lastIndex)},enabled=s.parents.isNotEmpty()){Text("↑")}
                TextButton({adding=true}){Text(tr("+ Folder","+ پوشه"))}
                TextButton({s.refresh++}){Text("↻")}
            }
            OutlinedTextField(query,{query=it},placeholder={Text(tr("Filter","فیلتر"))},singleLine=true)
        } else {
            LazyColumn(Modifier.weight(1f)) {
                item {
                    FilledTonalButton({g.open{s.accept(it);if(compact)s.showFiles=false}},Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Add,null,Modifier.size(18.dp))
                        Text(tr("Open file","باز کردن فایل"))
                    }
                    HorizontalDivider(Modifier.padding(vertical=12.dp))
                    Text(tr("Workspace","فضای کار"),color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(s.docs,key={it.id}) { doc->
                    Surface(Modifier.fillMaxWidth().padding(vertical=2.dp),shape=MaterialTheme.shapes.small,
                        color=if(doc==s.editing)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface){
                        Row(Modifier.clickable{s.id=doc.id;s.secondFocused=false;if(compact)s.showFiles=false}.padding(9.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(doc.extension.uppercase().take(4),color=MaterialTheme.colorScheme.primary,fontFamily=codeFont.current,fontSize=11.sp)
                            Text("  "+doc.name,Modifier.weight(1f),fontFamily=codeFont.current,fontSize=12.sp,maxLines=1)
                        }
                    }
                }
                item {
                    HorizontalDivider(Modifier.padding(vertical=12.dp))
                    TextButton({s.modal="recent"}){Icon(Icons.Default.Star,null,Modifier.size(17.dp));Text("  "+tr("Recent & starred","اخیر و برگزیده"))}
                    TextButton({s.modal="templates"}){Icon(Icons.Default.Add,null,Modifier.size(17.dp));Text("  "+tr("Templates","الگوها"))}
                    TextButton({s.modal="history"}){Icon(Icons.Default.DateRange,null,Modifier.size(17.dp));Text("  "+tr("Local history","تاریخچهٔ فایل"))}
                    TextButton({s.modal="commands"}){Icon(Icons.Default.Search,null,Modifier.size(17.dp));Text("  "+tr("Commands","فرمان‌ها")+"   Ctrl P")}
                    TextButton({s.modal="settings"}){Icon(Icons.Default.Settings,null,Modifier.size(17.dp));Text("  "+tr("Settings","تنظیمات"))}
                }
            }
        }
        if(loading)LinearProgressIndicator()
        if(folder!=null) LazyColumn {
            items(list.filter { it.name.contains(query,true) }) { entry->
                Row(verticalAlignment=Alignment.CenterVertically){
                    TextButton({
                        if(entry.directory && folder!=null){s.parents.add(folder);s.folder=entry.path}
                        else {
                            scope.launch {
                            val file=withContext(Dispatchers.Default){g.readEntry(entry.path)}
                            if(file==null)s.notice=if(compact)"Open failed" else "Cannot read file"
                            else {s.accept(file);if(compact)s.showFiles=false}
                            }
                        }
                    },Modifier.weight(1f)){Text((if(entry.directory)"▸ " else "")+entry.name,Modifier.weight(1f),fontFamily=codeFont.current,maxLines=2)}
                    if(!entry.directory)TextButton({remove=entry;name=entry.name;confirm=false}){Text("⋮")}
                }
            }
        }
    }
    if(adding)Sheet(tr("New folder","پوشهٔ جدید"),{adding=false}){
        OutlinedTextField(name,{name=it})
        Button({if(folder!=null && g.createFolder(folder,name)){adding=false;name="";s.refresh++}else s.notice="Cannot create folder"}){Text(tr("Create","ساخت"))}
    }
    remove?.let { entry ->
        val opened=s.existing(entry.path)!=null
        val fail=tr("Operation failed. Check name, permissions and destination.","نام، دسترسی و مقصد را بررسی کنید.")
        fun finish(ok:Boolean) {
            if(ok)s.refresh++ else s.notice=fail
            remove=null;name=""
        }
        Sheet(entry.name,{remove=null;name=""}) {
            if(confirm){
                Text(tr("Permanently delete this file?","فایل برای همیشه حذف شود؟"))
                Button({finish(!opened && g.deleteEntry(entry.path))}){Text(tr("Confirm deletion","تأیید حذف"))}
            } else {
                if(opened)Text(tr("Close the tab before moving, renaming or deleting.","برای جابه‌جایی، تغییر نام یا حذف، ابتدا تب را ببندید."))
                OutlinedTextField(name,{name=it},singleLine=true)
                TextButton({finish(g.renameEntry(entry.path,name))},enabled=!opened && validLeaf(name) && name!=entry.name){Text(tr("Rename","تغییر نام"))}
                if(folder!=null)TextButton({finish(g.transfer(entry.path,folder,name,false))},enabled=validLeaf(name)&&name!=entry.name){Text(tr("Duplicate","ایجاد کپی"))}
                for(move in listOf(false,true))TextButton({
                    g.chooseFolder{dest->if(dest!=null)finish(g.transfer(entry.path,dest,name,move))}
                },enabled=validLeaf(name)&&(!move||!opened)){Text(if(move)tr("Move to…","انتقال به…")else tr("Copy to…","کپی در…"))}
                if(g.supportsArchive && entry.name.endsWith(".zip",true))TextButton({compress(entry.path,true);remove=null}){Text(tr("Extract ZIP","استخراج ZIP"))}
                TextButton({confirm=true},enabled=!opened){Text(tr("Delete","حذف"),color=MaterialTheme.colorScheme.error)}
            }
        }
    }
}
