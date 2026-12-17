package com.example.bankexpense.sms

import com.example.bankexpense.data.Transaction

object SmsParser {
    fun parse(smsBody: String, sender: String): Transaction? {
        val amount = extractAmount(smsBody) ?: return null
        return Transaction(
            smsBody = smsBody,
            amount = amount,
            transactionType = classifyType(smsBody, sender),
            category = classifyCategory(smsBody),
            merchant = extractMerchant(smsBody),
            timestamp = System.currentTimeMillis()
        )
    }

    private fun extractAmount(text: String): Double? {
        val regex = Regex("""(\d+(?:[.,]\d{1,2})?)""")
        return regex.find(text)?.value?.replace(",", ".")?.toDoubleOrNull()
    }

    private fun classifyType(text: String, sender: String): String {
        val t = text.lowercase()
        val s = sender.lowercase()
        return when {
            listOf("credit card", "credit", "cc ", "visa credit", "mastercard credit").any { it in t } || "cc" in s -> "CREDIT_CARD"
            listOf("ipn", "instapay", "instant payment", "fawry", "transfer", "تحويل", "فوري", "انستاباي").any { it in t } -> "IPN_TRANSFER"
            else -> "DEBIT_CARD"
        }
    }

    private fun classifyCategory(text: String): String {
        val t = text.lowercase()
        return when {
            listOf("bill", "invoice", "electricity", "water", "gas", "فاتورة", "كهرباء", "مياه", "غاز").any { it in t } -> "فواتير"
            listOf("supermarket", "hyper", "carrefour", "lulu", "spinneys", "سوبر ماركت", "هايبر", "كارفور").any { it in t } -> "سوبر ماركت"
            listOf("restaurant", "cafe", "mcdonald", "kfc", "pizza", "starbucks", "مطعم", "كافيه", "بيتزا").any { it in t } -> "مطاعم"
            listOf("clothing", "fashion", "zara", "h&m", "adidas", "nike", "ملابس", "أزياء").any { it in t } -> "ملابس"
            listOf("fuel", "petrol", "gas station", "بنزين", "وقود", "محطة").any { it in t } -> "وقود"
            listOf("pharmacy", "hospital", "clinic", "صيدلية", "مستشفى", "عيادة").any { it in t } -> "صحة"
            else -> "أخرى"
        }
    }

    private fun extractMerchant(text: String): String? {
        val regex = Regex("""(?:at|لدى|في)\s+([A-Za-z\u0600-\u06FF][A-Za-z\u0600-\u06FF\s]{2,25})""")
        return regex.find(text)?.groupValues?.get(1)?.trim()
    }
}