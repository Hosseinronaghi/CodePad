package com.codepad

import androidx.compose.runtime.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.input.TextFieldValue

data class EditOp(val offset:Int,val remove:Int,val insert:String,val move:Int)
fun editOperation(before:TextFieldValue,after:TextFieldValue):EditOp {
    val old=before.text
    val new=after.text
    var i=0
    while(i<minOf(old.length,new.length,before.selection.min) && old[i]==new[i])i++
    var suffix=0
    while(suffix<minOf(old.length,new.length)-i && old[old.lastIndex-suffix]==new[new.lastIndex-suffix])suffix++
    return EditOp(i-before.selection.end,old.length-i-suffix,new.substring(i,new.length-suffix),after.selection.end-i)
}
class EditMacro {
    var recording by mutableStateOf(false)
    private val ops=mutableListOf<EditOp>()
    val available get()=ops.isNotEmpty()
    fun toggle(){recording=!recording;if(recording)ops.clear()}
    fun record(before:TextFieldValue,after:TextFieldValue) {
        if(!recording || before.composition!=null || after.composition!=null)return
        val op=editOperation(before,after)
        if(ops.size>=500 || op.insert.length>16384){recording=false;return}
        ops.add(op)
    }
    fun play(source:TextFieldValue):TextFieldValue? {
        var next=source
        for(op in ops){
            val pos=next.selection.end+op.offset
            if(pos<0 || pos+op.remove>next.text.length)return null
            val v=next.text.replaceRange(pos,pos+op.remove,op.insert)
            if(pos+op.move !in 0..v.length)return null
            next=TextFieldValue(v,TextRange(pos+op.move))
        }
        return next
    }
}
fun replaceRanges(text:String,ranges:List<TextRange>,replacement:String):TextFieldValue {
    val ordered=ranges.sortedBy{it.min}
    var index=0
    val result=buildString {
        for(r in ordered){
            require(r.min>=index && r.max<=text.length)
            append(text.substring(index,r.min));append(replacement);index=r.max
        }
        append(text.substring(index))
    }
    return TextFieldValue(result,TextRange((ordered.firstOrNull()?.min ?: 0)+replacement.length))
}
