package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.model.Order
import com.example.domain.model.PaymentMethod
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object OrderReceiptExporter {

    fun formatReceiptText(order: Order): String = buildString {
        appendLine("==============================")
        appendLine("CRYPTY • REÇU DE COMMANDE")
        appendLine("Likasi, Haut-Katanga (RDC)")
        appendLine("==============================")
        appendLine("Référence : ${order.reference}")
        appendLine("Date : ${Formatters.formatDateTime(order.createdAtEpochMs)}")
        appendLine("Restaurant : ${order.restaurantName}")
        appendLine("Statut commande : ${order.orderStatus.labelFr}")
        appendLine("Statut paiement : ${order.paymentStatus.labelFr} (${order.paymentMethod.labelFr})")
        if (!order.scheduledSlotLabel.isNullOrBlank()) {
            appendLine("Créneau livraison : ${order.scheduledSlotLabel}")
        }
        appendLine("------------------------------")
        appendLine("ARTICLES :")
        order.items.forEach { item ->
            appendLine("• ${item.quantity}x ${item.mealName} — ${Formatters.formatCdf(item.unitPriceCdf * item.quantity)}")
            if (item.optionsSummary.isNotBlank()) {
                appendLine("  Options : ${item.optionsSummary}")
            }
            if (item.specialInstructions.isNotBlank()) {
                appendLine("  Note : ${item.specialInstructions}")
            }
        }
        appendLine("------------------------------")
        appendLine("Sous-total : ${Formatters.formatCdf(order.subtotalCdf)}")
        appendLine("Livraison (${order.deliveryAddress.neighborhood}) : ${Formatters.formatCdf(order.deliveryFeeCdf)}")
        if (order.serviceFeeCdf > 0L) {
            appendLine("Frais de service : ${Formatters.formatCdf(order.serviceFeeCdf)}")
        }
        if (order.discountCdf > 0L) {
            appendLine("Réduction (${order.promoCode ?: "Promo"}) : -${Formatters.formatCdf(order.discountCdf)}")
        }
        appendLine("TOTAL : ${Formatters.formatCdf(order.totalCdf)}")
        if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY && order.cashTenderedCdf != null) {
            val change = (order.cashTenderedCdf - order.totalCdf).coerceAtLeast(0L)
            appendLine("Billet prévu : ${Formatters.formatCdf(order.cashTenderedCdf)} (monnaie : ${Formatters.formatCdf(change)})")
        }
        appendLine("------------------------------")
        appendLine("ADRESSE DE LIVRAISON :")
        appendLine(order.deliveryAddress.formattedSummary())
        if (order.deliveryAddress.instructions.isNotBlank()) {
            appendLine("Instructions : ${order.deliveryAddress.instructions}")
        }
        appendLine("Contact : ${order.contactPhone}")
        appendLine("==============================")
        appendLine("Merci d'avoir commandé avec CRYPTY !")
    }

    fun generateReceiptPdf(context: Context, order: Order): Result<File> = runCatching {
        val dir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val safeRef = order.reference.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val file = File(dir, "recu_${safeRef}.pdf")

        val nativeSuccess = runCatching {
            writeWithAndroidPdfDocument(file, order)
        }.isSuccess

        if (!nativeSuccess) {
            writeFallbackPdf14(file, order)
        }
        file
    }

    private fun writeWithAndroidPdfDocument(file: File, order: Order) {
        val document = PdfDocument()
        try {
            val pageWidth = 595
            val pageHeight = 842
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val page = document.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            val headerBgPaint = Paint().apply {
                color = Color.parseColor("#FF6B00")
                style = Paint.Style.FILL
            }
            val titlePaint = Paint().apply {
                color = Color.WHITE
                textSize = 22f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val subHeaderPaint = Paint().apply {
                color = Color.parseColor("#FFF2E8")
                textSize = 12f
                isAntiAlias = true
            }
            val sectionPaint = Paint().apply {
                color = Color.parseColor("#1C1D22")
                textSize = 14f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.parseColor("#2E3138")
                textSize = 12f
                isAntiAlias = true
            }
            val mutedPaint = Paint().apply {
                color = Color.parseColor("#666B75")
                textSize = 11f
                isAntiAlias = true
            }
            val orangeBoldPaint = Paint().apply {
                color = Color.parseColor("#FF6B00")
                textSize = 15f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#E3E6EC")
                strokeWidth = 1.5f
            }

            // Top orange banner
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 96f, headerBgPaint)
            canvas.drawText("CRYPTY • Reçu de commande", 36f, 44f, titlePaint)
            canvas.drawText("Likasi, RDC • Service livraison direct", 36f, 68f, subHeaderPaint)

            var y = 128f
            val left = 36f
            val right = pageWidth - 36f

            canvas.drawText("Référence : ${order.reference}", left, y, sectionPaint)
            y += 20f
            canvas.drawText("Date : ${Formatters.formatDateTime(order.createdAtEpochMs)}", left, y, bodyPaint)
            y += 18f
            canvas.drawText("Restaurant : ${order.restaurantName}", left, y, bodyPaint)
            y += 18f
            canvas.drawText("Statut : ${order.orderStatus.labelFr}  •  Paiement : ${order.paymentStatus.labelFr}", left, y, bodyPaint)
            if (!order.scheduledSlotLabel.isNullOrBlank()) {
                y += 18f
                canvas.drawText("Créneau demandé : ${order.scheduledSlotLabel}", left, y, bodyPaint)
            }

            y += 16f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 24f

            canvas.drawText("Détail des plats", left, y, sectionPaint)
            y += 22f

            for (item in order.items) {
                val lineTotal = Formatters.formatCdf(item.unitPriceCdf * item.quantity)
                canvas.drawText("${item.quantity}x ${item.mealName}", left, y, bodyPaint)
                val priceWidth = bodyPaint.measureText(lineTotal)
                canvas.drawText(lineTotal, right - priceWidth, y, bodyPaint)
                y += 16f
                if (item.optionsSummary.isNotBlank()) {
                    canvas.drawText("   Options : ${item.optionsSummary.take(78)}", left, y, mutedPaint)
                    y += 15f
                }
                if (item.specialInstructions.isNotBlank()) {
                    canvas.drawText("   Note : ${item.specialInstructions.take(78)}", left, y, mutedPaint)
                    y += 15f
                }
                if (y > pageHeight - 180f) break
            }

            y += 8f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 22f

            fun drawSummaryRow(label: String, value: String, paint: Paint = bodyPaint) {
                canvas.drawText(label, left, y, paint)
                val w = paint.measureText(value)
                canvas.drawText(value, right - w, y, paint)
                y += 18f
            }

            drawSummaryRow("Sous-total", Formatters.formatCdf(order.subtotalCdf))
            drawSummaryRow("Livraison (${order.deliveryAddress.neighborhood})", Formatters.formatCdf(order.deliveryFeeCdf))
            if (order.serviceFeeCdf > 0L) {
                drawSummaryRow("Frais de service", Formatters.formatCdf(order.serviceFeeCdf))
            }
            if (order.discountCdf > 0L) {
                drawSummaryRow("Réduction (${order.promoCode ?: "Promo"})", "-${Formatters.formatCdf(order.discountCdf)}")
            }
            y += 4f
            drawSummaryRow("TOTAL", Formatters.formatCdf(order.totalCdf), orangeBoldPaint)

            canvas.drawText("Mode de paiement : ${order.paymentMethod.labelFr}", left, y, bodyPaint)
            y += 18f
            if (order.paymentMethod == PaymentMethod.CASH_ON_DELIVERY && order.cashTenderedCdf != null) {
                val change = (order.cashTenderedCdf - order.totalCdf).coerceAtLeast(0L)
                canvas.drawText(
                    "Billet prévu : ${Formatters.formatCdf(order.cashTenderedCdf)} (monnaie à préparer : ${Formatters.formatCdf(change)})",
                    left,
                    y,
                    bodyPaint
                )
                y += 18f
            }

            y += 10f
            canvas.drawLine(left, y, right, y, linePaint)
            y += 22f
            canvas.drawText("Adresse de livraison (Likasi)", left, y, sectionPaint)
            y += 18f
            canvas.drawText(order.deliveryAddress.formattedSummary().take(85), left, y, bodyPaint)
            y += 16f
            if (order.deliveryAddress.instructions.isNotBlank()) {
                canvas.drawText("Instructions : ${order.deliveryAddress.instructions.take(78)}", left, y, bodyPaint)
                y += 16f
            }
            canvas.drawText("Contact : ${order.contactPhone}", left, y, mutedPaint)

            canvas.drawText(
                "Merci pour votre confiance — CRYPTY Likasi",
                left,
                pageHeight - 36f,
                mutedPaint
            )

            document.finishPage(page)
            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
        } finally {
            runCatching { document.close() }
        }
    }

    private fun writeFallbackPdf14(file: File, order: Order) {
        val lines = formatReceiptText(order).lines().take(42)
        val contentStream = buildString {
            appendLine("BT")
            appendLine("/F1 11 Tf")
            var y = 780
            for (line in lines) {
                val escaped = line
                    .replace("\\", "\\\\")
                    .replace("(", "\\(")
                    .replace(")", "\\)")
                    .replace("•", "-")
                appendLine("1 0 0 1 40 $y Tm ($escaped) Tj")
                y -= 16
            }
            appendLine("ET")
        }
        val streamBytes = contentStream.toByteArray(Charsets.ISO_8859_1)
        val objects = listOf(
            "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n",
            "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n",
            "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 4 0 R >> >> /Contents 5 0 R >>\nendobj\n",
            "4 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n",
            "5 0 obj\n<< /Length ${streamBytes.size} >>\nstream\n$contentStream\nendstream\nendobj\n"
        )
        val pdfBytes = buildString {
            append("%PDF-1.4\n")
            val offsets = mutableListOf(0)
            for (obj in objects) {
                offsets += length
                append(obj)
            }
            val xrefOffset = length
            append("xref\n")
            append("0 ${objects.size + 1}\n")
            append("0000000000 65535 f \n")
            for (i in 1..objects.size) {
                append(String.format(Locale.US, "%010d 00000 n \n", offsets[i]))
            }
            append("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\n")
            append("startxref\n$xrefOffset\n%%EOF\n")
        }.toByteArray(Charsets.ISO_8859_1)
        FileOutputStream(file).use { it.write(pdfBytes) }
    }

    fun shareReceiptText(context: Context, order: Order): Result<Unit> = runCatching {
        val text = formatReceiptText(order)
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Reçu CRYPTY ${order.reference}")
            putExtra(Intent.EXTRA_TEXT, text)
            `package` = "com.whatsapp"
        }
        val launchedWhatsApp = try {
            context.startActivity(whatsappIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
        if (!launchedWhatsApp) {
            val generic = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Reçu CRYPTY ${order.reference}")
                putExtra(Intent.EXTRA_TEXT, text)
            }
            val chooser = Intent.createChooser(generic, "Partager le reçu ${order.reference}")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(chooser)
        }
    }

    fun shareOrExportReceiptPdf(context: Context, order: Order): Result<File> = runCatching {
        val file = generateReceiptPdf(context, order).getOrThrow()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, "Reçu CRYPTY ${order.reference}")
            putExtra(Intent.EXTRA_TEXT, "Voici votre reçu PDF pour la commande ${order.reference}.")
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Exporter ou partager le reçu PDF")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
        file
    }
}
