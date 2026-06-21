package com.finguard.data.sms

data class ParsedTransaction(
    val amount: Double,
    val merchant: String,
    val category: String,
    val type: String,       // "debit" or "credit"
    val bank: String,
    val accountLast4: String?,
    val timestamp: Long
)

object SmsParser {

    private val DEBIT_PATTERNS = listOf(
        Regex("""(?:Rs\.?|INR|inr)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:debited|deducted|spent|used).*?(?:A/[Cc]|Acct?|account).*?(?:XX|x{2,4}|\.{2})(\d{4})""", RegexOption.IGNORE_CASE),
        Regex("""(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:debited|deducted).*?(?:XX|x{2,4})(\d{4})""", RegexOption.IGNORE_CASE),
        Regex("""[Aa]cct?\s*(?:XX|x{2,4}|\*{2,4})(\d{4})\s+debited\s+(?:INR|Rs\.?)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s+withdrawn.*?(?:XX|x{2,4})(\d{4})""", RegexOption.IGNORE_CASE),
        Regex("""(?:Ac|Account)\s*(?:XX|x{2,4})(\d{4}).*?(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*debited""", RegexOption.IGNORE_CASE),
        Regex("""(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:debited|spent|used|paid)""", RegexOption.IGNORE_CASE),
        Regex("""(?:INR|Rs\.?)\s*([\d,]+(?:\.\d{1,2})?)\s+spent.*?(?:XX|\*{4})(\d{4})""", RegexOption.IGNORE_CASE)
    )

    // Credit patterns — salary, UPI received, bank transfer
    private val CREDIT_PATTERNS = listOf(
        Regex("""(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:credited|credit)""", RegexOption.IGNORE_CASE),
        Regex("""(?:credited|credit)\s*(?:with\s*)?(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:received|recv)\s+(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE),
        Regex("""(?:Rs\.?|INR)\s*([\d,]+(?:\.\d{1,2})?)\s*(?:received|recv)""", RegexOption.IGNORE_CASE)
    )

    private val AMOUNT_ONLY = Regex("""(?:Rs\.?|INR|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val ACCOUNT_LAST4 = Regex("""(?:XX|x{2,4}|\*{2,4}|\.{2,4})(\d{4})""", RegexOption.IGNORE_CASE)

    private val MERCHANT_KEYWORDS = mapOf(
        "food_delivery" to listOf("swiggy", "zomato", "eatsure", "fasoos"),
        "grocery" to listOf("blinkit", "zepto", "bigbasket", "jiomart", "dunzo", "instamart", "grofers", "more supermarket", "dmart", "reliance fresh"),
        "travel" to listOf("ola", "uber", "rapido", "metro", "bmtc", "irctc", "makemytrip", "goibibo", "redbus", "yatra"),
        "fuel" to listOf("petrol", "diesel", "hp pump", "bharat petroleum", "ioc", "indian oil", "shell"),
        "entertainment" to listOf("netflix", "amazon prime", "hotstar", "spotify", "youtube premium", "zee5", "sonyliv", "bookmyshow", "pvr", "inox"),
        "utilities" to listOf("electricity", "bescom", "tata power", "msedcl", "bses", "water bill", "gas", "mahanagar gas", "adani gas"),
        "shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "nykaa", "meesho"),
        "health" to listOf("pharmacy", "medplus", "apollo", "netmeds", "1mg", "hospital", "clinic", "doctor"),
        "food" to listOf("restaurant", "cafe", "hotel", "dhaba", "bakery", "pizza", "burger", "kfc", "mcdonald", "dominos", "starbucks", "chai"),
        "recharge" to listOf("recharge", "jio", "airtel", "vi ", "vodafone", "idea", "bsnl"),
        "atm" to listOf("atm", "cash withdrawal", "cash w/d")
    )

    private val BANK_KEYWORDS = mapOf(
        "HDFC CC" to listOf("hdfc bank credit card", "hdfc credit card"),
        "HDFC" to listOf("hdfc"),
        "SBI" to listOf("sbi", "state bank"),
        "ICICI" to listOf("icici"),
        "Axis" to listOf("axis"),
        "Kotak" to listOf("kotak"),
        "IndusInd" to listOf("indusind"),
        "Yes Bank" to listOf("yes bank"),
        "IDFC" to listOf("idfc first"),
        "Paytm" to listOf("paytm"),
        "PhonePe" to listOf("phonepe"),
        "GPay" to listOf("gpay", "google pay")
    )

    fun parse(messageBody: String, sender: String, timestamp: Long): ParsedTransaction? {
        val body = messageBody.lowercase()

        if (body.contains("otp") || body.contains("one time password")) return null

        val isDebit = body.contains("debited") || body.contains("spent") ||
                body.contains("withdrawn") || body.contains("deducted") ||
                body.contains("used for") || body.contains("payment of") ||
                body.contains("paid to")

        val isCredit = !isDebit && (
                body.contains("credited") ||
                body.contains("received") ||
                body.contains(" cr ") && !body.contains("credit card")
        )

        if (!isDebit && !isCredit) return null

        val amount = if (isDebit) extractDebitAmount(messageBody) else extractCreditAmount(messageBody)
        amount ?: return null
        if (amount <= 0) return null

        val accountLast4 = ACCOUNT_LAST4.find(messageBody)?.groupValues?.getOrNull(1)
        val bank = detectBank(body, sender)
        val merchant = if (isCredit) extractCreditSource(messageBody) else extractMerchant(messageBody)
        val category = if (isCredit) "credit" else categorize(body, merchant)

        return ParsedTransaction(
            amount = amount,
            merchant = merchant,
            category = category,
            type = if (isCredit) "credit" else "debit",
            bank = bank,
            accountLast4 = accountLast4,
            timestamp = timestamp
        )
    }

    fun extractCreditAmount(body: String): Double? {
        for (pattern in CREDIT_PATTERNS) {
            val match = pattern.find(body) ?: continue
            for (group in match.groupValues.drop(1)) {
                val value = group.replace(",", "").trim().toDoubleOrNull()
                if (value != null && value > 0) return value
            }
        }
        return AMOUNT_ONLY.find(body)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
    }

    private fun extractDebitAmount(body: String): Double? {
        for (pattern in DEBIT_PATTERNS) {
            val match = pattern.find(body)
            if (match != null) {
                for (group in match.groupValues.drop(1)) {
                    val value = group.replace(",", "").trim().toDoubleOrNull()
                    if (value != null && value > 0) return value
                }
            }
        }
        return AMOUNT_ONLY.find(body)?.groupValues?.getOrNull(1)?.replace(",", "")?.toDoubleOrNull()
    }

    private fun detectBank(body: String, sender: String): String {
        val combined = "$body $sender".lowercase()
        for ((bank, keywords) in BANK_KEYWORDS) {
            if (keywords.any { combined.contains(it) }) return bank
        }
        return "Bank"
    }

    private fun extractMerchant(body: String): String {
        val atPatterns = listOf(
            Regex("""(?:at|@|to|towards|for)\s+([A-Za-z][A-Za-z0-9\s&'.-]{2,30})""", RegexOption.IGNORE_CASE),
            Regex("""(?:merchant|mcc)[:\s]+([A-Za-z][A-Za-z0-9\s&'.-]{2,20})""", RegexOption.IGNORE_CASE)
        )
        for (pattern in atPatterns) {
            val match = pattern.find(body)
            if (match != null) {
                val candidate = match.groupValues[1].trim()
                    .replace(Regex("""(?:on|via|using|through|from|ref|avl|a/c|acct|rs|inr|upi|neft|imps|by).*""", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (candidate.length >= 3) return candidate.take(30)
            }
        }
        return "Unknown"
    }

    private fun extractCreditSource(body: String): String {
        val fromPatterns = listOf(
            Regex("""(?:from|by)\s+([A-Za-z][A-Za-z0-9\s&.-]{2,30})""", RegexOption.IGNORE_CASE),
            Regex("""(?:upi|neft|imps|transfer)\s+(?:from|by)\s+([A-Za-z][A-Za-z0-9\s&.-]{2,20})""", RegexOption.IGNORE_CASE)
        )
        val bodyLower = body.lowercase()
        for (pattern in fromPatterns) {
            val match = pattern.find(body) ?: continue
            val candidate = match.groupValues[1].trim()
                .replace(Regex("""(?:on|via|ref|inr|rs\.?|upi|bank|avl|bal).*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (candidate.length >= 3 && !candidate.lowercase().startsWith("a/c") && !candidate.lowercase().startsWith("acct")) {
                return candidate.take(25)
            }
        }
        if (bodyLower.contains("salary") || bodyLower.contains("sal ") || bodyLower.contains("payroll")) return "Salary"
        if (bodyLower.contains("refund") || bodyLower.contains("cashback")) return "Refund/Cashback"
        return "Transfer received"
    }

    private fun categorize(body: String, merchant: String): String {
        val combined = "$body $merchant".lowercase()
        for ((category, keywords) in MERCHANT_KEYWORDS) {
            if (keywords.any { combined.contains(it) }) return category
        }
        if (body.contains("upi") || body.contains("neft") || body.contains("imps")) return "transfer"
        return "other"
    }
}
