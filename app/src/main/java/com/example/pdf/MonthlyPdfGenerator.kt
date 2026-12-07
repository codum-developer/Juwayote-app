package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.repository.PeriodReportData
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Générateur de rapports PDF imprimables et partageables nativement sur Android.
 * Inclut obligatoirement :
 * 1. Total des dépenses en FC et total des dépenses en USD ;
 * 2. Qui a dépensé le plus et combien avec toutes les devises additionnées en FC ;
 * 3. Quel produit ou motif a été le plus consommé et combien.
 */
class MonthlyPdfGenerator(private val context: Context) {

    fun generatePdf(report: PeriodReportData, periodTitle: String, usdToCdfRate: Double): File {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // Format A4
        val page = pdfDocument.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F6CBD")
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 12f
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0A4F8C")
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.BLACK
            textSize = 12.5f
        }
        val highlightPaint = Paint().apply {
            color = Color.parseColor("#1B7A43")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val goldPaint = Paint().apply {
            color = Color.parseColor("#B47B00")
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        val nf = NumberFormat.getNumberInstance(Locale.FRANCE)
        val df = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
        var y = 55f
        val left = 45f

        canvas.drawText("JUWAYOTE • Rapport de sorties d'argent", left, y, titlePaint)
        y += 22f
        canvas.drawText(
            "Période : $periodTitle (${df.format(Date(report.startMillis))} - ${df.format(Date(report.endMillis))})",
            left,
            y,
            subtitlePaint
        )
        y += 16f
        canvas.drawText("Taux de référence : 1 USD = ${nf.format(usdToCdfRate)} FC", left, y, subtitlePaint)
        y += 18f
        canvas.drawLine(left, y, 550f, y, linePaint)
        y += 28f

        // 1. Total des dépenses en FC et total des dépenses en USD
        canvas.drawText("1. Totaux des dépenses de la période", left, y, sectionPaint)
        y += 22f
        canvas.drawText("• Total en Franc congolais (FC) : ${nf.format(report.totalCdf)} FC", left + 10f, y, bodyPaint)
        y += 20f
        canvas.drawText("• Total en Dollar américain (USD) : ${nf.format(report.totalUsd)} USD", left + 10f, y, bodyPaint)
        y += 20f
        canvas.drawText(
            "• Total consolidé (toutes devises en FC) : ${nf.format(report.consolidatedTotalCdf)} FC",
            left + 10f,
            y,
            highlightPaint
        )
        y += 32f

        // 2. Qui a dépensé le plus et combien avec toutes les devises additionnées en FC
        canvas.drawText("2. Qui a dépensé le plus", left, y, sectionPaint)
        y += 22f
        val topEntity = report.entityRankings.firstOrNull()
        if (topEntity != null) {
            canvas.drawText("• Entité / Personne en tête : ${topEntity.name}", left + 10f, y, highlightPaint)
            y += 20f
            canvas.drawText(
                "• Détail par devise : ${nf.format(topEntity.totalCdf)} FC + ${nf.format(topEntity.totalUsd)} USD",
                left + 10f,
                y,
                bodyPaint
            )
            y += 20f
            canvas.drawText(
                "• Total toutes devises additionnées en FC : ${nf.format(topEntity.consolidatedInCdf)} FC",
                left + 10f,
                y,
                highlightPaint
            )
        } else {
            canvas.drawText("• Aucune sortie enregistrée sur cette période.", left + 10f, y, bodyPaint)
        }
        y += 32f

        // 3. Quel produit ou motif a été le plus consommé et combien
        canvas.drawText("3. Produit ou motif le plus consommé", left, y, sectionPaint)
        y += 22f
        val topProduct = report.productRankings.firstOrNull()
        if (topProduct != null) {
            canvas.drawText("• Produit / Motif : ${topProduct.name} (${topProduct.count} sortie(s))", left + 10f, y, highlightPaint)
            y += 20f
            canvas.drawText(
                "• Montant consommé : ${nf.format(topProduct.totalCdf)} FC + ${nf.format(topProduct.totalUsd)} USD",
                left + 10f,
                y,
                bodyPaint
            )
            y += 20f
            canvas.drawText(
                "• Total consolidé en FC : ${nf.format(topProduct.consolidatedInCdf)} FC",
                left + 10f,
                y,
                highlightPaint
            )
        } else {
            canvas.drawText("• Aucun produit/motif enregistré sur cette période.", left + 10f, y, bodyPaint)
        }
        y += 32f

        // Mise en avant du jour record
        report.recordDay?.let { rec ->
            canvas.drawLine(left, y, 550f, y, linePaint)
            y += 24f
            canvas.drawText("Jour record de dépenses", left, y, sectionPaint)
            y += 20f
            canvas.drawText(
                "• Date record : ${rec.dayKey} — ${nf.format(rec.consolidatedInCdf)} FC (${nf.format(rec.totalCdf)} FC + ${nf.format(rec.totalUsd)} USD)",
                left + 10f,
                y,
                goldPaint
            )
        }

        canvas.drawText(
            "Généré hors ligne par Juwayote • Karibu RDC • ${df.format(Date())}",
            left,
            805f,
            subtitlePaint
        )

        pdfDocument.finishPage(page)

        val pdfDir = File(context.cacheDir, "pdfs").apply { mkdirs() }
        val file = File(pdfDir, "Juwayote_Rapport_${System.currentTimeMillis()}.pdf")
        FileOutputStream(file).use { out -> pdfDocument.writeTo(out) }
        pdfDocument.close()
        return file
    }

    /**
     * Déclenche le menu natif Partager d'Android pour choisir Imprimer, Enregistrer ou Envoyer le PDF.
     */
    fun sharePdf(file: File) {
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Rapport mensuel Juwayote (PDF)")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Partager ou Imprimer le rapport PDF")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    /**
     * Ouvre directement la file d'impression système Android (« Imprimer »).
     */
    fun printPdfDirectly(activityContext: Context, file: File) {
        val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback
            ) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback.onWriteFailed(e.message)
                }
            }
        }
        printManager.print("Rapport_Juwayote", adapter, null)
    }
}
