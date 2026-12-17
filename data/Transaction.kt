package com.example.bankexpense.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val smsBody: String,
    val amount: Double,
    val transactionType: String,
    val category: String,
    val merchant: String?,
    val timestamp: Long
)