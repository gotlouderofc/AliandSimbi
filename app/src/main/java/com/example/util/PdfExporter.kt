package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.ParagraphType
import com.example.data.Script
import com.example.data.ScriptParagraph
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    // Standard A4 sizes in Postscript Points (72 points = 1 inch)
    // A4: 8.27in x 11.69in -> 595pt x 842pt
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    // Margins (in points)
    private const val MARGIN_TOP = 54      // 0.75"
    private const val MARGIN_BOTTOM = 54   // 0.75"
    private const val MARGIN_LEFT = 72     // 1.00" (Left margin is gutter)
    private const val MARGIN_RIGHT = 54    // 0.75"
    private const val USABLE_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT

    fun exportToPdf(context: Context, script: Script, file: File): Boolean {
        val pdfDocument = PdfDocument()

        try {
            // Page 1: Title (Cover) Page
            drawCoverPage(pdfDocument, script)

            // Page 2+: Script Content Page Flow
            drawContentPages(pdfDocument, script)

            // Save PDF to destination file
            FileOutputStream(file).use { out ->
                pdfDocument.writeTo(out)
            }
            return true
        } catch (e: Exception) {
            e.printStackTrace()
            return false
        } finally {
            pdfDocument.close()
        }
    }

    private fun drawCoverPage(pdfDocument: PdfDocument, script: Script) {
        val info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdfDocument.startPage(info)
        val canvas = page.canvas

        val titlePaint = TextPaint().apply {
            color = android.graphics.Color.BLACK
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }

        val textPaint = TextPaint().apply {
            color = android.graphics.Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        // Draw Title (approx 1/3 down the page)
        val titleText = script.title.uppercase()
        val titleLayout = StaticLayout.Builder.obtain(titleText, 0, titleText.length, titlePaint, USABLE_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.2f)
            .build()

        canvas.save()
        canvas.translate(MARGIN_LEFT.toFloat(), (PAGE_HEIGHT / 3).toFloat())
        titleLayout.draw(canvas)
        canvas.restore()

        // Draw "written by" or "by" and Writer Name below
        val byText = "\n\nby\n\n\n${script.writerName}"
        val authorLayout = StaticLayout.Builder.obtain(byText, 0, byText.length, textPaint, USABLE_WIDTH)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.2f)
            .build()

        canvas.save()
        canvas.translate(MARGIN_LEFT.toFloat(), (PAGE_HEIGHT / 3 + titleLayout.height + 24).toFloat())
        authorLayout.draw(canvas)
        canvas.restore()

        // Draw Contact info / Address (bottom left or right corner area)
        val contactStringBuilder = StringBuilder()
        if (script.address.isNotEmpty()) {
            contactStringBuilder.append(script.address).append("\n")
        }
        if (script.emailOrPhone.isNotEmpty()) {
            contactStringBuilder.append(script.emailOrPhone)
        }

        val contactText = contactStringBuilder.toString()
        if (contactText.isNotEmpty()) {
            val contactLayout = StaticLayout.Builder.obtain(contactText, 0, contactText.length, textPaint, 250)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.1f)
                .build()

            canvas.save()
            // Bottom-right quadrant spacing
            canvas.translate(PAGE_WIDTH - 250f - MARGIN_RIGHT.toFloat(), PAGE_HEIGHT - MARGIN_BOTTOM.toFloat() - contactLayout.height.toFloat())
            contactLayout.draw(canvas)
            canvas.restore()
        }

        pdfDocument.finishPage(page)
    }

    private fun drawContentPages(pdfDocument: PdfDocument, script: Script) {
        val paragraphs = script.paragraphs
        if (paragraphs.isEmpty()) return

        val textPaint = TextPaint().apply {
            color = android.graphics.Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }

        val pageNumberPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            textAlign = Paint.Align.RIGHT
        }

        var pageIndex = 2
        var pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create()
        var currentPage = pdfDocument.startPage(pageInfo)
        var canvas = currentPage.canvas

        // Draw initial page number top-right
        canvas.drawText("$pageIndex.", (PAGE_WIDTH - MARGIN_RIGHT).toFloat(), (MARGIN_TOP - 16).toFloat(), pageNumberPaint)

        var yCursor = MARGIN_TOP

        for (paragraph in paragraphs) {
            val text = when (paragraph.type) {
                ParagraphType.SCENE, ParagraphType.SHOT, ParagraphType.CHARACTER, ParagraphType.TRANSITION -> {
                    paragraph.text.uppercase()
                }
                ParagraphType.PARENTHETICAL -> {
                    val raw = paragraph.text
                    if (raw.startsWith("(") && raw.endsWith(")")) raw else "($raw)"
                }
                else -> paragraph.text
            }

            // Margin indent metrics according to standard script widths & padding
            // USABLE_WIDTH = PAGE_WIDTH - MARGIN_LEFT - MARGIN_RIGHT -> typically 469pt
            val (leftIndent, blockWidth, alignment) = when (paragraph.type) {
                ParagraphType.SCENE, ParagraphType.SHOT -> {
                    // Full actionable scene info
                    Triple(MARGIN_LEFT, USABLE_WIDTH, Layout.Alignment.ALIGN_NORMAL)
                }
                ParagraphType.ACTION -> {
                    // Full narrative description
                    Triple(MARGIN_LEFT, USABLE_WIDTH, Layout.Alignment.ALIGN_NORMAL)
                }
                ParagraphType.CHARACTER -> {
                    // Centered (approx 2.5 inches from left -> 180pt)
                    Triple(MARGIN_LEFT + 150, 180, Layout.Alignment.ALIGN_CENTER)
                }
                ParagraphType.DIALOGUE -> {
                    // Dialogue is centered-ish. (Left indent 1.0 inch from Action -> +72pt)
                    Triple(MARGIN_LEFT + 72, 220, Layout.Alignment.ALIGN_NORMAL)
                }
                ParagraphType.PARENTHETICAL -> {
                    // Left indent +120pt, Width 150pt
                    Triple(MARGIN_LEFT + 110, 150, Layout.Alignment.ALIGN_NORMAL)
                }
                ParagraphType.TRANSITION -> {
                    // Right aligned (Left indent ~280pt, width ~150pt, right aligned)
                    Triple(MARGIN_LEFT + 220, USABLE_WIDTH - 220, Layout.Alignment.ALIGN_OPPOSITE)
                }
            }

            // Spacing before elements
            val spacer = when (paragraph.type) {
                ParagraphType.SCENE, ParagraphType.SHOT, ParagraphType.ACTION, ParagraphType.CHARACTER, ParagraphType.TRANSITION -> 16
                ParagraphType.PARENTHETICAL, ParagraphType.DIALOGUE -> 4
            }

            val layout = StaticLayout.Builder.obtain(text, 0, text.length, textPaint, blockWidth)
                .setAlignment(alignment)
                .setLineSpacing(0f, 1.1f)
                .build()

            // Check if we fit on this page, taking spacer and layout height into account
            if (yCursor + spacer + layout.height > PAGE_HEIGHT - MARGIN_BOTTOM) {
                // Must draw on next page
                pdfDocument.finishPage(currentPage)
                pageIndex++
                pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex).create()
                currentPage = pdfDocument.startPage(pageInfo)
                canvas = currentPage.canvas

                // Draw page number top-right
                canvas.drawText("$pageIndex.", (PAGE_WIDTH - MARGIN_RIGHT).toFloat(), (MARGIN_TOP - 16).toFloat(), pageNumberPaint)

                yCursor = MARGIN_TOP
            } else {
                yCursor += spacer
            }

            // Draw paragraph
            canvas.save()
            canvas.translate(leftIndent.toFloat(), yCursor.toFloat())
            layout.draw(canvas)
            canvas.restore()

            yCursor += layout.height
        }

        pdfDocument.finishPage(currentPage)
    }
}
