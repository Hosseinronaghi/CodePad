package com.codepad

data class FoldBlock(val startLine: Int, val endLine: Int)

/** Conservative brace-based fold ranges; ignores unbalanced blocks. Indices are 0-based. */
fun detectFoldBlocks(text: String): List<FoldBlock> {
    val stack = ArrayDeque<Int>()
    val blocks = mutableListOf<FoldBlock>()
    var line = 0
    var inString = false
    var quote = '\u0000'
    var escaped = false
    var lineComment = false
    for ((index,char) in text.withIndex()) {
        if (char == '\n') { line++; lineComment = false; escaped = false; continue }
        if (lineComment) continue
        if (!inString && char=='/' && text.getOrNull(index+1)=='/') { lineComment=true; continue }
        if (inString) {
            if (escaped) escaped = false
            else if (char == '\\') escaped = true
            else if (char == quote) inString = false
            continue
        }
        if (char == '"' || char == '\'') { inString = true; quote = char; continue }
        if (char == '{') stack.addLast(line)
        if (char == '}' && stack.isNotEmpty()) {
            val start = stack.removeLast()
            if (line > start) blocks.add(FoldBlock(start, line))
        }
    }
    return blocks.sortedWith(compareBy<FoldBlock> { it.startLine }.thenByDescending { it.endLine })
}

/** A read-only folded view of text; original text is never mutated. */
fun foldedPreview(text: String, collapsedLines: Set<Int>): String {
    val lines = text.split("\n")
    val blocks = detectFoldBlocks(text).associateBy { it.startLine }
    val output = mutableListOf<String>()
    var index = 0
    while (index < lines.size) {
        val block = blocks[index]
        if (index in collapsedLines && block != null) {
            output.add(lines[index] + " … [${block.endLine - index} lines folded]")
            index = block.endLine + 1
        } else { output.add(lines[index]); index++ }
    }
    return output.joinToString("\n")
}

/** A folded document keeps its original source, offsets, undo records and file bytes. */
class FoldMap(val from:Int, val until:Int):androidx.compose.ui.text.input.OffsetMapping {
    init { require(from>=0 && until>from) }
    override fun originalToTransformed(offset:Int)=when {
        offset<=from -> offset
        offset<until -> from
        else -> offset-(until-from)+1
    }
    override fun transformedToOriginal(offset:Int)=if(offset<=from)offset else offset+(until-from)-1
    fun project(src:androidx.compose.ui.text.AnnotatedString)=androidx.compose.ui.text.buildAnnotatedString {
        append(src.subSequence(0,from))
        append("…")
        append(src.subSequence(until,src.length))
    }
    fun contains(offset:Int)=offset>from && offset<until
    fun intersects(start:Int,end:Int)=start<until && end>from
}
fun foldMapper(text:String, block:FoldBlock):FoldMap? {
    val starts=mutableListOf(0)
    text.forEachIndexed{i,c->if(c=='\n')starts.add(i+1)}
    val a=(starts.getOrNull(block.startLine+1) ?: return null)-1
    val b=text.indexOf('\n',starts.getOrNull(block.endLine) ?: return null).let{if(it<0)text.length else it}
    if(a<0 || b<=a)return null
    return FoldMap(if(a>0 && text[a-1]=='\r')a-1 else a,if(b>0 && text[b-1]=='\r')b-1 else b)
}
