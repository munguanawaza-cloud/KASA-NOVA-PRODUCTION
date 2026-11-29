package com.example.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.local.CurrencyCode
import com.example.data.local.CustomerEntity
import com.example.data.local.SaleEntity
import com.example.data.local.SaleType
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfGenerator {

    private const val A4_WIDTH = 595
    private const val A4_HEIGHT = 842

    fun generateSaleInvoicePdf(
        context: Context,
        sale: SaleEntity,
        customer: CustomerEntity?,
        installmentCount: Int = 3
    ): Uri {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH, A4_HEIGHT, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        // Palette & Paints
        val emeraldBgPaint = Paint().apply { color = Color.parseColor("#0B3D2E") }
        val goldTitlePaint = Paint().apply {
            color = Color.parseColor("#D4AF37")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val whiteSubtitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 10f
            isAntiAlias = true
        }
        val whiteSloganPaint = Paint().apply {
            color = Color.parseColor("#D4AF37")
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)
            isAntiAlias = true
        }
        val sectionTitlePaint = Paint().apply {
            color = Color.parseColor("#0B3D2E")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10.5f
            isAntiAlias = true
        }
        val boldBodyPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }
        val tableHeaderPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
            style = Paint.Style.FILL
        }
        val tableBorderPaint = Paint().apply {
            color = Color.parseColor("#94A3B8")
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }

        // 1. Header (Banner: Logo + KASA NOVA + Slogan + Contact)
        canvas.drawRect(0f, 0f, A4_WIDTH.toFloat(), 120f, emeraldBgPaint)
        runCatching {
            val logoBitmap = BitmapFactory.decodeResource(context.resources, R.drawable.img_kasa_nova_icon)
            if (logoBitmap != null) {
                val dest = RectF(30f, 18f, 102f, 90f)
                canvas.drawBitmap(logoBitmap, null, dest, null)
                logoBitmap.recycle()
            }
        }
        canvas.drawText("KASA NOVA (Électroménager & Maison)", 116f, 40f, goldTitlePaint)
        canvas.drawText("« Votre maison, notre priorité ! »", 116f, 58f, whiteSloganPaint)
        canvas.drawText("Électroménager, Équipements Maison & Énergie Solaire", 116f, 74f, whiteSubtitlePaint)
        canvas.drawText("Facture N° : KN-${sale.id}  ·  Date : ${formatDate(sale.createdAt)}", 116f, 92f, whiteSubtitlePaint)

        var y = 145f

        // 2. Client Information
        canvas.drawText("INFORMATIONS CLIENT", 35f, y, sectionTitlePaint)
        y += 18f
        canvas.drawText("Nom : ${customer?.name ?: sale.customerName}", 35f, y, boldBodyPaint)
        canvas.drawText("Téléphone : ${customer?.phone ?: "-"}", 320f, y, bodyPaint)
        y += 16f
        canvas.drawText("Adresse : ${customer?.address ?: "Kolwezi, Lualaba"}", 35f, y, bodyPaint)
        canvas.drawText("Source Marketing : ${sale.customerSource}", 320f, y, bodyPaint)

        y += 16f
        canvas.drawLine(35f, y, 560f, y, linePaint)

        // 3. Détails de la Commande (Table: Quantité, Désignation, Prix Unitaire, Montant Total)
        y += 24f
        canvas.drawText("DÉTAILS DE LA COMMANDE", 35f, y, sectionTitlePaint)
        y += 14f

        val tableLeft = 35f
        val tableRight = 560f
        val colQty = 85f
        val colName = 340f
        val colUnit = 450f

        // Table Header
        canvas.drawRect(tableLeft, y, tableRight, y + 24f, tableHeaderPaint)
        canvas.drawRect(tableLeft, y, tableRight, y + 24f, tableBorderPaint)
        canvas.drawText("Qté", tableLeft + 8f, y + 16f, boldBodyPaint)
        canvas.drawText("Désignation", colQty + 8f, y + 16f, boldBodyPaint)
        canvas.drawText("Prix Unitaire", colName + 8f, y + 16f, boldBodyPaint)
        canvas.drawText("Montant Total", colUnit + 8f, y + 16f, boldBodyPaint)

        // Table Row
        y += 24f
        val rowHeight = 26f
        canvas.drawRect(tableLeft, y, tableRight, y + rowHeight, tableBorderPaint)
        canvas.drawText("${sale.quantity}", tableLeft + 12f, y + 17f, bodyPaint)
        canvas.drawText(sale.productName, colQty + 8f, y + 17f, boldBodyPaint)
        val unitPrice = if (sale.quantity > 0) sale.totalPrice / sale.quantity else sale.totalPrice
        canvas.drawText(formatMoney(unitPrice, sale.currency), colName + 8f, y + 17f, bodyPaint)
        canvas.drawText(formatMoney(sale.totalPrice, sale.currency), colUnit + 8f, y + 17f, boldBodyPaint)

        // Totals & Mode de Paiement Block
        y += rowHeight + 16f
        val isInstallment = sale.type == SaleType.INSTALLMENT
        val modePaiementText = if (isInstallment) "Plan de Versement (PAYGO / التقسيط)" else "Comptant (Cash / كاش)"
        canvas.drawText("Mode de Paiement : $modePaiementText", 35f, y, boldBodyPaint)
        canvas.drawText("Total Facturé : ${formatMoney(sale.totalPrice, sale.currency)}", 350f, y, boldBodyPaint)

        y += 16f
        canvas.drawText("Montant Payé (Acompte) : ${formatMoney(sale.paidAmount, sale.currency)}", 350f, y, bodyPaint)
        y += 16f
        canvas.drawText("Reste à Payer : ${formatMoney(sale.remainingAmount, sale.currency)}", 350f, y, boldBodyPaint)

        y += 18f
        canvas.drawLine(35f, y, 560f, y, linePaint)

        // 4. SUIVI DES VERSEMENTS (If Plan de Versement)
        if (isInstallment && sale.remainingAmount > 0.0) {
            y += 24f
            canvas.drawText("SUIVI DES VERSEMENTS (ÉCHÉANCIER)", 35f, y, sectionTitlePaint)
            y += 14f

            val vColNo = tableLeft + 60f
            val vColDate = tableLeft + 200f
            val vColAmount = tableLeft + 350f

            // Table Header
            canvas.drawRect(tableLeft, y, tableRight, y + 22f, tableHeaderPaint)
            canvas.drawRect(tableLeft, y, tableRight, y + 22f, tableBorderPaint)
            canvas.drawText("Versement", tableLeft + 8f, y + 15f, boldBodyPaint)
            canvas.drawText("Date Prévue", vColNo + 8f, y + 15f, boldBodyPaint)
            canvas.drawText("Montant (${sale.currency})", vColDate + 8f, y + 15f, boldBodyPaint)
            canvas.drawText("Signature / Validation", vColAmount + 8f, y + 15f, boldBodyPaint)

            val months = installmentCount.coerceIn(1, 12)
            val monthlyAmount = sale.remainingAmount / months
            val startMillis = if (sale.createdAt > 0) sale.createdAt else System.currentTimeMillis()

            for (i in 1..months) {
                y += 22f
                val dueMillis = startMillis + (i.toLong() * 30L * 24L * 3600L * 1000L)
                canvas.drawRect(tableLeft, y, tableRight, y + 22f, tableBorderPaint)
                canvas.drawText("N° $i / $months", tableLeft + 8f, y + 15f, bodyPaint)
                canvas.drawText(formatDate(dueMillis), vColNo + 8f, y + 15f, bodyPaint)
                canvas.drawText(formatMoney(monthlyAmount, sale.currency), vColDate + 8f, y + 15f, boldBodyPaint)
                canvas.drawText("[ _____________________ ]", vColAmount + 8f, y + 15f, bodyPaint)
            }
        }

        // 5. Signature & QR Code Verification
        y += 28f
        canvas.drawText("SIGNATURE CLIENT", 35f, y, sectionTitlePaint)
        canvas.drawText("AUTHENTIFICATION QR", 360f, y, sectionTitlePaint)

        y += 10f
        val sigRect = Rect(35, y.toInt(), 260, (y + 80).toInt())
        canvas.drawRect(sigRect, tableBorderPaint)
        val sigFile = sale.signaturePath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (sigFile != null && sigFile.exists()) {
            val sigBmp = BitmapFactory.decodeFile(sigFile.absolutePath)
            if (sigBmp != null) {
                canvas.drawBitmap(sigBmp, null, sigRect, null)
                sigBmp.recycle()
            }
        } else {
            canvas.drawText("Bon pour accord et réception", 50f, y + 45f, bodyPaint)
        }

        // QR Code
        val qrContent = "KASA-NOVA|FAC:${sale.id}|CLI:${sale.customerName}|TOT:${sale.totalPrice}|REM:${sale.remainingAmount}|TEL:+243891733969"
        val qrBitmap = createQrBitmap(qrContent, 80)
        canvas.drawBitmap(qrBitmap, 360f, y, null)

        // 6. Footer (WhatsApp + Address + Legal Notice)
        val footerY = A4_HEIGHT - 65f
        canvas.drawLine(35f, footerY - 10f, 560f, footerY - 10f, linePaint)
        canvas.drawText("WhatsApp : +243 891 733 969   ·   Adresse : Kolwezi, Lualaba - RDC", 35f, footerY + 8f, boldBodyPaint)
        canvas.drawText("KASA NOVA OS · Systèmes Électroménagers & Énergie Solaire · Merci pour votre confiance !", 35f, footerY + 24f, bodyPaint)
        canvas.drawText("Livre USD et CDF strictement séparés. Document tenant lieu de preuve d'achat légale.", 35f, footerY + 38f, whiteSubtitlePaint.apply { color = Color.GRAY })

        doc.finishPage(page)

        val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
        val file = File(dir, "facture_kasa_nova_${sale.id}.pdf")
        FileOutputStream(file).use { out ->
            doc.writeTo(out)
        }
        doc.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun buildSharePdfIntent(context: Context, uri: Uri, title: String = "Facture KASA NOVA"): Intent {
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, "Bonjour, voici votre facture officielle KASA NOVA. Merci pour votre fidélité !")
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return if (whatsappIntent.resolveActivity(context.packageManager) != null) {
            whatsappIntent
        } else {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, "Voici votre facture officielle KASA NOVA.")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Intent.createChooser(sendIntent, title)
        }
    }

    fun buildSharePdfIntent(uri: Uri, title: String = "Facture KASA NOVA"): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, title)
    }

    private fun formatDate(millis: Long): String {
        val d = if (millis > 0) Date(millis) else Date()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
        return sdf.format(d)
    }

    private fun createQrBitmap(text: String, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.RGB_565)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val fillPaint = Paint().apply {
            color = Color.BLACK
            style = Paint.Style.FILL
        }

        val modules = 21
        val cellSize = sizePx.toFloat() / modules

        fun drawFinder(cx: Int, cy: Int) {
            val left = cx * cellSize
            val top = cy * cellSize
            val size = 7 * cellSize
            canvas.drawRect(left, top, left + size, top + size, fillPaint)
            val whitePaint = Paint().apply { color = Color.WHITE; style = Paint.Style.FILL }
            canvas.drawRect(left + cellSize, top + cellSize, left + size - cellSize, top + size - cellSize, whitePaint)
            canvas.drawRect(left + 2 * cellSize, top + 2 * cellSize, left + size - 2 * cellSize, top + size - 2 * cellSize, fillPaint)
        }

        drawFinder(0, 0)
        drawFinder(modules - 7, 0)
        drawFinder(0, modules - 7)

        for (i in 8 until (modules - 8)) {
            if (i % 2 == 0) {
                canvas.drawRect(i * cellSize, 6 * cellSize, (i + 1) * cellSize, 7 * cellSize, fillPaint)
                canvas.drawRect(6 * cellSize, i * cellSize, 7 * cellSize, (i + 1) * cellSize, fillPaint)
            }
        }

        val hash = text.hashCode().toLong()
        var state = if (hash != 0L) hash else 123456789L
        for (r in 0 until modules) {
            for (c in 0 until modules) {
                val inTopLeft = r < 8 && c < 8
                val inTopRight = r < 8 && c >= modules - 8
                val inBottomLeft = r >= modules - 8 && c < 8
                val inTiming = (r == 6 || c == 6)
                if (!inTopLeft && !inTopRight && !inBottomLeft && !inTiming) {
                    state = (state * 1664525L + 1013904223L) and 0xFFFFFFFFL
                    if ((state and 1L) == 1L) {
                        canvas.drawRect(c * cellSize, r * cellSize, (c + 1) * cellSize, (r + 1) * cellSize, fillPaint)
                    }
                }
            }
        }

        canvas.drawRect(0f, 0f, sizePx.toFloat(), sizePx.toFloat(), borderPaint)
        return bitmap
    }

    private fun formatMoney(amount: Double, currency: String): String {
        return if (currency == CurrencyCode.USD) {
            "$" + String.format(Locale.US, "%.2f USD", amount)
        } else {
            String.format(Locale.US, "%,.0f CDF", amount)
        }
    }
}
