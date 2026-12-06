package com.group20.shield.data

import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import java.io.ByteArrayOutputStream

/**
 * Turns captured page images into one A4 PDF. Standard platform API, no library
 * and no network: every page is drawn onto a PDF canvas in order.
 */
object PdfBuilder {

    private const val PAGE_W = 595 // A4 at 72 dpi
    private const val PAGE_H = 842

    fun fromImages(paths: List<String>): ByteArray {
        val document = PdfDocument()
        var pageNumber = 0
        paths.forEach { path ->
            val bitmap = BitmapFactory.decodeFile(path) ?: return@forEach
            pageNumber += 1
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
            )
            page.canvas.drawColor(Color.WHITE)
            val scale = minOf(PAGE_W.toFloat() / bitmap.width, PAGE_H.toFloat() / bitmap.height)
            val matrix = Matrix().apply {
                postScale(scale, scale)
                postTranslate(
                    (PAGE_W - bitmap.width * scale) / 2f,
                    (PAGE_H - bitmap.height * scale) / 2f
                )
            }
            page.canvas.drawBitmap(bitmap, matrix, Paint(Paint.FILTER_BITMAP_FLAG))
            document.finishPage(page)
            bitmap.recycle()
        }
        check(pageNumber > 0) { "no pages to write" }
        val out = ByteArrayOutputStream()
        document.writeTo(out)
        document.close()
        return out.toByteArray()
    }
}
