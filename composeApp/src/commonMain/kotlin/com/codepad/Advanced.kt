package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

interface ShellSession {
    val running:Boolean
    fun start(dir:String?)
    fun output():String
    fun send(line:String)
    fun stop()
}
interface CloudClient {
    val providers:Boolean
    fun connect(url:String,user:String,password:String,create:String?):String
    fun sync(local:String):String
    fun disconnect()
    fun accounts():List<String>
    fun add(provider:String):String
    fun upload(account:String,text:String):String
    fun backups(account:String):List<String>
    fun read(account:String,name:String):String
}
fun syncDecision(base:String,local:String,remote:String):String=when{
    local==remote || base==remote -> local
    base==local -> remote
    else -> error("Conflict")
}

@Composable fun AdvancedTools(s:Session,close:()->Unit){
    val g=s.gateway
    val current=s.editing
    val scope=rememberCoroutineScope()
    val shell=g.terminal
    if(s.modal=="terminal" && shell!=null) {
        var line by remember {mutableStateOf("")}
        var active by remember {mutableStateOf(shell.running)}
        var transcript by remember {mutableStateOf(shell.output())}
        val failed=tr("Command failed","دستور اجرا نشد")
        val scroll=rememberScrollState()
        LaunchedEffect(shell){
            while(isActive){active=shell.running;transcript=shell.output();delay(300)}
        }
        LaunchedEffect(transcript){scroll.scrollTo(scroll.maxValue)}
        Sheet(tr("Interactive shell","ترمینال تعاملی"),close){
            Text(tr("Trusted commands only. Runs until stopped or the app exits. Do not enter passwords.",
                "دستورات با دسترسی شما تا توقف یا خروج از برنامه اجرا می‌شوند. رمز عبور وارد نکنید."))
            Text(s.folder ?: "~",fontFamily=codeFont.current)
            SelectionContainer{Text(transcript,Modifier.heightIn(max=200.dp).verticalScroll(scroll),fontFamily=codeFont.current)}
            OutlinedTextField(line,{line=it.take(4095)},singleLine=true,enabled=active,label={Text(tr("Command or input","دستور یا ورودی"))})
            Row {
                if(active) {
                    Button({
                        val input=line
                        line=""
                        scope.launch {runCatching{withContext(Dispatchers.Default){shell.send(input)}}.onFailure{s.notice=failed}}
                    }){Text(tr("Send","ارسال"))}
                    TextButton({shell.stop();active=false}){Text(tr("Stop","توقف"))}
                } else Button({runCatching{shell.start(s.folder)}.onSuccess{active=true}.onFailure{s.notice=failed}}){Text(tr("Start","شروع"))}
            }
        }
    }
    if(s.modal=="inspect"){
        var result by remember{mutableStateOf("")}
        var busy by remember{mutableStateOf(false)}
        val failed=tr("Install the compiler and check PATH.","نصب ابزار و مسیر PATH را بررسی کنید.")
        Sheet(tr("Type diagnostics","بررسی نوع و کامپایل"),close){
            Text(tr("One trusted file. Requires the matching tool on PATH.","یک فایل مورداعتماد. ابزار مرتبط باید در PATH باشد."))
            Text("pyright · tsc · javac · clang · kotlinc")
            Button({
                val text=current.field.text
                val name=current.name
                busy=true
                scope.launch{
                    result=runCatching{withContext(Dispatchers.Default){g.inspectCode(name,text)}}.getOrDefault(failed)
                    busy=false
                }
            },enabled=!busy){Text(tr("Check copy","بررسی کپی"))}
            if(busy)LinearProgressIndicator()
            SelectionContainer { Text(result.take(24000),fontFamily=codeFont.current) }
        }
    }
    val client=g.cloud ?: return
    var linked by remember(client){mutableStateOf<EditorDocument?>(null)}
    var automatic by remember(client){mutableStateOf(false)}
    var remoteUrl by remember(client){mutableStateOf("")}
    var last by remember(client){mutableStateOf("")}
    var status by remember(client){mutableStateOf("")}
    var busy by remember(client){mutableStateOf(false)}
    val fail=tr("Paused. Verify credentials, URL, network and strong ETag support.","متوقف شد. نشانی، دسترسی، شبکه و پشتیبانی ETag قوی را بررسی کنید.")
    val conflict=tr("Conflict. Kept local text. Disconnect and open the server copy separately.","تداخل تغییرات. متن محلی حفظ شد. اتصال را قطع کنید و نسخهٔ سرور را جدا باز کنید.")
    val complete=tr("Synchronized","همگام شد")
    val removed=linked!=null && linked !in s.docs
    fun synchronize(doc:EditorDocument) {
        if(busy || doc !in s.docs || doc.field.composition!=null)return
        val source=doc.field.text
        busy=true
        scope.launch {
            try {
                val data=withContext(Dispatchers.Default){client.sync(source)}
                if(doc in s.docs && data!=source){
                    if(doc.field.text!=source || doc.field.composition!=null){
                        linked=null;automatic=false
                        withContext(Dispatchers.Default){client.disconnect()}
                        s.create("remote-"+doc.name,data)
                        status=conflict;s.notice=conflict
                        return@launch
                    }
                    doc.fold=null
                    doc.edit(TextFieldValue(data))
                }
                status=complete
            } catch(e:Exception) {
                automatic=false
                status=if(e.message=="Conflict")conflict else fail
                s.notice=status
            } finally {busy=false}
        }
    }
    LaunchedEffect(removed,busy){
        if(removed && !busy){automatic=false;linked=null;client.disconnect()}
    }
    LaunchedEffect(linked,automatic) {
        while(isActive && automatic) {
            delay(30000)
            linked?.let(::synchronize)
        }
    }
    if(s.modal!="cloud")return
    var url by remember {mutableStateOf("https://")}
    var user by remember {mutableStateOf("")}
    var password by remember {mutableStateOf("")}
    var accounts by remember {mutableStateOf(emptyList<String>())}
    var account by remember {mutableStateOf("")}
    var objects by remember {mutableStateOf(emptyList<String>())}
    val serviceFail=tr("Check rclone setup and account permissions.","نصب rclone و دسترسی حساب را بررسی کنید.")
    fun task(message:String=fail,work:suspend ()->Unit){
        if(busy)return
        busy=true;status=""
        scope.launch{
            try{work()}catch(e:Exception){status=if(e.message=="Conflict")conflict else message}
            finally{busy=false}
        }
    }
    fun connect(create:Boolean){
        val destination=url.trim()
        val src=if(create)current.field.text else null
        task{
            val text=withContext(Dispatchers.Default){client.connect(destination,user,password,src)}
            password=""
            remoteUrl=destination
            val name=destination.substringAfterLast('/').takeIf{validLeaf(it)} ?: "remote.txt"
            s.create(name,text)
            linked=s.active
            automatic=false
            status=complete
        }
    }
    Sheet(tr("Cloud sync","همگام‌سازی ابری"),{if(!busy)close()}){
        if(busy)LinearProgressIndicator()
        if(status.isNotBlank())Text(status)
        Text("WebDAV · HTTPS · UTF-8")
        val doc=linked
        if(doc==null){
            Text(tr("Open a new tab linked to one remote file. Automatic sync starts off.","یک تب تازه برای فایل ابری باز می‌شود. همگام‌سازی خودکار ابتدا خاموش است."))
            OutlinedTextField(url,{url=it},enabled=!busy,singleLine=true,label={Text(tr("Full file URL","نشانی کامل فایل"))})
            OutlinedTextField(user,{user=it},enabled=!busy,singleLine=true,label={Text(tr("User","کاربر"))})
            OutlinedTextField(password,{password=it},enabled=!busy,singleLine=true,visualTransformation=PasswordVisualTransformation(),label={Text(tr("App password","رمز برنامه"))})
            Button({connect(false)},enabled=!busy){Text(tr("Open from server","باز کردن از سرور"))}
            TextButton({connect(true)},enabled=!busy){Text(tr("Upload this tab as a new file","ارسال تب فعلی به‌عنوان فایل جدید"))}
        }else{
            Text(doc.name+"\n"+remoteUrl)
            Text(tr("Sync sends and receives tab text. Save writes a local copy.","همگام‌سازی متن تب را ارسال و دریافت می‌کند. ذخیره، نسخهٔ محلی را می‌نویسد."))
            Row{
                Checkbox(automatic,{automatic=it},enabled=!busy)
                Text(tr("Every 30 seconds while open","تا وقتی تب باز است هر ۳۰ ثانیه"))
            }
            Button({synchronize(doc)},enabled=!busy){Text(tr("Sync now","همگام‌سازی اکنون"))}
            TextButton({automatic=false;linked=null;status="";client.disconnect()},enabled=!busy){Text(tr("Disconnect","قطع اتصال"))}
        }
        if(client.providers){
            HorizontalDivider()
            Text(tr("Cloud backups via installed rclone. Sign in in your browser. rclone keeps the login on this computer.",
                "پشتیبان ابری با rclone نصب‌شده. ورود در مرورگر انجام می‌شود و rclone دسترسی را روی این رایانه نگه می‌دارد."))
            Row(Modifier.horizontalScroll(rememberScrollState())){
                for((id,title) in listOf("drive" to "Google Drive","onedrive" to "OneDrive","dropbox" to "Dropbox")){
                    TextButton({task(serviceFail){
                        val added=withContext(Dispatchers.Default){client.add(id)}
                        accounts=listOf(added);account=added;objects=emptyList()
                    }},enabled=!busy){Text("+ $title")}
                }
            }
            TextButton({task(serviceFail){accounts=withContext(Dispatchers.Default){client.accounts()};status="× "+accounts.size}},enabled=!busy){Text(tr("List connections","فهرست اتصال‌ها"))}
            accounts.forEach{item->FilterChip(item==account,{account=item;objects=emptyList()},{Text(item)},enabled=!busy)}
            if(account.isNotBlank()){
                Text(tr("Uploads all tabs and preferences in plain text to this account.","متن همهٔ تب‌ها و تنظیمات بدون رمزگذاری به این حساب ارسال می‌شود."))
                Button({val data=s.portable();task(serviceFail){last=withContext(Dispatchers.Default){client.upload(account,data)};status=last}},enabled=!busy){Text(tr("Create new backup","ایجاد پشتیبان جدید"))}
                TextButton({task(serviceFail){objects=withContext(Dispatchers.Default){client.backups(account)}}},enabled=!busy){Text(tr("Find backups","جست‌وجوی پشتیبان‌ها"))}
                for(item in objects) TextButton({task(serviceFail){
                    val backup=withContext(Dispatchers.Default){parsePortable(client.read(account,item))}
                    backup.tabs.forEach{tab->s.create(tab.name,tab.text);s.active.encoding=tab.encoding}
                    s.flush();close()
                }},enabled=!busy){Text(tr("Open detached copies","باز کردن کپی‌ها")+" · "+item)}
            }
        }
    }
}
