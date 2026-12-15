package com.nmautos.billing.pdf

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.nmautos.billing.R
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Stripped invoice data for PDF rendering.
 * Intentionally excludes any cost or margin fields.
 */
data class InvoicePdfData(
    val shopName: String,
    val shopPrefix: String = "",
    val ownerName: String? = null,
    val tagline: String,
    val address: String,
    val phone: String,
    val billNumber: String,
    val date: String,
    val customerName: String,
    val customerAddress: String = "",
    val poReference: String = "",
    val items: List<InvoicePdfLineItem>,
    val subtotal: Long,
    val adjustment: Long,
    val labor: Long? = null,
    val total: Long,
)

data class InvoicePdfLineItem(
    val qty: Int,
    val name: String,
    val unitPrice: Long,
    val lineTotal: Long,
)

data class SavedInvoicePdf(
    val uri: Uri,
    val savedToPublicDownloads: Boolean,
    val displayPath: String,
)

class InvoicePdfGenerator {

    fun generateToCache(
        context: Context,
        data: InvoicePdfData,
    ): File {
        val safeBillFileName = sanitizePathSegment(data.billNumber).ifEmpty { "Invoice" }
        val cacheDir = File(context.cacheDir, PREVIEW_CACHE_DIR).apply { mkdirs() }
        val cachedFile = File(cacheDir, "$safeBillFileName.pdf")

        val document = buildPdfDocument(context, data)
        try {
            FileOutputStream(cachedFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }
        return cachedFile
    }

    fun copyCachedPdfToDownloads(
        context: Context,
        cachedFile: File,
        billNumber: String,
        shopName: String,
        generatedAt: Date = Date(),
    ): SavedInvoicePdf {
        require(cachedFile.exists()) { "Cached PDF file is missing." }
        val safeBillFileName = sanitizePathSegment(billNumber).ifEmpty { "Invoice" }
        val fileName = "$safeBillFileName.pdf"
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = writeToMediaStoreDownloads(context, fileName) { out ->
                cachedFile.inputStream().use { input ->
                    input.copyTo(out)
                }
            }
            SavedInvoicePdf(
                uri = uri,
                savedToPublicDownloads = true,
                displayPath = "${Environment.DIRECTORY_DOWNLOADS}/$fileName",
            )
        } else {
            val outputFile = resolveOutputFile(
                context = context,
                shopName = shopName,
                billNumber = billNumber,
                generatedAt = generatedAt,
            )
            outputFile.parentFile?.mkdirs()
            cachedFile.copyTo(outputFile, overwrite = true)
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outputFile,
            )
            SavedInvoicePdf(
                uri = uri,
                savedToPublicDownloads = false,
                displayPath = outputFile.absolutePath,
            )
        }
    }

    fun generateAndSaveToDownloads(
        context: Context,
        data: InvoicePdfData,
        generatedAt: Date = Date(),
    ): SavedInvoicePdf {
        val safeBillFileName = sanitizePathSegment(data.billNumber).ifEmpty { "Invoice" }
        val fileName = "$safeBillFileName.pdf"
        val document = buildPdfDocument(context, data)
        try {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val uri = writeToMediaStoreDownloads(context, fileName) { out ->
                    document.writeTo(out)
                }
                SavedInvoicePdf(
                    uri = uri,
                    savedToPublicDownloads = true,
                    displayPath = "${Environment.DIRECTORY_DOWNLOADS}/$fileName",
                )
            } else {
                val outputFile = resolveOutputFile(
                    context = context,
                    shopName = data.shopName,
                    billNumber = data.billNumber,
                    generatedAt = generatedAt,
                )
                outputFile.parentFile?.mkdirs()
                FileOutputStream(outputFile).use { out ->
                    document.writeTo(out)
                }
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outputFile,
                )
                SavedInvoicePdf(
                    uri = uri,
                    savedToPublicDownloads = false,
                    displayPath = outputFile.absolutePath,
                )
            }
        } finally {
            document.close()
        }
    }

    fun generateAndSave(
        context: Context,
        data: InvoicePdfData,
        generatedAt: Date = Date(),
    ): File {
        val outputFile = resolveOutputFile(
            context = context,
            shopName = data.shopName,
            billNumber = data.billNumber,
            generatedAt = generatedAt,
        )
        outputFile.parentFile?.mkdirs()

        val document = buildPdfDocument(context, data)
        try {
            FileOutputStream(outputFile).use { out ->
                document.writeTo(out)
            }
        } finally {
            document.close()
        }

        return outputFile
    }

    private fun buildPdfDocument(
        context: Context,
        data: InvoicePdfData,
    ): PdfDocument {
        val effectivePrefix = data.shopPrefix.trim().ifEmpty {
            data.billNumber.substringBefore('-', missingDelimiterValue = "").trim()
        }
        val qrBitmap = if (effectivePrefix.equals(NMA_SHOP_PREFIX, ignoreCase = true)) {
            val decodeOptions = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(context.resources, R.drawable.shop_map_qr, decodeOptions)
        } else {
            null
        }
        val qrCaption = context.getString(R.string.bill_pdf_scan_location)

        val document = PdfDocument()
        try {
            val totalPages = max(1, ceil(data.items.size / ROWS_PER_PAGE.toDouble()).toInt())
            for (pageIndex in 0 until totalPages) {
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageIndex + 1).create()
                val page = document.startPage(pageInfo)
                val startIdx = pageIndex * ROWS_PER_PAGE
                val endIdx = minOf(startIdx + ROWS_PER_PAGE, data.items.size)
                val pageItems = if (startIdx < data.items.size) {
                    data.items.subList(startIdx, endIdx)
                } else {
                    emptyList()
                }
                val isLastPage = pageIndex == totalPages - 1

                drawInvoicePage(
                    canvas = page.canvas,
                    data = data,
                    pageItems = pageItems,
                    pageNumber = pageIndex + 1,
                    totalPages = totalPages,
                    isLastPage = isLastPage,
                    qrBitmap = qrBitmap,
                    qrCaption = qrCaption,
                )
                document.finishPage(page)
            }
        } catch (e: Exception) {
            document.close()
            throw e
        } finally {
            qrBitmap?.recycle()
        }
        return document
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun writeToMediaStoreDownloads(
        context: Context,
        fileName: String,
        writeContent: (OutputStream) -> Unit,
    ): Uri {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI

        val existingSelection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
        val existingArgs = arrayOf(fileName)
        var existingUri: Uri? = null
        resolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            existingSelection,
            existingArgs,
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                existingUri = ContentUris.withAppendedId(collection, id)
            }
        }

        if (existingUri != null) {
            try {
                resolver.openOutputStream(existingUri!!, "wt")?.use { out ->
                    writeContent(out)
                    return existingUri!!
                }
            } catch (_: Exception) {
                try {
                    resolver.delete(existingUri!!, null, null)
                } catch (_: Exception) {
                    // Proceed to insert a new entry.
                }
            }
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val itemUri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create file in Downloads.")

        try {
            resolver.openOutputStream(itemUri, "w")?.use { out ->
                writeContent(out)
            } ?: throw IllegalStateException("Could not open Downloads output stream.")

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(itemUri, publishValues, null, null)
            return itemUri
        } catch (e: Exception) {
            try {
                resolver.delete(itemUri, null, null)
            } catch (_: Exception) {
                // Best-effort cleanup.
            }
            throw e
        }
    }

    private fun resolveOutputFile(
        context: Context,
        shopName: String,
        billNumber: String,
        generatedAt: Date,
    ): File {
        val baseDocsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS)
            ?: File(context.filesDir, Environment.DIRECTORY_DOCUMENTS)
        val safeShopDir = sanitizePathSegment(shopName).ifEmpty { "Shop" }
        val monthFolder = SimpleDateFormat("yyyy-MM", Locale.US).format(generatedAt)
        val safeBillFileName = sanitizePathSegment(billNumber).ifEmpty { "Invoice" }
        val targetDir = File(File(File(baseDocsDir, safeShopDir), "Invoices"), monthFolder)
        return File(targetDir, "$safeBillFileName.pdf")
    }

    private fun sanitizePathSegment(raw: String): String =
        raw.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")

    private fun drawInvoicePage(
        canvas: Canvas,
        data: InvoicePdfData,
        pageItems: List<InvoicePdfLineItem>,
        pageNumber: Int,
        totalPages: Int,
        isLastPage: Boolean,
        qrBitmap: Bitmap?,
        qrCaption: String,
    ) {
        canvas.drawColor(Color.WHITE)

        val shopTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 21f
            textAlign = Paint.Align.CENTER
        }
        val headerBoldSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11.5f
            textAlign = Paint.Align.CENTER
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
        }
        val invoiceTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 16f
            textAlign = Paint.Align.LEFT
        }
        val metaRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10.5f
            textAlign = Paint.Align.RIGHT
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10.5f
            textAlign = Paint.Align.LEFT
        }
        val valuePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT
            textSize = 10.5f
        }
        val tableHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT
            textSize = 10f
        }
        val cellRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        val cellCenterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.DEFAULT
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        val boldRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11.5f
            textAlign = Paint.Align.RIGHT
        }
        val boldLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 11.5f
            textAlign = Paint.Align.LEFT
        }
        val thickLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        val thinLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val boxLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
        }
        val dottedLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            pathEffect = DashPathEffect(floatArrayOf(2f, 3f), 0f)
        }

        val centerX = PAGE_WIDTH / 2f
        var y = MARGIN_TOP + 18f

        // 1. Centered shop header: shop name, bold owner + phone, address
        canvas.drawText(data.shopName, centerX, y, shopTitlePaint)
        y += 16f
        val owner = data.ownerName?.trim().orEmpty()
        val phone = data.phone.trim()
        val ownerPhoneLine = when {
            owner.isNotEmpty() && phone.isNotEmpty() -> "$owner   \u2022   $phone"
            owner.isNotEmpty() -> owner
            phone.isNotEmpty() -> phone
            else -> ""
        }
        if (ownerPhoneLine.isNotEmpty()) {
            canvas.drawText(ownerPhoneLine, centerX, y, headerBoldSubPaint)
            y += 14f
        }
        val address = data.address.trim()
        if (address.isNotEmpty()) {
            canvas.drawText(address, centerX, y, headerSubPaint)
            y += 13f
        }

        y = max(y + 8f, 92f)

        // 2. "INVOICE" left, bill number + date right, thick line underneath
        canvas.drawText("INVOICE", MARGIN_LEFT, y, invoiceTitlePaint)
        val pageSuffix = if (totalPages > 1) "   (Page $pageNumber/$totalPages)" else ""
        canvas.drawText(
            "No. ${data.billNumber}   |   ${data.date}$pageSuffix",
            MARGIN_RIGHT,
            y,
            metaRightPaint,
        )
        y += 7f
        canvas.drawLine(MARGIN_LEFT, y, MARGIN_RIGHT, y, thickLinePaint)
        y += 18f

        // 3. Customer & invoice detail lines
        drawDottedFieldLine(
            canvas = canvas,
            label = "TO:",
            value = data.customerName,
            startX = MARGIN_LEFT,
            endX = MARGIN_RIGHT,
            baselineY = y,
            labelPaint = labelPaint,
            valuePaint = valuePaint,
            dottedPaint = dottedLinePaint,
        )
        y += 20f

        drawDottedFieldLine(
            canvas = canvas,
            label = "DATE:",
            value = data.date,
            startX = MARGIN_LEFT,
            endX = MARGIN_RIGHT,
            baselineY = y,
            labelPaint = labelPaint,
            valuePaint = valuePaint,
            dottedPaint = dottedLinePaint,
        )
        y += 12f

        // 4. Table with thick top border & 12 rows per page
        val colQtyLeft = MARGIN_LEFT
        val colDescLeft = colQtyLeft + COL_QTY_WIDTH
        val colUnitLeft = colDescLeft + COL_DESC_WIDTH
        val colTotalLeft = colUnitLeft + COL_UNIT_WIDTH
        val tableRight = MARGIN_RIGHT

        val tableTop = y
        val headerBottom = tableTop + TABLE_HEADER_HEIGHT
        val tableBottom = headerBottom + (ROWS_PER_PAGE * ROW_HEIGHT)

        // Thick top border
        canvas.drawLine(colQtyLeft, tableTop, tableRight, tableTop, thickLinePaint)

        // Header labels
        val headerTextY = tableTop + 17f
        tableHeaderPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("QTY", colQtyLeft + COL_QTY_WIDTH / 2f, headerTextY, tableHeaderPaint)
        tableHeaderPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("DESCRIPTION", colDescLeft + CELL_PAD_H, headerTextY, tableHeaderPaint)
        tableHeaderPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("UNIT PRICE", colTotalLeft - CELL_PAD_H, headerTextY, tableHeaderPaint)
        canvas.drawText("TOTAL", tableRight - CELL_PAD_H, headerTextY, tableHeaderPaint)

        // Line under header
        canvas.drawLine(colQtyLeft, headerBottom, tableRight, headerBottom, boxLinePaint)

        // 13 ruled rows
        for (rowIdx in 0 until ROWS_PER_PAGE) {
            val rowTop = headerBottom + (rowIdx * ROW_HEIGHT)
            val rowBottom = rowTop + ROW_HEIGHT
            val item = pageItems.getOrNull(rowIdx)

            if (item != null) {
                val singleLineBaseline = rowTop + 19f
                canvas.drawText(
                    item.qty.toString(),
                    colQtyLeft + COL_QTY_WIDTH / 2f,
                    singleLineBaseline,
                    cellCenterPaint,
                )
                drawWrappedDescription(
                    canvas = canvas,
                    text = item.name,
                    left = colDescLeft + CELL_PAD_H,
                    top = rowTop + 4f,
                    maxWidth = (COL_DESC_WIDTH - (CELL_PAD_H * 2)).toInt(),
                    maxHeight = ROW_HEIGHT - 6f,
                    textPaint = cellTextPaint,
                )
                canvas.drawText(
                    formatRupees(item.unitPrice),
                    colTotalLeft - CELL_PAD_H,
                    singleLineBaseline,
                    cellRightPaint,
                )
                canvas.drawText(
                    formatRupees(item.lineTotal),
                    tableRight - CELL_PAD_H,
                    singleLineBaseline,
                    cellRightPaint,
                )
            }

            canvas.drawLine(colQtyLeft, rowBottom, tableRight, rowBottom, thinLinePaint)
        }

        // Outer & column vertical borders
        canvas.drawLine(colQtyLeft, tableTop, colQtyLeft, tableBottom, thinLinePaint)
        canvas.drawLine(colDescLeft, tableTop, colDescLeft, tableBottom, thinLinePaint)
        canvas.drawLine(colUnitLeft, tableTop, colUnitLeft, tableBottom, thinLinePaint)
        canvas.drawLine(colTotalLeft, tableTop, colTotalLeft, tableBottom, thinLinePaint)
        canvas.drawLine(tableRight, tableTop, tableRight, tableBottom, thinLinePaint)

        // 5. Totals (last page only)
        if (isLastPage) {
            var totalsY = tableBottom
            val laborAmount = data.labor?.takeIf { it > 0L }

            if (data.adjustment != 0L || laborAmount != null) {
                val subTop = totalsY
                val subBottom = subTop + TOTAL_SUB_ROW_HEIGHT
                canvas.drawRect(colUnitLeft, subTop, tableRight, subBottom, thinLinePaint)
                canvas.drawLine(colTotalLeft, subTop, colTotalLeft, subBottom, thinLinePaint)
                canvas.drawText("Subtotal", colTotalLeft - CELL_PAD_H, subTop + 15f, cellRightPaint)
                canvas.drawText(formatRupees(data.subtotal), tableRight - CELL_PAD_H, subTop + 15f, cellRightPaint)
                totalsY = subBottom
            }

            if (data.adjustment != 0L) {
                val adjTop = totalsY
                val adjBottom = adjTop + TOTAL_SUB_ROW_HEIGHT
                val adjLabel = if (data.adjustment < 0L) "Discount" else "Addition"
                val adjDisplay = if (data.adjustment < 0L) {
                    "-${formatRupees(abs(data.adjustment))}"
                } else {
                    "+${formatRupees(data.adjustment)}"
                }
                canvas.drawRect(colUnitLeft, adjTop, tableRight, adjBottom, thinLinePaint)
                canvas.drawLine(colTotalLeft, adjTop, colTotalLeft, adjBottom, thinLinePaint)
                canvas.drawText(adjLabel, colTotalLeft - CELL_PAD_H, adjTop + 15f, cellRightPaint)
                canvas.drawText(adjDisplay, tableRight - CELL_PAD_H, adjTop + 15f, cellRightPaint)
                totalsY = adjBottom
            }

            if (laborAmount != null) {
                val laborTop = totalsY
                val laborBottom = laborTop + TOTAL_SUB_ROW_HEIGHT
                canvas.drawRect(colUnitLeft, laborTop, tableRight, laborBottom, thinLinePaint)
                canvas.drawLine(colTotalLeft, laborTop, colTotalLeft, laborBottom, thinLinePaint)
                canvas.drawText("Labor", colTotalLeft - CELL_PAD_H, laborTop + 15f, cellRightPaint)
                canvas.drawText(formatRupees(laborAmount), tableRight - CELL_PAD_H, laborTop + 15f, cellRightPaint)
                totalsY = laborBottom
            }

            val totalBoxTop = totalsY + 4f
            val totalBoxBottom = totalBoxTop + TOTAL_BOX_HEIGHT
            canvas.drawRect(colUnitLeft, totalBoxTop, tableRight, totalBoxBottom, boxLinePaint)
            canvas.drawLine(colTotalLeft, totalBoxTop, colTotalLeft, totalBoxBottom, boxLinePaint)
            canvas.drawText("TOTAL Rs", colUnitLeft + CELL_PAD_H, totalBoxTop + 19f, boldLeftPaint)
            canvas.drawText(formatRupees(data.total), tableRight - CELL_PAD_H, totalBoxTop + 19f, boldRightPaint)
        }

        // 6. Footer: bottom-left NMA QR (130x130pt) + bottom-right Owner's Signature / Stamp + centered closing line
        if (qrBitmap != null && qrBitmap.width > 0 && qrBitmap.height > 0) {
            val scale = min(QR_MAX_SIZE / qrBitmap.width.toFloat(), QR_MAX_SIZE / qrBitmap.height.toFloat())
            val drawWidth = qrBitmap.width * scale
            val drawHeight = qrBitmap.height * scale
            val qrLeft = MARGIN_LEFT
            val qrBottom = PAGE_HEIGHT - 48f
            val qrTop = qrBottom - drawHeight
            val qrRect = RectF(qrLeft, qrTop, qrLeft + drawWidth, qrBottom)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(qrBitmap, null, qrRect, bitmapPaint)

            val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                typeface = Typeface.DEFAULT
                textSize = 9f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(qrCaption, qrLeft + (drawWidth / 2f), PAGE_HEIGHT - 36f, captionPaint)
        }

        val sigLineY = PAGE_HEIGHT - 54f
        val sigLabelY = PAGE_HEIGHT - 40f
        val sigWidth = 195f
        val rightSigStart = MARGIN_RIGHT - sigWidth

        canvas.drawLine(rightSigStart, sigLineY, MARGIN_RIGHT, sigLineY, dottedLinePaint)
        val sigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textSize = 10f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Owner's Signature / Stamp", rightSigStart + sigWidth / 2f, sigLabelY, sigPaint)

        val thanksPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Thanks, call again", centerX, PAGE_HEIGHT - 16f, thanksPaint)
    }

    private fun drawDottedFieldLine(
        canvas: Canvas,
        label: String,
        value: String,
        startX: Float,
        endX: Float,
        baselineY: Float,
        labelPaint: Paint,
        valuePaint: TextPaint,
        dottedPaint: Paint,
    ) {
        canvas.drawText(label, startX, baselineY, labelPaint)
        val valueStartX = startX + labelPaint.measureText(label) + 6f
        val availableWidth = max(10f, endX - valueStartX)
        canvas.drawLine(valueStartX, baselineY + 3f, endX, baselineY + 3f, dottedPaint)
        if (value.isNotBlank()) {
            val clipped = TextUtils.ellipsize(value.trim(), valuePaint, availableWidth, TextUtils.TruncateAt.END)
            canvas.drawText(clipped.toString(), valueStartX + 2f, baselineY, valuePaint)
        }
    }

    private fun drawWrappedDescription(
        canvas: Canvas,
        text: String,
        left: Float,
        top: Float,
        maxWidth: Int,
        maxHeight: Float,
        textPaint: TextPaint,
    ) {
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, max(1, maxWidth))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setMaxLines(2)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()

        val verticalOffset = max(0f, (maxHeight - layout.height) / 2f)
        canvas.save()
        canvas.translate(left, top + verticalOffset)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun formatRupees(amount: Long): String {
        val formatter = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))
        return formatter.format(amount)
    }

    companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val ROWS_PER_PAGE = 12

        private const val MARGIN_LEFT = 36f
        private const val MARGIN_RIGHT = 559f
        private const val MARGIN_TOP = 24f
        private const val CELL_PAD_H = 6f

        private const val COL_QTY_WIDTH = 56f
        private const val COL_DESC_WIDTH = 287f
        private const val COL_UNIT_WIDTH = 90f

        private const val TABLE_HEADER_HEIGHT = 24f
        private const val ROW_HEIGHT = 30f
        private const val TOTAL_SUB_ROW_HEIGHT = 20f
        private const val TOTAL_BOX_HEIGHT = 28f
        private const val QR_MAX_SIZE = 130f
        private const val NMA_SHOP_PREFIX = "NMA"
        private const val PREVIEW_CACHE_DIR = "invoice_previews"
    }
}
