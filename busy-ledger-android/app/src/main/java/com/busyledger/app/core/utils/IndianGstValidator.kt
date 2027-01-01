package com.busyledger.app.core.utils

object IndianGstValidator {
    private val GSTIN_REGEX = Regex("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z]{1}[1-9A-Z]{1}Z[0-9A-Z]{1}$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]{1}$")
    private val AADHAAR_REGEX = Regex("^[2-9]{1}[0-9]{11}$")

    /**
     * Optional field validation: blank is ALWAYS valid (BUSY PC-style).
     */
    fun validateOptionalGstin(value: String): String? {
        val trimmed = value.trim().uppercase()
        if (trimmed.isEmpty()) return null
        return if (GSTIN_REGEX.matches(trimmed)) null
        else "GSTIN must be 15 characters (e.g., 27AABCU9603R1ZM)"
    }

    fun validateOptionalPan(value: String): String? {
        val trimmed = value.trim().uppercase()
        if (trimmed.isEmpty()) return null
        return if (PAN_REGEX.matches(trimmed)) null
        else "PAN must be 10 alphanumeric characters (e.g., ABCDE1234F)"
    }

    fun validateOptionalAadhaar(value: String): String? {
        val trimmed = value.trim().replace(" ", "")
        if (trimmed.isEmpty()) return null
        return if (AADHAAR_REGEX.matches(trimmed)) null
        else "Aadhaar must be a valid 12-digit number"
    }
}

object AmountInWords {
    private val ones = arrayOf(
        "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
        "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
        "Seventeen", "Eighteen", "Nineteen"
    )
    private val tens = arrayOf(
        "", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"
    )

    fun toIndianRupees(amount: Double): String {
        val rupees = amount.toLong()
        val paise = ((amount - rupees) * 100).toInt()
        val rupeeWords = if (rupees == 0L) "Zero" else convertNumber(rupees)
        return if (paise > 0) {
            "INR $rupeeWords Rupees and ${convertNumber(paise.toLong())} Paise Only"
        } else {
            "INR $rupeeWords Rupees Only"
        }
    }

    private fun convertNumber(n: Long): String {
        if (n < 20) return ones[n.toInt()]
        if (n < 100) return tens[(n / 10).toInt()] + if (n % 10 != 0L) " ${ones[(n % 10).toInt()]}" else ""
        if (n < 1000) return "${ones[(n / 100).toInt()]} Hundred" + if (n % 100 != 0L) " ${convertNumber(n % 100)}" else ""
        if (n < 100_000) return "${convertNumber(n / 1000)} Thousand" + if (n % 1000 != 0L) " ${convertNumber(n % 1000)}" else ""
        if (n < 10_000_000) return "${convertNumber(n / 100_000)} Lakh" + if (n % 100_000 != 0L) " ${convertNumber(n % 100_000)}" else ""
        return "${convertNumber(n / 10_000_000)} Crore" + if (n % 10_000_000 != 0L) " ${convertNumber(n % 10_000_000)}" else ""
    }
}
