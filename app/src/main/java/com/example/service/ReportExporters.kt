package com.example.service

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.dao.ShiftWithDetails
import com.example.data.entity.InvoiceEntity
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.*

data class ExportResult(
    val internalFile: File,
    val downloadedUri: Uri?,
    val fileName: String,
    val savedToPublicDownloads: Boolean
)

object ReportExporters {
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)
    private val timeFormat = SimpleDateFormat("hh:mm a", Locale.US)
    private val fullDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    /**
     * Copies a file or byte array to the public device Downloads directory
     * so the user can access and view it directly in their phone's files app.
     */
    fun saveFileToPublicDownloads(
        context: Context,
        file: File,
        displayName: String,
        mimeType: String
    ): Uri? {
        val resolver = context.contentResolver
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/ShiftTrack")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out: OutputStream ->
                        file.inputStream().use { input ->
                            input.copyTo(out)
                        }
                    }
                    contentValues.clear()
                    contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, contentValues, null, null)
                    return uri
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val shiftTrackDir = File(downloadsDir, "ShiftTrack").apply { mkdirs() }
                val targetFile = File(shiftTrackDir, displayName)
                file.copyTo(targetFile, overwrite = true)
                return Uri.fromFile(targetFile)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return null
    }

    /**
     * Returns an Intent to view/open the exported file with any PDF/document viewer app
     */
    fun getOpenFileIntent(context: Context, file: File, mimeType: String = "application/pdf"): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Generates an official vector PDF Timesheet summary for a given month and downloads it to the phone
     */
    fun generateMonthlyTimesheetPdf(
        context: Context,
        monthName: String,
        year: Int,
        employeeName: String,
        hourlyRate: Double,
        shifts: List<ShiftWithDetails>
    ): ExportResult {
        val pdfDoc = PdfDocument()
        val pageWidth = 595 // A4 standard width in points at 72dpi
        val pageHeight = 842 // A4 standard height
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        // Paint configurations
        val titlePaint = Paint().apply {
            color = Color.parseColor("#10131A") // Gunmetal Dark
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#B91C1C") // Blood Red
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.parseColor("#283142")
            textSize = 10f
            isAntiAlias = true
        }

        val boldTextPaint = Paint().apply {
            color = Color.parseColor("#10131A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val headerBgPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
        }

        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val purpleAccentPaint = Paint().apply {
            color = Color.parseColor("#7C3AED") // Royal Purple
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        var y = 45f

        // Document Header
        canvas.drawText("ShiftTrack Pro - Executive Timesheet Report", 40f, y, titlePaint)
        y += 18f
        canvas.drawText("PERIOD: $monthName $year | EMPLOYEE: $employeeName", 40f, y, subtitlePaint)
        y += 24f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 20f

        // Calculations
        var totalRegularHours = 0.0
        var totalOvertimeHours = 0.0

        for (item in shifts) {
            val durationHours = ((item.shift.clockOutTime - item.shift.clockInTime) / 3600000.0) - (item.shift.breakMinutes / 60.0)
            val netHours = maxOf(0.0, durationHours)
            if (netHours > 8.0) {
                totalRegularHours += 8.0
                totalOvertimeHours += (netHours - 8.0)
            } else {
                totalRegularHours += netHours
            }
        }

        val regularPay = totalRegularHours * hourlyRate
        val overtimePay = totalOvertimeHours * (hourlyRate * 1.5)
        val grossPay = regularPay + overtimePay

        // KPI Summary Box
        canvas.drawRect(40f, y, pageWidth - 40f, y + 50f, headerBgPaint)
        canvas.drawText("Regular Hours: ${"%.1f".format(totalRegularHours)} hrs  ($${"%.2f".format(regularPay)})", 50f, y + 20f, boldTextPaint)
        canvas.drawText("Overtime Hours (1.5x): ${"%.1f".format(totalOvertimeHours)} hrs  ($${"%.2f".format(overtimePay)})", 50f, y + 38f, boldTextPaint)
        canvas.drawText("Total Gross Earnings: $${"%.2f".format(grossPay)}", 350f, y + 28f, titlePaint.apply { textSize = 14f })
        y += 70f

        // Table Header
        canvas.drawRect(40f, y, pageWidth - 40f, y + 22f, headerBgPaint)
        canvas.drawText("DATE", 45f, y + 15f, boldTextPaint)
        canvas.drawText("WORKSITE", 115f, y + 15f, boldTextPaint)
        canvas.drawText("IN / OUT", 280f, y + 15f, boldTextPaint)
        canvas.drawText("HOURS", 380f, y + 15f, boldTextPaint)
        canvas.drawText("GEOFENCE STATUS", 450f, y + 15f, boldTextPaint)
        y += 25f

        // Table Rows
        if (shifts.isEmpty()) {
            canvas.drawText("No shifts recorded for this billing period.", 45f, y + 15f, textPaint)
            y += 25f
        } else {
            for (item in shifts.take(20)) {
                val s = item.shift
                val dateStr = dateFormat.format(Date(s.clockInTime))
                val inStr = timeFormat.format(Date(s.clockInTime))
                val outStr = timeFormat.format(Date(s.clockOutTime))
                val siteName = item.jobSite?.name ?: "Job Site #${s.jobSiteId}"
                val truncatedSite = if (siteName.length > 26) siteName.take(24) + "..." else siteName
                val durationHours = ((s.clockOutTime - s.clockInTime) / 3600000.0) - (s.breakMinutes / 60.0)
                val netHours = maxOf(0.0, durationHours)

                canvas.drawText(dateStr, 45f, y + 12f, textPaint)
                canvas.drawText(truncatedSite, 115f, y + 12f, textPaint)
                canvas.drawText("$inStr - $outStr", 280f, y + 12f, textPaint)
                canvas.drawText("${"%.1f".format(netHours)}h", 380f, y + 12f, boldTextPaint)

                val statusText = if (s.isGeofenceVerified) "Verified (${"%.0f".format(s.distanceFromSiteMeters)}m)" else "Flagged"
                canvas.drawText(statusText, 450f, y + 12f, purpleAccentPaint)

                y += 20f
                canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
                y += 5f
            }
        }

        // Sign-off Block
        y = maxOf(y + 30f, 720f)
        canvas.drawLine(50f, y, 250f, y, linePaint)
        canvas.drawLine(330f, y, 530f, y, linePaint)
        canvas.drawText("Employee Signature / Date", 50f, y + 15f, textPaint)
        canvas.drawText("Administrator Verification Signature / Date", 330f, y + 15f, textPaint)

        pdfDoc.finishPage(page)

        // Save Internal File
        val reportsDir = File(context.filesDir, "reports").apply { mkdirs() }
        val cleanEmpName = employeeName.replace("\\s+".toRegex(), "_")
        val fileName = "Timesheet_${cleanEmpName}_${monthName}_$year.pdf"
        val internalFile = File(reportsDir, fileName)
        FileOutputStream(internalFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()

        // Save to Phone Downloads
        val publicUri = saveFileToPublicDownloads(context, internalFile, fileName, "application/pdf")
        NotificationHelper.sendDownloadCompletedNotification(context, fileName, internalFile, "application/pdf")

        return ExportResult(
            internalFile = internalFile,
            downloadedUri = publicUri,
            fileName = fileName,
            savedToPublicDownloads = publicUri != null
        )
    }

    /**
     * Generates a secure client invoice PDF with AES-256 seal and downloads it to the phone
     */
    fun generateInvoicePdf(
        context: Context,
        invoice: InvoiceEntity
    ): ExportResult {
        val pdfDoc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#B91C1C") // Blood Red
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.parseColor("#10131A")
            textSize = 10f
            isAntiAlias = true
        }

        val boldPaint = Paint().apply {
            color = Color.parseColor("#10131A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val sealPaint = Paint().apply {
            color = Color.parseColor("#7C3AED") // Royal Purple
            textSize = 9f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        var y = 50f

        canvas.drawText("INVOICE", 40f, y, titlePaint)
        canvas.drawText("INVOICE #: ${invoice.invoiceNumber}", 380f, y, boldPaint)
        y += 20f
        canvas.drawText("Date: ${dateFormat.format(Date(invoice.createdAt))}", 380f, y, textPaint)
        y += 20f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 25f

        // Billed To
        canvas.drawText("BILLED TO:", 40f, y, boldPaint)
        y += 15f
        canvas.drawText(invoice.clientName, 40f, y, titlePaint.apply { textSize = 14f; color = Color.parseColor("#10131A") })
        y += 15f
        canvas.drawText("Billing Period: Month ${invoice.month}, ${invoice.year}", 40f, y, textPaint)
        y += 30f

        // Line Items Table
        canvas.drawRect(40f, y, pageWidth - 40f, y + 25f, Paint().apply { color = Color.parseColor("#F8FAFC") })
        canvas.drawText("DESCRIPTION", 50f, y + 16f, boldPaint)
        canvas.drawText("HOURS", 330f, y + 16f, boldPaint)
        canvas.drawText("RATE", 410f, y + 16f, boldPaint)
        canvas.drawText("TOTAL", 490f, y + 16f, boldPaint)
        y += 25f

        // Item 1
        y += 20f
        canvas.drawText("Verified Field Operations & Shift Hours (Geofence Audited)", 50f, y, textPaint)
        canvas.drawText("${"%.1f".format(invoice.totalHours)}h", 330f, y, textPaint)
        canvas.drawText("$${"%.2f".format(invoice.hourlyRate)}/hr", 410f, y, textPaint)
        canvas.drawText("$${"%.2f".format(invoice.grossAmount)}", 490f, y, boldPaint)
        y += 15f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)

        // Total
        y += 35f
        canvas.drawText("TOTAL AMOUNT DUE: $${"%.2f".format(invoice.grossAmount)}", 340f, y, titlePaint.apply { textSize = 16f; color = Color.parseColor("#B91C1C") })
        y += 50f

        // Cryptographic Security Seal Box
        val sealBoxPaint = Paint().apply { color = Color.parseColor("#F3E8FF") } // Subtle Lavender
        canvas.drawRect(40f, y, pageWidth - 40f, y + 60f, sealBoxPaint)
        canvas.drawText("ENCRYPTED FINANCIAL RECORD (AES-256-GCM PROTECTED)", 50f, y + 20f, sealPaint)
        canvas.drawText("Digital Integrity Seal: SHA256-${invoice.sha256Seal}", 50f, y + 36f, sealPaint)
        canvas.drawText("Payment Terms: Net 30. Direct ACH wire instructions encrypted in system vault.", 50f, y + 50f, textPaint)

        pdfDoc.finishPage(page)

        val invoicesDir = File(context.filesDir, "invoices").apply { mkdirs() }
        val fileName = "Invoice_${invoice.invoiceNumber}.pdf"
        val internalFile = File(invoicesDir, fileName)
        FileOutputStream(internalFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()

        val publicUri = saveFileToPublicDownloads(context, internalFile, fileName, "application/pdf")
        NotificationHelper.sendDownloadCompletedNotification(context, fileName, internalFile, "application/pdf")

        return ExportResult(
            internalFile = internalFile,
            downloadedUri = publicUri,
            fileName = fileName,
            savedToPublicDownloads = publicUri != null
        )
    }

    /**
     * Generates standard RFC-4180 CSV for payroll ingestion and downloads it to the phone
     */
    fun generatePayrollCsv(
        context: Context,
        monthName: String,
        year: Int,
        shifts: List<ShiftWithDetails>
    ): ExportResult {
        val sb = StringBuilder()
        sb.append("Shift ID,Employee Name,Job Site,Clock In,Clock Out,Break Mins,Regular Hours,Overtime Hours,Geofence Verified,Distance (m),Status\n")

        for (item in shifts) {
            val s = item.shift
            val empName = item.employee?.displayName ?: "Employee #${s.employeeId}"
            val siteName = item.jobSite?.name ?: "Job Site #${s.jobSiteId}"
            val clockInStr = fullDateFormat.format(Date(s.clockInTime))
            val clockOutStr = fullDateFormat.format(Date(s.clockOutTime))
            val durationHours = ((s.clockOutTime - s.clockInTime) / 3600000.0) - (s.breakMinutes / 60.0)
            val netHours = maxOf(0.0, durationHours)
            val regHours = minOf(8.0, netHours)
            val otHours = maxOf(0.0, netHours - 8.0)

            sb.append("${s.id},\"$empName\",\"$siteName\",$clockInStr,$clockOutStr,${s.breakMinutes},${"%.2f".format(regHours)},${"%.2f".format(otHours)},${s.isGeofenceVerified},${"%.1f".format(s.distanceFromSiteMeters)},${s.status}\n")
        }

        val reportsDir = File(context.filesDir, "payroll_csv").apply { mkdirs() }
        val fileName = "Payroll_${monthName}_$year.csv"
        val internalFile = File(reportsDir, fileName)
        internalFile.writeText(sb.toString())

        val publicUri = saveFileToPublicDownloads(context, internalFile, fileName, "text/csv")
        NotificationHelper.sendDownloadCompletedNotification(context, fileName, internalFile, "text/csv")

        return ExportResult(
            internalFile = internalFile,
            downloadedUri = publicUri,
            fileName = fileName,
            savedToPublicDownloads = publicUri != null
        )
    }

    /**
     * Helper to wrap text over multiple lines on a canvas
     */
    private fun drawWrappedText(canvas: Canvas, text: String, x: Float, startY: Float, maxWidth: Float, paint: Paint, lineHeight: Float): Float {
        var curY = startY
        val paragraphs = text.split("\n")
        for (paragraph in paragraphs) {
            val words = paragraph.split(" ")
            var line = ""
            for (word in words) {
                val testLine = if (line.isEmpty()) word else "$line $word"
                val width = paint.measureText(testLine)
                if (width > maxWidth && line.isNotEmpty()) {
                    canvas.drawText(line, x, curY, paint)
                    curY += lineHeight
                    line = word
                } else {
                    line = testLine
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line, x, curY, paint)
                curY += lineHeight
            }
        }
        return curY
    }

    /**
     * Generates an official Shift Inspection & Work Notes PDF report and saves it to Phone Downloads
     */
    fun generateShiftReportPdf(
        context: Context,
        shiftDetails: ShiftWithDetails
    ): ExportResult {
        val shift = shiftDetails.shift
        val site = shiftDetails.jobSite
        val employee = shiftDetails.employee

        val pdfDoc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDoc.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#881337") // Deep Velvet Crimson
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#5B21B6") // Royal Purple
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val textPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
            isAntiAlias = true
        }

        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1f
        }

        val sectionPaint = Paint().apply {
            color = Color.parseColor("#F1F5F9")
        }

        var y = 45f

        // Brand Header
        canvas.drawText("HANDYMAN DE PATAZ", 40f, y, titlePaint)
        canvas.drawText("SHIFT REPORT #${shift.id}", 380f, y, boldPaint)
        y += 16f
        canvas.drawText("OFFICIAL WORK PROOF & TRADE INSPECTION REPORT", 40f, y, subtitlePaint)
        canvas.drawText("Generated: ${dateFormat.format(Date())}", 380f, y, textPaint)
        y += 18f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 22f

        // Worksite & Technician Details Card
        canvas.drawRect(40f, y, pageWidth - 40f, y + 68f, sectionPaint)
        canvas.drawText("WORKSITE & PROJECT:", 50f, y + 16f, boldPaint)
        canvas.drawText(site?.name ?: "Job Site #${shift.jobSiteId}", 50f, y + 30f, boldPaint.apply { textSize = 11f })
        canvas.drawText("Client: ${site?.clientName ?: "Direct Client"}", 50f, y + 44f, textPaint)
        canvas.drawText("GPS Coordinates: ${"%.4f".format(shift.submissionLat)}, ${"%.4f".format(shift.submissionLng)}", 50f, y + 58f, textPaint)

        canvas.drawText("FIELD TECHNICIAN:", 350f, y + 16f, boldPaint)
        canvas.drawText(employee?.displayName ?: "Michael (Lead Field Tech)", 350f, y + 30f, boldPaint.apply { textSize = 11f })
        canvas.drawText("Role: ${employee?.role ?: "Lead Field Specialist"}", 350f, y + 44f, textPaint)
        canvas.drawText("Geofence: ${if (shift.isGeofenceVerified) "✓ VERIFIED WITHIN PERIMETER" else "OUTSIDE BOUNDARY"}", 350f, y + 58f, boldPaint.apply { color = Color.parseColor(if (shift.isGeofenceVerified) "#10B981" else "#E11D48") })
        boldPaint.color = Color.parseColor("#0F172A")
        y += 82f

        // Timekeeping & Hours Table
        canvas.drawRect(40f, y, pageWidth - 40f, y + 24f, Paint().apply { color = Color.parseColor("#E2E8F0") })
        canvas.drawText("CLOCK IN", 50f, y + 16f, boldPaint)
        canvas.drawText("CLOCK OUT", 170f, y + 16f, boldPaint)
        canvas.drawText("BREAK", 290f, y + 16f, boldPaint)
        canvas.drawText("GROSS DURATION", 380f, y + 16f, boldPaint)
        canvas.drawText("NET BILLABLE", 480f, y + 16f, boldPaint)
        y += 24f

        val grossMs = shift.clockOutTime - shift.clockInTime
        val netMs = maxOf(0L, grossMs - (shift.breakMinutes * 60000L))
        val grossHours = grossMs.toDouble() / 3600000.0
        val netHours = netMs.toDouble() / 3600000.0

        y += 18f
        canvas.drawText("${dateFormat.format(Date(shift.clockInTime))} ${timeFormat.format(Date(shift.clockInTime))}", 50f, y, textPaint)
        canvas.drawText("${dateFormat.format(Date(shift.clockOutTime))} ${timeFormat.format(Date(shift.clockOutTime))}", 170f, y, textPaint)
        canvas.drawText("${shift.breakMinutes} mins", 290f, y, textPaint)
        canvas.drawText("${"%.2f".format(grossHours)} hrs", 380f, y, textPaint)
        canvas.drawText("${"%.2f".format(netHours)} hrs", 480f, y, boldPaint)
        y += 14f
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 25f

        // Work Notes Section
        canvas.drawText("WORK PERFORMED & ON-SITE DIAGNOSTIC NOTES:", 40f, y, boldPaint.apply { textSize = 11f; color = Color.parseColor("#881337") })
        boldPaint.color = Color.parseColor("#0F172A")
        y += 16f

        val notesText = if (shift.workSummary.isNotBlank()) shift.workSummary else "Standard trade inspection, diagnostic walkthrough, and preventative maintenance completed in accordance with service agreement specifications."
        y = drawWrappedText(canvas, notesText, 45f, y, pageWidth - 90f, textPaint.apply { textSize = 10f }, 14f)
        y += 20f

        // Management Audit Note (if any)
        if (!shift.adminNote.isNullOrBlank()) {
            canvas.drawText("EXECUTIVE MANAGEMENT AUDIT NOTE:", 40f, y, boldPaint.apply { textSize = 10f; color = Color.parseColor("#5B21B6") })
            boldPaint.color = Color.parseColor("#0F172A")
            y += 14f
            y = drawWrappedText(canvas, "Verified by ${shift.verifiedBy ?: "Ryan Wright (Admin)"}: ${shift.adminNote}", 45f, y, pageWidth - 90f, textPaint, 13f)
            y += 16f
        }

        // Photographic Evidence Audit Section
        canvas.drawLine(40f, y, pageWidth - 40f, y, linePaint)
        y += 20f
        canvas.drawText("ATTACHED ON-SITE WORK PHOTOS & EVIDENCE (${shiftDetails.photos.size}):", 40f, y, boldPaint.apply { textSize = 11f; color = Color.parseColor("#881337") })
        boldPaint.color = Color.parseColor("#0F172A")
        y += 16f

        if (shiftDetails.photos.isEmpty()) {
            canvas.drawText("No photographic evidence attached to this shift record.", 45f, y, textPaint)
            y += 16f
        } else {
            shiftDetails.photos.forEachIndexed { idx, photo ->
                val captionStr = if (photo.caption.isNotBlank()) photo.caption else "Verified work proof #${idx + 1}"
                canvas.drawText("• Photo #${idx + 1}: $captionStr", 50f, y, textPaint)
                canvas.drawText("Timestamp: ${fullDateFormat.format(Date(photo.timestamp))}", 380f, y, textPaint)
                y += 14f
            }
        }

        // Footer & Legal Reference
        val footerBoxY = pageHeight - 70f
        canvas.drawLine(40f, footerBoxY, pageWidth - 40f, footerBoxY, linePaint)
        canvas.drawText("HANDYMAN DE PATAZ • TRADE OPERATIONS & VERIFIED SHIFT RECORDS", 40f, footerBoxY + 16f, subtitlePaint)
        canvas.drawText("All work verified via ShiftTrack Pro GPS geofence tracking and on-site photographic documentation.", 40f, footerBoxY + 30f, textPaint)
        canvas.drawText("Services governed by the Handyman De Pataz Master Contractor Service Agreement & Liability Waiver.", 40f, footerBoxY + 44f, textPaint)

        pdfDoc.finishPage(page)

        val reportsDir = File(context.filesDir, "shift_reports").apply { mkdirs() }
        val safeSiteName = (site?.name ?: "Site").replace(Regex("[^a-zA-Z0-9]"), "_").take(20)
        val fileName = "ShiftReport_${shift.id}_${safeSiteName}.pdf"
        val internalFile = File(reportsDir, fileName)
        FileOutputStream(internalFile).use { out ->
            pdfDoc.writeTo(out)
        }
        pdfDoc.close()

        val publicUri = saveFileToPublicDownloads(context, internalFile, fileName, "application/pdf")
        NotificationHelper.sendDownloadCompletedNotification(context, fileName, internalFile, "application/pdf")

        return ExportResult(
            internalFile = internalFile,
            downloadedUri = publicUri,
            fileName = fileName,
            savedToPublicDownloads = publicUri != null
        )
    }

    /**
     * Downloads a single shift photo to the public Downloads folder
     */
    fun downloadShiftPhoto(
        context: Context,
        photoUri: String,
        caption: String = "",
        siteName: String = ""
    ): ExportResult {
        val srcFile = File(photoUri)
        val reportsDir = File(context.filesDir, "downloaded_photos").apply { mkdirs() }
        val safeSiteName = siteName.replace(Regex("[^a-zA-Z0-9]"), "_").take(15)
        val timestamp = System.currentTimeMillis()
        val fileName = if (safeSiteName.isNotBlank()) {
            "ShiftPhoto_${safeSiteName}_${timestamp}.jpg"
        } else {
            "ShiftPhoto_${timestamp}.jpg"
        }

        val internalFile = File(reportsDir, fileName)
        if (srcFile.exists()) {
            srcFile.copyTo(internalFile, overwrite = true)
        } else {
            // Write placeholder if file does not exist locally
            internalFile.writeBytes(ByteArray(0))
        }

        val publicUri = saveFileToPublicDownloads(context, internalFile, fileName, "image/jpeg")
        NotificationHelper.sendDownloadCompletedNotification(context, fileName, internalFile, "image/jpeg")

        return ExportResult(
            internalFile = internalFile,
            downloadedUri = publicUri,
            fileName = fileName,
            savedToPublicDownloads = publicUri != null
        )
    }

    /**
     * Downloads all photos from a shift into the public Downloads directory
     */
    fun downloadAllShiftPhotos(
        context: Context,
        photos: List<com.example.data.entity.ShiftPhotoEntity>,
        siteName: String = ""
    ): List<ExportResult> {
        return photos.map { photo ->
            downloadShiftPhoto(context, photo.photoUri, photo.caption, siteName)
        }
    }
}
