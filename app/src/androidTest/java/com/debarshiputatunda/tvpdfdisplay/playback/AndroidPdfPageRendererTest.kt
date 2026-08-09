package com.debarshiputatunda.tvpdfdisplay.playback

import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPdfPageRendererTest {
    @Test
    fun renders_page_and_rejects_out_of_range_index() = runBlocking {
        val file = createTestPdf("renderer-test.pdf")
        val renderer = AndroidPdfPageRenderer(Dispatchers.IO)

        val page = renderer.render(file, 0, IntSize(1080, 1920))

        assertEquals(8, page.pageCount)
        assertTrue(page.bitmap.width <= 1080)
        try {
            renderer.render(file, 8, IntSize(1080, 1920))
            fail("Expected an out-of-range page to be rejected")
        } catch (_: InvalidPageException) {
            // Expected.
        }
        page.close()
        assertTrue(page.bitmap.isRecycled)
    }

    private fun createTestPdf(name: String): File {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.cacheDir, name)
        val document = PdfDocument()
        repeat(8) { index ->
            val pageInfo = PdfDocument.PageInfo.Builder(540, 960, index + 1).create()
            val page = document.startPage(pageInfo)
            val paint = Paint().apply {
                color = Color.BLACK
                textSize = 36f
            }
            page.canvas.drawText("Renderer test page ${index + 1}", 48f, 96f, paint)
            document.finishPage(page)
        }
        file.outputStream().use(document::writeTo)
        document.close()
        return file
    }
}
