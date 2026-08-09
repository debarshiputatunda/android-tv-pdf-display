package com.debarshiputatunda.tvpdfdisplay.playback

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.ui.unit.IntSize
import java.io.Closeable
import java.io.File
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class InvalidPageException(
    pageIndex: Int,
    pageCount: Int,
) : IllegalArgumentException("Page index $pageIndex is outside 0 until $pageCount")

class RenderedPage(
    val bitmap: Bitmap,
    val pageCount: Int,
    val pageIndex: Int,
    private val onClose: () -> Unit = {},
) : Closeable {
    private var closed = false

    override fun close() {
        if (closed) return
        closed = true
        if (!bitmap.isRecycled) bitmap.recycle()
        onClose()
    }
}

fun interface PdfPageRenderer {
    suspend fun render(
        file: File,
        pageIndex: Int,
        viewport: IntSize,
        reducedResolution: Boolean,
    ): RenderedPage
}

suspend fun PdfPageRenderer.render(
    file: File,
    pageIndex: Int,
    viewport: IntSize,
): RenderedPage = render(file, pageIndex, viewport, reducedResolution = false)

class AndroidPdfPageRenderer(
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PdfPageRenderer {
    override suspend fun render(
        file: File,
        pageIndex: Int,
        viewport: IntSize,
        reducedResolution: Boolean,
    ): RenderedPage = withContext(dispatcher) {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (pageIndex !in 0 until renderer.pageCount) {
                    throw InvalidPageException(pageIndex, renderer.pageCount)
                }
                renderer.openPage(pageIndex).use { page ->
                    val fitted = RenderSizePolicy.fit(
                        pageWidth = page.width,
                        pageHeight = page.height,
                        viewportWidth = viewport.width,
                        viewportHeight = viewport.height,
                    )
                    val target = if (reducedResolution) {
                        IntSize(
                            width = (fitted.width / 2).coerceAtLeast(1),
                            height = (fitted.height / 2).coerceAtLeast(1),
                        )
                    } else {
                        fitted
                    }
                    val bitmap = Bitmap.createBitmap(
                        target.width,
                        target.height,
                        Bitmap.Config.ARGB_8888,
                    )
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(
                            bitmap,
                            null,
                            null,
                            PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                        )
                        RenderedPage(
                            bitmap = bitmap,
                            pageCount = renderer.pageCount,
                            pageIndex = pageIndex,
                        )
                    } catch (error: Throwable) {
                        bitmap.recycle()
                        throw error
                    }
                }
            }
        }
    }
}
