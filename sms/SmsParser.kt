package com.example.bankexpense.sms

import com.example.bankexpense.data.TransactionEntity

object SmsParser {

    fun parse(smsBody: String, sender: String, smsTimestamp: Long): TransactionEntity? {
        val text = smsBody.trim()
        val lower = text.lowercase()
        val senderClean = sender.trim()

        if (listOf("otp", "one time password", "رمز التحقق", "كود التحقق").any { it in lower }) return null

        val beforeBalance = text.split(Regex("available\\s+bal|رصيدك|balance", RegexOption.IGNORE_CASE)).firstOrNull() ?: text

        val amountRegex = Regex("""(EGP|USD|EUR|SAR|AED|GBP|KWD|QAR|CAD|AUD|جنيه|دولار)\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        val revAmountRegex = Regex("""([0-9]{1,3}(?:,[0-9]{3})*(?:\.[0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(EGP|USD|EUR|SAR|AED|GBP|KWD|QAR|CAD|AUD|جنيه|دولار)""", RegexOption.IGNORE_CASE)

        val fwdMatch = amountRegex.find(beforeBalance)
        val revMatch = if (fwdMatch == null) revAmountRegex.find(beforeBalance) else null
        val match = fwdMatch ?: revMatch ?: return null

        val rawNum = match.groupValues[2].takeIf { fwdMatch != null } ?: match.groupValues[1]
        val rawCurr = match.groupValues[1].takeIf { fwdMatch != null } ?: match.groupValues[2]
        val cleanedNum = if (rawNum.contains(",") && rawNum.contains(".")) rawNum.replace(",", "") else rawNum.replace(",", ".")
        val amount = cleanedNum.toDoubleOrNull() ?: return null
        val currency = when (rawCurr.lowercase()) {
            "جنيه" -> "EGP"
            "دولار" -> "USD"
            else -> rawCurr.uppercase()
        }

        val balRegex = Regex("""available\s+bal\.?\s*(EGP|USD|EUR|SAR|AED|GBP|KWD|QAR|CAD|AUD)?\s*([0-9]+(?:[.,][0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        val availableBalance = balRegex.find(text)?.groupValues?.get(2)?.replace(",", ".")?.toDoubleOrNull()

        val isIpn = listOf("ipn", "instapay", "instant payment", "transfer", "تحويل", "فوري", "انستاباي").any { it in lower } &&
                !lower.contains("credit card") && !lower.contains("debit card")

        val cardRegex = Regex("""(Credit|Debit|Prepaid)?\s*Card\s*(\*+)?(\d{4})""", RegexOption.IGNORE_CASE)
        val cardMatch = cardRegex.find(text) ?: Regex("""\*{2,}(\d{4})""").find(text)

        val cardType: String
        val cardNumber: String
        val isCredit: Boolean

        if (isIpn) {
            cardType = "IPN TRANSFER"
            cardNumber = ""
            isCredit = false
        } else if (cardMatch != null) {
            val rawType = cardMatch.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                ?: if (lower.contains("credit")) "Credit" else "Debit"
            val last4 = cardMatch.groupValues.lastOrNull { it.length == 4 && it.all(Char::isDigit) } ?: ""
            isCredit = rawType.equals("Credit", true) || lower.contains("credit card")
            cardType = if (isCredit) "Credit Card" else "Debit Card"
            cardNumber = if (last4.isNotEmpty()) "****$last4" else ""
        } else {
            if (lower.contains("credit")) {
                isCredit = true
                cardType = "Credit Card"
                cardNumber = ""
            } else if (lower.contains("debit")) {
                isCredit = false
                cardType = "Debit Card"
                cardNumber = ""
            } else {
                isCredit = false
                cardType = "IPN TRANSFER"
                cardNumber = ""
            }
        }

        val merchant = if (isIpn) "" else {
            Regex("""@([^\s,]+)""").find(text)?.groupValues?.get(1)?.trim()
                ?: Regex("""(?:at|لدى|في)\s+([A-Za-z0-9_\-\u0600-\u06FF]+)""", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)?.trim()
                ?: ""
        }

        return TransactionEntity(
            bankName = senderClean,
            cardType = cardType,
            cardNumber = cardNumber,
            isCredit = isCredit,
            amount = amount,
            currency = currency,
            merchant = merchant,
            isOnline = false,
            mainCategory = "",
            subCategory = "",
            availableBalance = availableBalance,
            smsBody = text,
            timestamp = smsTimestamp,
            isManual = false
        )
    }
}