package com.codepad

import kotlin.test.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.graphics.toAwtImage
import org.junit.Rule
import java.io.File
import javax.imageio.ImageIO

class WorkbenchTest {
    @get:Rule val ui=createComposeRule()
    @Test fun editAndFindInPersianWorkbench(){
        val store=object:FileGateway{
            override val supportsOpen=true
            override fun open(onResult:(OpenedFile?)->Unit)=onResult(null)
            override fun save(document:EditorDocument,onResult:(String?)->Unit)=onResult("test")
            override fun writeDraft(id:Long,snapshot:DraftSnapshot)=true
            override fun readDrafts()=listOf(DraftSnapshot(1,"cart.js","const price = 12;\nconsole.log(price);",null),
                DraftSnapshot(2,"index.html","<h1>سلام</h1>",null))
        }
        ui.setContent { CodePadApp(store) }
        ui.waitForIdle()
        ui.onNodeWithText("cart.js").assertExists()
        ui.onNode(hasSetTextAction()).performTextInput("// test\n")
        ui.onNodeWithText("ویرایش‌شده").assertExists()
        val out=File("build/checks").apply{mkdirs()}
        ImageIO.write(ui.onRoot().captureToImage().toAwtImage(),"png",File(out,"editor.png"))
        ui.onNodeWithContentDescription("جست‌وجو").performClick()
        ui.onAllNodes(hasSetTextAction()).assertCountEquals(2)
        ui.onNodeWithText("index.html").performClick()
        ui.onNodeWithText("<h1>سلام</h1>",substring=true).assertExists()
    }
}
