package com.debarshiputatunda.tvpdfdisplay.data.catalog

import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.File

data class PdfMetadata(
    val pageCount: Int,
    val encrypted: Boolean,
)

fun interface PdfMetadataReader {
    suspend fun read(file: File): PdfMetadata
}

class AndroidPdfMetadataReader : PdfMetadataReader {
    override suspend fun read(file: File): PdfMetadata = try {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                PdfMetadata(pageCount = renderer.pageCount, encrypted = false)
            }
        }
    } catch (_: SecurityException) {
        PdfMetadata(pageCount = 0, encrypted = true)
    }
}
