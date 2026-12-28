package com.codepad

import androidx.compose.runtime.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch

fun EditorDocument.insert(piece:String,back:Int=0) {
    val f=field
    edit(TextFieldValue(f.text.replaceRange(f.selection.min,f.selection.max,piece),TextRange(f.selection.min+piece.length-back)))
}

@Composable fun ExtraKeys(d:EditorDocument,p:Prefs) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).horizontalScroll(rememberScrollState()).height(42.dp)){
            for(k in listOf("↶","↷","←","→")+p.get("keys","Tab {} () [] ; = / $ #").split(' ').filter{it.isNotBlank()}){
                TextButton({
                    when(k){
                        "↶" -> d.undo()
                        "↷" -> d.redo()
                        "←","→" -> d.edit(d.field.copy(selection=TextRange((d.field.selection.end+(if(k=="←")-1 else 1)).coerceIn(0,d.field.text.length))))
                        "Tab" -> d.insert(" ".repeat(p.get("indent","4").toInt()))
                        else -> d.insert(k,if(k in listOf("()","[]","{}","\"\""))1 else 0)
                    }
                },modifier=Modifier.widthIn(min=42.dp),contentPadding=PaddingValues(horizontal=10.dp)){Text(k,fontFamily=codeFont.current)}
            }
        }
    }
}

@Composable fun EditorPane(d:EditorDocument,p:Prefs,modifier:Modifier,focus:()->Unit) {
    val scheme=MaterialTheme.colorScheme
    val txt=d.field.text
    val lines=remember(txt){buildList {add(0);txt.forEachIndexed{i,c->if(c=='\n')add(i+1)}}}
    val wrap=p.flag("word_wrap")
    val scroll=rememberScrollState(d.vertical)
    val x=rememberScrollState(d.horizontal)
    val row=lines.binarySearch(d.field.selection.start).let {if(it<0) -it-2 else it}
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val custom=p.takeIf{it.get("theme","system")=="custom"}
    val style=TextStyle(fontFamily=codeFont.current,fontSize=p.size.sp,lineHeight=(p.size+7).sp,
        color=custom?.color("ink",scheme.onSurface) ?: scheme.onSurface,textDirection=androidx.compose.ui.text.style.TextDirection.Ltr)
    val scope=rememberCoroutineScope()
    val light=scheme.background.luminance()>.5f
    val at=d.field.selection.start
    val pairs=remember(txt,d.extension){if(txt.length<=80000)analyse(txt,d.extension).pairs else emptyMap()}
    val match=if(at in pairs) at else if(at-1 in pairs) at-1 else -1
    val ranges=d.ranges.toList()
    val fold=d.fold
    val transform=remember(fold,ranges,d.extension,light,match,pairs,custom,custom?.get("keyword",""),custom?.get("numberColor","")){
        VisualTransformation { value ->
            val shaded=if(value.length>180000)value else highlighted(value.text,d.extension,light,custom)
            val styled=if(match<0 && ranges.isEmpty())shaded else buildAnnotatedString {
                append(shaded)
                for(r in ranges) if(r.max<=value.length)addStyle(SpanStyle(background=scheme.primary.copy(alpha=.30f)),r.min,r.max)
                for(i in listOfNotNull(match,pairs[match]))if(i in value.indices)addStyle(SpanStyle(background=scheme.primary.copy(alpha=.28f)),i,i+1)
            }
            if(fold!=null && fold.until<=styled.length)TransformedText(fold.project(styled),fold)
            else TransformedText(styled,OffsetMapping.Identity)
        }
    }
    LaunchedEffect(scroll.value,x.value){d.vertical=scroll.value;d.horizontal=x.value}
    LaunchedEffect(d.field.selection,layout,fold){
        val l=layout ?: return@LaunchedEffect
        val rect=l.getCursorRect((fold?.originalToTransformed(d.field.selection.end) ?: d.field.selection.end).coerceIn(0,l.layoutInput.text.length).coerceAtMost(l.layoutInput.text.length))
        if(rect.top<scroll.value) scroll.scrollTo(rect.top.toInt())
        else if(rect.bottom>scroll.value+scroll.viewportSize-20)scroll.scrollTo(rect.bottom.toInt()-scroll.viewportSize+30)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier.fillMaxHeight().pointerInput(p) {
            awaitEachGesture {
                var scale=1f
                do {
                    val event=awaitPointerEvent()
                    if(event.changes.count{it.pressed}>=2) {
                        scale*=event.calculateZoom()
                        if(scale>1.08f || scale<.92f) {p.size+=if(scale>1)1 else -1;scale=1f}
                    }
                }while(event.changes.any{it.pressed})
            }
        }) {
            if(fold!=null)TextButton({d.fold=null},Modifier.fillMaxWidth()){
                Text(tr("Expand hidden lines","باز کردن خط‌های جمع‌شده"))
            }
            Row(Modifier.weight(1f).fillMaxWidth()){
                if(p.flag("line_numbers")){
                    val measure=rememberTextMeasurer()
                    Canvas(Modifier.width(if(lines.size<1000)46.dp else 66.dp).fillMaxHeight().background(scheme.surface)
                        .pointerInput(layout,lines,fold){detectTapGestures{pt->
                            val l=layout ?: return@detectTapGestures
                            val offset=l.getLineStart(l.getLineForVerticalPosition(pt.y+scroll.value-12.dp.toPx()))
                            val n=lines.binarySearch(fold?.transformedToOriginal(offset) ?: offset).let{if(it<0)-it-2 else it}
                            if(!d.bookmarks.remove(n))d.bookmarks.add(n)
                        }}){
                        val l=layout ?: return@Canvas
                        val y=12.dp.toPx()-scroll.value
                        val start=l.getLineStart(l.getLineForVerticalPosition(-y))
                        var i=lines.binarySearch(fold?.transformedToOriginal(start) ?: start).let{if(it<0)-it-1 else it}
                        while(i<lines.size) {
                            if(fold?.contains(lines[i])==true || (fold!=null && lines[i]==fold.until)){i++;continue}
                            val index=fold?.originalToTransformed(lines[i]) ?: lines[i]
                            if(index>l.layoutInput.text.length)break
                            val top=y+l.getLineTop(l.getLineForOffset(index))
                            if(top>size.height)break
                            val label=measure.measure((i+1).toString(),style.copy(color=if(i==row)scheme.primary else scheme.onSurfaceVariant))
                            drawText(label,topLeft=Offset(size.width-label.size.width-8.dp.toPx(),top))
                            if(i in d.bookmarks)drawCircle(scheme.primary,3.dp.toPx(),Offset(5.dp.toPx(),top+label.size.height/2))
                            i++
                        }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxHeight()){
                    val minWidth=maxWidth
                    val minHeight=maxHeight
                    Box(Modifier.fillMaxSize().verticalScroll(scroll).then(if(wrap)Modifier else Modifier.horizontalScroll(x))){
                        BasicTextField(d.field,{next->
                            val input=completeBracket(d.field,next,p.flag("auto_brackets"))
                            d.edit(if(p.flag("auto_indent"))indentInput(d.field,input,p.get("indent","4").toInt()) else input)
                        },modifier=Modifier.defaultMinSize(minWidth,minHeight).then(if(wrap)Modifier.fillMaxWidth() else Modifier)
                            .padding(12.dp).onFocusChanged{if(it.isFocused)focus()}.onPreviewKeyEvent {
                                if(it.type==KeyEventType.KeyDown && it.key==Key.Tab && !it.isShiftPressed){d.insert(" ".repeat(p.get("indent","4").toInt()));true}else false
                            },textStyle=style,visualTransformation=transform,cursorBrush=SolidColor(custom?.color("cursor",scheme.primary) ?: scheme.primary),
                            onTextLayout={layout=it},decorationBox={inner->
                                Box { if(txt.isEmpty())Text(tr("Start typing…","شروع به نوشتن…"),style=style,color=scheme.onSurfaceVariant);inner() }
                            })
                    }
                }
                if(p.flag("map",false)){
                    Canvas(Modifier.width(50.dp).fillMaxHeight().background(scheme.surface).pointerInput(scroll){detectTapGestures{
                        pt->scope.launch{scroll.scrollTo((scroll.maxValue*pt.y/size.height).toInt())}
                    }}){
                        val scale=minOf(4f,size.height/lines.size)
                        val stride=maxOf(1,lines.size/1500)
                        for(i in lines.indices step stride){
                            val len=(lines.getOrNull(i+1) ?: txt.length)-lines[i]
                            drawLine(scheme.onSurfaceVariant.copy(.45f),Offset(0f,i*scale),Offset(minOf(size.width,len*1.4f),i*scale))
                        }
                        drawLine(scheme.primary,Offset(0f,row*scale),Offset(size.width,row*scale),3f)
                    }
                }
            }
            Suggestions(d,p)
        }
    }
}
fun indentInput(old:TextFieldValue,new:TextFieldValue,n:Int):TextFieldValue {
    val at=old.selection.start
    if(!old.selection.collapsed || new.selection.start!=at+1 || new.text.length!=old.text.length+1 || new.text.getOrNull(at)!='\n')return new
    val prefix=old.text.substring(old.text.lastIndexOf('\n',at-1)+1,at)
    val space=prefix.takeWhile{it==' '||it=='\t'}+if(prefix.trimEnd().lastOrNull() in listOf('{','[','(',':')) " ".repeat(n) else ""
    val newline=if("\r\n" in old.text)"\r\n" else "\n"
    return TextFieldValue(new.text.replaceRange(at,at+1,newline+space),TextRange(at+newline.length+space.length))
}
@Composable fun Suggestions(d:EditorDocument,p:Prefs) {
    if(!p.flag("completion") || !d.field.selection.collapsed || d.field.composition!=null || d.field.text.length>180000)return
    val end=d.field.selection.end
    val prefix=d.field.text.substring((end-40).coerceAtLeast(0),end).takeLastWhile{it.isLetterOrDigit()||it=='_'}
    if(prefix.length<2)return
    val words=remember(d.field.text,prefix){
        ((wordsByLanguage[language(d.extension)] ?: keywords).asSequence()+Regex("[a-zA-Z_][a-zA-Z0-9_]+").findAll(d.field.text).map{it.value})
            .filter{it.length>prefix.length && it.startsWith(prefix,true)}.distinct().take(6).toList()
    }
    if(words.isNotEmpty())Row(Modifier.horizontalScroll(rememberScrollState()).height(38.dp)){
        words.forEach{w->TextButton({d.insert(w.drop(prefix.length))}){Text(w,fontFamily=codeFont.current)}}
    }
}
