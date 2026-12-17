package com.example.bankexpense

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bankexpense.data.AppDatabase
import com.example.bankexpense.data.CategoryEntity
import com.example.bankexpense.data.MerchantRuleEntity
import com.example.bankexpense.data.TransactionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DashboardData(
    val totalSpent: Double = 0.0,
    val creditTotal: Double = 0.0,
    val cashTotal: Double = 0.0,
    val categoryTotals: List<Pair<String, Double>> = emptyList(),
    val onlineCredit: Double = 0.0,
    val offlineCredit: Double = 0.0,
    val count: Int = 0
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val db = AppDatabase.getInstance(app)
    private val txDao = db.transactionDao()
    private val catDao = db.categoryDao()
    private val ruleDao = db.merchantRuleDao()

    val transactions: StateFlow<List<TransactionEntity>> = txDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = catDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val startDate = MutableStateFlow<Long?>(null)
    val endDate = MutableStateFlow<Long?>(null)

    val filteredTransactions: StateFlow<List<TransactionEntity>> =
        combine(transactions, startDate, endDate) { list, start, end ->
            list.filter { tx ->
                (start == null || tx.timestamp >= start) &&
                (end == null || tx.timestamp <= end)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboard: StateFlow<DashboardData> =
        filteredTransactions.combine(MutableStateFlow(Unit)) { list, _ ->
            val credit = list.filter { it.isCredit }.sumOf { it.amount }
            val cash = list.filter { !it.isCredit }.sumOf { it.amount }
            val total = credit + cash
            val catMap = list.groupBy { it.mainCategory.ifBlank { "غير مصنف" } }
                .mapValues { (_, v) -> v.sumOf { it.amount } }
                .entries.sortedByDescending { it.value }
                .map { it.key to it.value }
            val online = list.filter { it.isCredit && it.isOnline }.sumOf { it.amount }
            val offline = list.filter { it.isCredit && !it.isOnline }.sumOf { it.amount }
            DashboardData(total, credit, cash, catMap, online, offline, list.size)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardData())

    init {
        viewModelScope.launch {
            if (catDao.count() == 0) {
                val defaults = listOf(
                    CategoryEntity(mainName = "أكل وشرب", subName = "أساسي"),
                    CategoryEntity(mainName = "أكل وشرب", subName = "ترفيهي"),
                    CategoryEntity(mainName = "السيارة", subName = "البنزين"),
                    CategoryEntity(mainName = "السيارة", subName = "الصيانة"),
                    CategoryEntity(mainName = "السيارة", subName = "الجراج"),
                    CategoryEntity(mainName = "السيارة", subName = "الأجرة"),
                    CategoryEntity(mainName = "فواتير", subName = "الإنترنت"),
                    CategoryEntity(mainName = "فواتير", subName = "التليفون"),
                    CategoryEntity(mainName = "فواتير", subName = "الكهرباء"),
                    CategoryEntity(mainName = "فواتير", subName = "الماء"),
                    CategoryEntity(mainName = "فواتير", subName = "الغاز"),
                    CategoryEntity(mainName = "التسوق", subName = "ملابس"),
                    CategoryEntity(mainName = "التسوق", subName = "أحذية"),
                    CategoryEntity(mainName = "التسوق", subName = "اكسسوارات"),
                    CategoryEntity(mainName = "التسوق", subName = "إلكترونيات"),
                    CategoryEntity(mainName = "الصحة", subName = "أدوية"),
                    CategoryEntity(mainName = "الصحة", subName = "كشف طبي"),
                    CategoryEntity(mainName = "الصحة", subName = "أنشطة رياضية"),
                    CategoryEntity(mainName = "تعليم", subName = ""),
                    CategoryEntity(mainName = "استثمار", subName = "ذهب")
                )
                defaults.forEach { catDao.insert(it) }
            }
        }
    }

    fun toggleOnline(tx: TransactionEntity, checked: Boolean) {
        viewModelScope.launch { txDao.update(tx.copy(isOnline = checked)) }
    }

    fun updateCategory(tx: TransactionEntity, main: String, sub: String) {
        viewModelScope.launch {
            txDao.update(tx.copy(mainCategory = main, subCategory = sub))
            if (tx.merchant.isNotBlank()) {
                val key = tx.merchant.lowercase()
                ruleDao.upsert(MerchantRuleEntity(key, main, sub))
                txDao.updateUnclassifiedByMerchant(key, main, sub)
            }
        }
    }

    fun addMainCategory(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { catDao.insert(CategoryEntity(mainName = name.trim(), subName = "")) }
    }

    fun addSubCategory(main: String, sub: String) {
        if (main.isBlank() || sub.isBlank()) return
        viewModelScope.launch { catDao.insert(CategoryEntity(mainName = main.trim(), subName = sub.trim())) }
    }

    fun addManualCash(
        timestamp: Long, amount: Double, currency: String,
        merchant: String, isOnline: Boolean, main: String, sub: String
    ) {
        viewModelScope.launch {
            txDao.insert(
                TransactionEntity(
                    bankName = "Cash",
                    cardType = "Cash",
                    cardNumber = "",
                    isCredit = false,
                    amount = amount,
                    currency = currency.ifBlank { "EGP" }.uppercase(),
                    merchant = merchant.trim(),
                    isOnline = isOnline,
                    mainCategory = main,
                    subCategory = sub,
                    timestamp = timestamp,
                    isManual = true
                )
            )
        }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch { txDao.delete(tx) }
    }

    fun setDateRange(start: Long?, end: Long?) {
        startDate.value = start
        endDate.value = end
    }
}