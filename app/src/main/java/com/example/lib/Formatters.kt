package com.example.lib

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class CsvStockImportRow(
    val lineNumber: Int,
    val sku: String,
    val size: String,
    val warehouse: String,
    val quantity: Int?,
    val error: String?,
)

object Formatters {
    private val indianLocale = Locale("en", "IN")

    /**
     * Formats amount in INR using Indian numbering grouping (lakhs / crores),
     * e.g., 1245890.5 -> "₹12,45,890.50" or "₹12,45,891".
     */
    fun formatInr(amount: Double, includeDecimals: Boolean = false): String {
        val isNegative = amount < 0
        val absValue = abs(amount)
        val roundedPaise = (absValue * 100.0).roundToLong()
        val whole = if (includeDecimals) roundedPaise / 100 else absValue.roundToLong()
        val decimals = roundedPaise % 100

        val formattedWhole = formatIndianInteger(whole)
        val prefix = if (isNegative) "-₹" else "₹"
        return if (includeDecimals) {
            "$prefix$formattedWhole.${decimals.toString().padStart(2, '0')}"
        } else {
            "$prefix$formattedWhole"
        }
    }

    fun formatInrCompact(amount: Double): String {
        val isNegative = amount < 0
        val absVal = abs(amount)
        val prefix = if (isNegative) "-₹" else "₹"
        val symbols = DecimalFormatSymbols(Locale.US)
        val df = DecimalFormat("0.00", symbols)
        return when {
            absVal >= 10_000_000.0 -> "$prefix${df.format(absVal / 10_000_000.0)}Cr"
            absVal >= 100_000.0 -> "$prefix${df.format(absVal / 100_000.0)}L"
            absVal >= 1_000.0 -> "$prefix${DecimalFormat("0.0", symbols).format(absVal / 1_000.0)}K"
            else -> formatInr(amount, includeDecimals = false)
        }
    }

    private fun formatIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val remaining = digits.dropLast(3)
        val grouped = StringBuilder()
        var count = 0
        for (i in remaining.length - 1 downTo 0) {
            grouped.append(remaining[i])
            count++
            if (count % 2 == 0 && i != 0) {
                grouped.append(',')
            }
        }
        return "${grouped.reverse()},$lastThree"
    }

    /** Indian date format: DD MMM YYYY (e.g. 20 Dec 2026). */
    fun formatDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", indianLocale)
        return sdf.format(Date(epochMillis))
    }

    fun formatDateTime(epochMillis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", indianLocale)
        return sdf.format(Date(epochMillis))
    }

    /**
     * Indian apparel GST slab rule:
     * Garments priced up to ₹1,000 attract 5% GST; above ₹1,000 attract 12% GST.
     */
    fun suggestApparelGstRate(priceInr: Double): Double =
        if (priceInr <= 1000.0) 5.0 else 12.0

    /** Computes GST component included in or added to a price, rounded to 2 decimals. */
    fun calculateGstAmount(baseAmountInr: Double, gstRatePercent: Double): Double {
        val raw = baseAmountInr * (gstRatePercent / 100.0)
        return (raw * 100.0).roundToLong() / 100.0
    }

    /** Computes price inclusive of GST, rounded to 2 decimals. */
    fun calculatePriceWithGst(baseAmountInr: Double, gstRatePercent: Double): Double {
        val total = baseAmountInr + calculateGstAmount(baseAmountInr, gstRatePercent)
        return (total * 100.0).roundToLong() / 100.0
    }

    /**
     * Settlement payout formula:
     * net payout = gross - commission - gateway fee - GST on fees
     */
    fun calculateNetPayout(
        grossSalesInr: Double,
        commissionFeeInr: Double,
        gatewayFeeInr: Double,
        gstOnFeesInr: Double,
    ): Double {
        val net = grossSalesInr - commissionFeeInr - gatewayFeeInr - gstOnFeesInr
        return (net * 100.0).roundToLong() / 100.0
    }

    fun cmToInches(cm: Double): Double = ((cm / 2.54) * 10.0).roundToLong() / 10.0

    fun isValidIndianPincode(pincode: String): Boolean =
        Regex("^[1-9][0-9]{5}$").matches(pincode.trim())

    fun buildCsv(headers: List<String>, rows: List<List<String>>): String {
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(",") { escapeCsvCell(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsvCell(it) })
        }
        return sb.toString()
    }

    fun escapeCsvCell(raw: String): String {
        val needsQuotes = raw.contains(',') || raw.contains('"') || raw.contains('\n') || raw.contains('\r')
        return if (needsQuotes) {
            "\"${raw.replace("\"", "\"\"")}\""
        } else {
            raw
        }
    }

    /**
     * Parses CSV lines formatted as: sku,size,warehouse,quantity
     * Returns preview rows with per-line validation errors.
     */
    fun parseStockImportCsv(csvText: String): List<CsvStockImportRow> {
        val lines = csvText.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (lines.isEmpty()) return emptyList()

        val startIdx = if (lines.first().lowercase().startsWith("sku")) 1 else 0
        return lines.drop(startIdx).mapIndexed { idx, line ->
            val lineNum = startIdx + idx + 1
            val cols = line.split(",").map { it.trim() }
            if (cols.size < 4) {
                CsvStockImportRow(lineNum, cols.getOrNull(0).orEmpty(), cols.getOrNull(1).orEmpty(), cols.getOrNull(2).orEmpty(), null, "Expected 4 columns: sku,size,warehouse,quantity")
            } else {
                val sku = cols[0].uppercase()
                val size = cols[1].uppercase()
                val warehouse = cols[2]
                val qty = cols[3].toIntOrNull()
                val err = when {
                    sku.isBlank() -> "Missing SKU"
                    size.isBlank() -> "Missing size"
                    warehouse.isBlank() -> "Missing warehouse"
                    qty == null -> "Invalid quantity '${cols[3]}'"
                    qty < 0 -> "Quantity cannot be negative"
                    else -> null
                }
                CsvStockImportRow(lineNum, sku, size, warehouse, qty, err)
            }
        }
    }
}
