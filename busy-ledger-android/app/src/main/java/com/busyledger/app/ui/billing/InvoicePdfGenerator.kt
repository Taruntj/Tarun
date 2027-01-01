package com.busyledger.app.ui.billing

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.busyledger.app.core.utils.AmountInWords
import com.busyledger.app.data.local.db.CompanyEntity
import com.busyledger.app.data.local.db.InvoiceTemplateConfigEntity
import com.busyledger.app.data.local.db.PartyEntity
import com.busyledger.app.data.local.db.VoucherEntity
import com.busyledger.app.data.local.db.VoucherLineEntity
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class InvoiceTemplateStyle(val id: String, val displayName: String, val subtitle: String) {
    CLASSIC("CLASSIC", "Classic GST", "BUSY / Tally Style"),
    MODERN_ZOHO("MODERN_ZOHO", "Modern Clean", "Zoho Books Style"),
    BOLD_VYAPAR("BOLD_VYAPAR", "Bold Retail", "Vyapar Style"),
    COMPACT("COMPACT", "Compact / Half-A4", "Fast Print Style")
}

object InvoicePdfGenerator {
    // A4 at 300 DPI = 2480 x 3508 px. Using 1240 x 1754 (150 DPI) or 595 x 842 (72pt vector)
    // Android PdfDocument draws vector text/lines crisply at 300 DPI on printer regardless of 595x842 page points.
    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842

    fun generateInvoicePdf(
        context: Context,
        company: CompanyEntity,
        party: PartyEntity,
        voucher: VoucherEntity,
        lines: List<VoucherLineEntity>,
        config: InvoiceTemplateConfigEntity
    ): File {
        val doc = PdfDocument()
        val pageHeight = if (config.templateType == InvoiceTemplateStyle.COMPACT.id) A4_HEIGHT / 2 else A4_HEIGHT
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val accent = runCatching { Color.parseColor(config.accentHex) }.getOrDefault(Color.parseColor("#1E3A8A"))
        val style = InvoiceTemplateStyle.entries.firstOrNull { it.id == config.templateType } ?: InvoiceTemplateStyle.CLASSIC

        drawTemplate(canvas, style, accent, company, party, voucher, lines, config, pageHeight)

        doc.finishPage(page)
        val outDir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val outFile = File(outDir, "${voucher.voucherNo.replace("/", "_")}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    /**
     * BUSY PC-Style Party Identifier Rule:
     * Print ONLY the identifier(s) that the party has provided.
     * Any blank field is completely omitted (never prints empty labels).
     */
    fun buildVisiblePartyIdentifiers(party: PartyEntity, showIdentifiers: Boolean): List<String> {
        if (!showIdentifiers) return emptyList()
        return buildList {
            if (party.gstin.isNotBlank()) add("GSTIN: ${party.gstin.trim()}")
            if (party.pan.isNotBlank()) add("PAN: ${party.pan.trim()}")
            if (party.aadhaar.isNotBlank()) add("Aadhaar: ${party.aadhaar.trim()}")
        }
    }

    private fun drawTemplate(
        canvas: Canvas,
        style: InvoiceTemplateStyle,
        accent: Int,
        company: CompanyEntity,
        party: PartyEntity,
        voucher: VoucherEntity,
        lines: List<VoucherLineEntity>,
        config: InvoiceTemplateConfigEntity,
        pageHeight: Int
    ) {
        val margin = 28f
        val contentWidth = A4_WIDTH - margin * 2
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (style == InvoiceTemplateStyle.BOLD_VYAPAR) Color.WHITE else accent
            textSize = if (style == InvoiceTemplateStyle.COMPACT) 12f else 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = if (style == InvoiceTemplateStyle.COMPACT) 8.5f else 9.5f
        }
        val boldPaint = Paint(bodyPaint).apply {
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(bodyPaint).apply {
            color = Color.parseColor("#475569")
            textSize = if (style == InvoiceTemplateStyle.COMPACT) 7.5f else 8.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
            this.style = Paint.Style.STROKE
        }
        val accentFill = Paint().apply {
            color = accent
            this.style = Paint.Style.FILL
        }

        var y = margin

        // Header style differentiation
        when (style) {
            InvoiceTemplateStyle.MODERN_ZOHO -> {
                canvas.drawRect(0f, 0f, A4_WIDTH.toFloat(), 10f, accentFill)
                y += 6f
            }
            InvoiceTemplateStyle.BOLD_VYAPAR -> {
                canvas.drawRect(margin, y, A4_WIDTH - margin, y + 48f, accentFill)
                canvas.drawText(company.name, margin + 12f, y + 22f, titlePaint)
                val subWhite = Paint(mutedPaint).apply { color = Color.WHITE }
                canvas.drawText("TAX INVOICE • ${voucher.voucherNo}", margin + 12f, y + 38f, subWhite)
                y += 58f
            }
            InvoiceTemplateStyle.CLASSIC, InvoiceTemplateStyle.COMPACT -> {
                if (style == InvoiceTemplateStyle.CLASSIC) {
                    canvas.drawRect(margin, margin, A4_WIDTH - margin, pageHeight - margin, linePaint)
                }
            }
        }

        // Company Logo + Header (for non-Vyapar-banner or extra info)
        if (style != InvoiceTemplateStyle.BOLD_VYAPAR) {
            var textX = margin + 8f
            if (config.showLogo && company.logoPath.isNotBlank() && File(company.logoPath).exists()) {
                val bmp = BitmapFactory.decodeFile(company.logoPath)
                bmp?.let {
                    canvas.drawBitmap(it, null, RectF(margin + 8f, y, margin + 48f, y + 40f), null)
                    textX = margin + 56f
                }
            }
            canvas.drawText(company.name, textX, y + 14f, titlePaint)
            canvas.drawText("${company.address} • ${company.stateName} (${company.stateCode})", textX, y + 27f, mutedPaint)
            val compIds = buildList {
                if (company.gstin.isNotBlank()) add("GSTIN: ${company.gstin}")
                if (company.phone.isNotBlank()) add("Ph: ${company.phone}")
            }.joinToString("  |  ")
            if (compIds.isNotBlank()) canvas.drawText(compIds, textX, y + 39f, mutedPaint)

            val rightBold = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
            val dateStr = SimpleDateFormat("dd-MMM-yyyy", Locale.US).format(Date(voucher.dateEpoch))
            canvas.drawText("TAX INVOICE", A4_WIDTH - margin - 8f, y + 14f, rightBold)
            canvas.drawText("No: ${voucher.voucherNo}", A4_WIDTH - margin - 8f, y + 27f, rightBold)
            canvas.drawText("Date: $dateStr", A4_WIDTH - margin - 8f, y + 39f, Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT })
            y += 50f
        }

        canvas.drawLine(margin, y, A4_WIDTH - margin, y, linePaint)
        y += 14f

        // Bill To + Auto-Hiding Party Identifiers
        canvas.drawText("Bill To:", margin + 8f, y, mutedPaint)
        y += 12f
        canvas.drawText(party.alias.ifBlank { party.name }, margin + 8f, y, boldPaint)
        y += 12f
        if (party.billingAddress.isNotBlank()) {
            canvas.drawText("${party.billingAddress}, ${party.stateName} (${party.stateCode})", margin + 8f, y, bodyPaint)
            y += 12f
        }
        val visibleIds = buildVisiblePartyIdentifiers(party, config.showPartyIdentifiers)
        if (visibleIds.isNotEmpty()) {
            canvas.drawText(visibleIds.joinToString("   •   "), margin + 8f, y, boldPaint)
            y += 12f
        }

        y += 6f
        // Table Header
        val headerBg = Paint().apply { color = Color.parseColor("#F1F5F9") }
        canvas.drawRect(margin + 2f, y, A4_WIDTH - margin - 2f, y + 18f, headerBg)
        canvas.drawText("#  Item / HSN", margin + 8f, y + 12f, boldPaint)
        canvas.drawText("Qty", margin + 250f, y + 12f, boldPaint)
        canvas.drawText("Rate", margin + 305f, y + 12f, boldPaint)
        canvas.drawText("GST%", margin + 370f, y + 12f, boldPaint)
        canvas.drawText("Amount", A4_WIDTH - margin - 52f, y + 12f, boldPaint)
        y += 26f

        lines.forEachIndexed { idx, line ->
            canvas.drawText("${idx + 1}. ${line.itemName} (${line.hsnSac})", margin + 8f, y, bodyPaint)
            canvas.drawText("${line.qty} ${line.unit}", margin + 250f, y, bodyPaint)
            canvas.drawText("%.2f".format(line.rate), margin + 305f, y, bodyPaint)
            canvas.drawText("${line.gstRate.toInt()}%", margin + 370f, y, bodyPaint)
            canvas.drawText("%.2f".format(line.lineTotal), A4_WIDTH - margin - 52f, y, boldPaint)
            y += 15f
        }

        y += 8f
        canvas.drawLine(margin, y, A4_WIDTH - margin, y, linePaint)
        y += 16f

        // Totals + HSN Tax Summary + Amount in Words
        val rightX = A4_WIDTH - margin - 8f
        val rightAlign = Paint(bodyPaint).apply { textAlign = Paint.Align.RIGHT }
        val rightBoldAlign = Paint(titlePaint).apply {
            textAlign = Paint.Align.RIGHT
            color = accent
            textSize = 12f
        }

        canvas.drawText("Taxable Value: ₹ %.2f".format(voucher.subtotal), rightX, y, rightAlign)
        y += 13f
        if (voucher.isInterState) {
            canvas.drawText("IGST: ₹ %.2f".format(voucher.igstTotal), rightX, y, rightAlign)
        } else {
            canvas.drawText("CGST + SGST: ₹ %.2f + ₹ %.2f".format(voucher.cgstTotal, voucher.sgstTotal), rightX, y, rightAlign)
        }
        y += 16f
        canvas.drawText("Grand Total: ₹ %.2f".format(voucher.grandTotal), rightX, y, rightBoldAlign)

        // Amount in words on left
        canvas.drawText("Amount in Words:", margin + 8f, y - 16f, mutedPaint)
        canvas.drawText(AmountInWords.toIndianRupees(voucher.grandTotal), margin + 8f, y - 3f, boldPaint)

        // UPI QR & Bank Details
        y += 22f
        if (config.showUpiQr && company.upiId.isNotBlank() && y + 72f < pageHeight - margin) {
            val upiUri = "upi://pay?pa=${company.upiId}&pn=${company.name}&am=${"%.2f".format(voucher.grandTotal)}&tn=${voucher.voucherNo}&cu=INR"
            generateQrBitmap(upiUri, 128)?.let { qr ->
                canvas.drawBitmap(qr, null, RectF(margin + 8f, y, margin + 68f, y + 60f), null)
                canvas.drawText("Scan to Pay via UPI", margin + 76f, y + 20f, boldPaint)
                canvas.drawText(company.upiId, margin + 76f, y + 34f, mutedPaint)
            }
        }

        if (config.showBankDetails && company.bankAccountNo.isNotBlank() && y + 60f < pageHeight - margin) {
            val bx = margin + 210f
            canvas.drawText("Bank: ${company.bankName}", bx, y + 16f, mutedPaint)
            canvas.drawText("A/C: ${company.bankAccountNo}  |  IFSC: ${company.ifscCode}", bx, y + 29f, mutedPaint)
        }

        if (config.showSignature && y + 60f < pageHeight - margin) {
            val sigPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }
            canvas.drawText("For ${company.name}", rightX, y + 20f, sigPaint)
            canvas.drawText("Authorized Signatory", rightX, y + 52f, Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT })
        }
    }

    private fun generateQrBitmap(content: String, sizePx: Int): Bitmap? = runCatching {
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx)
        Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565).apply {
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
                }
            }
        }
    }.getOrNull()

    fun printPdfWithAndroidPrintManager(context: Context, pdfFile: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(pdfFile.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?
            ) {
                try {
                    FileInputStream(pdfFile).use { input ->
                        FileOutputStream(destination?.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).build())
    }

    fun sharePdf(context: Context, pdfFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdfFile)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Invoice PDF via WhatsApp or Email"))
    }
}
