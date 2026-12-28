package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

const val releases="https://github.com/Hosseinronaghi/CodePad/releases"
@Composable fun ServiceDialog(s:Session,close:()->Unit){
    val g=s.gateway
    val d=s.editing
    val scope=rememberCoroutineScope()
    val mode=s.modal
    if(mode !in setOf("console","model","dav"))return
    var value by remember(mode){mutableStateOf("")}
    var endpoint by remember(mode){mutableStateOf(if(mode=="model") "http://127.0.0.1:1234/v1/chat/completions" else "https://")}
    var pass by remember(mode){mutableStateOf("")}
    var answer by remember(mode){mutableStateOf("")}
    var working by remember(mode){mutableStateOf(false)}
    var received by remember(mode){mutableStateOf(false)}
    val fail=tr("Request failed. Check destination, credentials or runtime.","عملیات ناموفق بود. مقصد، دسترسی یا ابزار نصب‌شده را بررسی کنید.")
    fun execute(receive:Boolean=false, op:()->String){
        if(working)return
        working=true
        received=false
        scope.launch {
            try{
                answer=withContext(Dispatchers.Default){op()}
                received=receive
            } catch(_:Exception){answer=fail}
            finally{working=false}
        }
    }
    Sheet(when(mode){"model"->tr("Coding assistant","دستیار کدنویسی");"dav"->"WebDAV · SFTP · FTP";else->"Git · Terminal"},{if(!working)close()}){
        if(mode=="console"){
            Text(s.folder ?: "~",fontFamily=codeFont.current)
            Text(tr("Local commands have full user permissions. Use trusted projects only. Timeout 10 s.","دستورها با دسترسی حساب شما اجرا می‌شوند. فقط در پروژهٔ مورداعتماد اجرا کنید. مهلت ۱۰ ثانیه."))
            if(s.folder!=null){
                for(group in listOf(listOf("status","log","changes"),listOf("staged","fetch"))){
                    Row { group.forEach{tool->TextButton({execute{g.command(s.folder,tool,"")}}){Text(tool)}} }
                }
            }
            OutlinedTextField(value,{value=it},label={Text(tr("Command or commit message","دستور یا پیام ثبت تغییرات"))})
            Button({execute{g.command(s.folder,"shell",value)}},enabled=value.isNotBlank() && !working){Text(tr("Run this command","اجرای این دستور"))}
            if(s.folder!=null)TextButton({execute{g.command(s.folder,"commit",value)}},enabled=value.isNotBlank()&&!working){Text(tr("Commit staged files","ثبت فایل‌های مرحله‌بندی‌شده"))}
        }else{
            val ai=mode=="model"
            val transfer=!ai && (endpoint.startsWith("ftp://") || endpoint.startsWith("sftp://"))
            if(!ai) Text(tr("HTTPS WebDAV · SFTP using a trusted OpenSSH key · public FTP import only","وب‌دَوو با HTTPS، ورود SFTP با کلید شناخته‌شدهٔ OpenSSH، ورود FTP عمومی بدون رمز"))
            OutlinedTextField(endpoint,{endpoint=it},label={Text(if(ai)"Chat completions URL" else "File URL")},enabled=!working)
            OutlinedTextField(value,{value=it},label={Text(if(ai)"Model ID" else tr("Username","نام کاربری"))},enabled=!working)
            if(!transfer)OutlinedTextField(pass,{pass=it},label={Text(if(ai)"API key" else tr("Password","رمز عبور"))},visualTransformation=PasswordVisualTransformation(),singleLine=true,enabled=!working)
            if(ai){
                val selected=remember(d.field){d.field.text.substring(d.field.selection.min,d.field.selection.max)}
                var prompt by remember{mutableStateOf("Explain this code")}
                for((label,task) in listOf(tr("Explain","توضیح") to "Explain this code",tr("Fix","رفع خطا") to "Fix errors. Return only revised code.",
                    tr("Optimize","بهینه‌سازی") to "Optimize this code. Return only code.",tr("Document","مستندات") to "Document the code.",
                    tr("Complete","تکمیل") to "Complete this snippet. Return only code.",tr("Translate","تبدیل زبان") to "Translate this code to Python.")){
                    FilterChip(prompt==task,{prompt=task},{Text(label)})
                }
                OutlinedTextField(prompt,{prompt=it},label={Text(tr("Instruction","درخواست"))})
                if(selected.isBlank())Text(tr("Select code first.","ابتدا کد را انتخاب کنید."))
                else {
                    Text(selected.take(400),fontFamily=codeFont.current)
                    Text("${selected.length} → $endpoint")
                    Button({execute(true){g.ask(endpoint,value,pass,prompt,selected)}},enabled=!working&&value.isNotBlank()&&selected.length<=64000){
                        Text(tr("Send selection and instruction","ارسال انتخاب و درخواست"))
                    }
                }
            }else{
                TextButton({execute(true){g.remote(endpoint,if(endpoint.startsWith("ftp://"))"" else value,if(transfer)"" else pass,null)}},enabled=!working){Text(tr("Read UTF-8 copy","خواندن نسخهٔ UTF-8"))}
                if(!transfer)TextButton({val text=d.field.text;execute{g.remote(endpoint,value,pass,text)}},enabled=!working){Text(tr("Upload whole file as new UTF-8 file","ارسال کل فایل به‌عنوان فایل جدید UTF-8"))}
            }
        }
        if(working)LinearProgressIndicator()
        else if(answer.isNotEmpty()){
            if(received)Button({s.create("result-"+d.name,answer);close()}){Text(tr("Open in new tab","باز کردن در تب جدید"))}
            SelectionContainer{ Text(answer.take(30000),Modifier.fillMaxWidth().padding(6.dp),fontFamily=codeFont.current) }
        }
    }
}
