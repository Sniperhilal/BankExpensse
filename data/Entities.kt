package com.example.bankexpense.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val bankName: String = "",
    val cardType: String = "",
    val cardNumber: String = "",
    val isCredit: Boolean = false,
    val amount: Double = 0.0,
    val currency: String = "EGP",
    val merchant: String = "",
    val isOnline: Boolean = false,
    val mainCategory: String = "",
    val subCategory: String = "",
    val availableBalance: Double? = null,
    val smsBody: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val isManual: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val mainName: String,
    val subName: String = ""
)

@Entity(tableName = "merchant_rules")
data class MerchantRuleEntity(
    @PrimaryKey val merchantKey: String,
    val mainCategory: String,
    val subCategory: String
)