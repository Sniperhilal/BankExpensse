package com.example.bankexpense

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bankexpense.data.CategoryEntity
import com.example.bankexpense.data.TransactionEntity
import com.example.bankexpense.excel.XlsxWriter
import com.example.bankexpense.ui.*
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            checkSelfPermission(Manifest.permission.RECEIVE_SMS) != PackageManager.PERMISSION_GRANTED
        ) {
            smsPermission.launch(Manifest.permission.RECEIVE_SMS)
        }
        setContent { MaterialTheme { AppRoot() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: MainViewModel = viewModel()) {
    var selectedTab by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val filtered by vm.filteredTransactions.collectAsState()
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showAddCash by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("مصروفات البنك") },
                actions = {
                    IconButton(onClick = { exportExcel(context, filtered) }) {
                        Icon(Icons.Default.Share, contentDescription = "تصدير Excel")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.DateRange, null) },
                    label = { Text("المعاملات") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Share, null) },
                    label = { Text("الداشبورد") }
                )
                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { showAddCash = true },
                    icon = { Icon(Icons.Default.Add, null) },
                    label = { Text("كاش +") }
                )
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (selectedTab) {
                0 -> TransactionsTableScreen(
                    transactionsFlow = vm.filteredTransactions,
                    onToggleOnline = { tx, checked -> vm.toggleOnline(tx, checked) },
                    onClickCategory = { tx -> editingTx = tx }
                )
                1 -> DashboardScreen(vm)
            }
        }
    }

    editingTx?.let { tx ->
        CategoryPickerDialog(
            tx = tx,
            categoriesFlow = vm.categories,
            onAddMain = { vm.addMainCategory(it) },
            onAddSub = { main, sub -> vm.addSubCategory(main, sub) },
            onConfirm = { main, sub ->
                vm.updateCategory(tx, main, sub)
                editingTx = null
            },
            onDismiss = { editingTx = null }
        )
    }

    if (showAddCash) {
        AddCashDialog(
            categoriesFlow = vm.categories,
            onAddMain = { vm.addMainCategory(it) },
            onAddSub = { main, sub -> vm.addSubCategory(main, sub) },
            onSave = { ts, amt, curr, merch, online, main, sub ->
                vm.addManualCash(ts, amt, curr, merch, online, main, sub)
                showAddCash = false
                selectedTab = 0
            },
            onDismiss = { showAddCash = false }
        )
    }
}

@Composable
fun TransactionsTableScreen(
    transactionsFlow: StateFlow<List<TransactionEntity>>,
    onToggleOnline: (TransactionEntity, Boolean) -> Unit,
    onClickCategory: (TransactionEntity) -> Unit
) {
    val list by transactionsFlow.collectAsState()
    val scroll = rememberScrollState()

    Box(Modifier.fillMaxSize().horizontalScroll(scroll)) {
        Column(Modifier.width(750.dp).fillMaxHeight()) {
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF1976D2)).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HeaderCell("التاريخ", 115.dp)
                HeaderCell("الكارت / النوع", 150.dp)
                HeaderCell("القيمة", 100.dp)
                HeaderCell("المتجر / أونلاين", 185.dp)
                HeaderCell("التصنيف", 200.dp)
            }

            if (list.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("لا توجد معاملات في هذه الفترة.\nستظهر هنا تلقائيًا عند وصول رسائل البنك.", textAlign = TextAlign.Center)
                }
            } else {
                LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    items(list, key = { it.id }) { tx ->
                        TableRowItem(tx, onToggleOnline, onClickCategory)
                    }
                }
            }
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp) {
    Text(
        text = text,
        color = Color.White,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        modifier = Modifier.width(width).padding(horizontal = 4.dp),
        textAlign = TextAlign.Center
    )
}

@Composable
fun TableRowItem(
    tx: TransactionEntity,
    onToggleOnline: (TransactionEntity, Boolean) -> Unit,
    onClickCategory: (TransactionEntity) -> Unit
) {
    val fmt = remember { SimpleDateFormat("dd/MM/yy\nHH:mm", Locale.getDefault()) }
    val cardLabel = if (tx.cardNumber.isNotBlank()) "${tx.cardType}\n${tx.cardNumber}" else tx.cardType
    val isIpn = tx.cardType.equals("IPN TRANSFER", true)
    val catLabel = when {
        tx.mainCategory.isBlank() -> "اضغط للتصنيف +"
        tx.subCategory.isBlank() -> tx.mainCategory
        else -> "${tx.mainCategory}\n(${tx.subCategory})"
    }

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                fmt.format(Date(tx.timestamp)),
                fontSize = 12.sp,
                modifier = Modifier.width(115.dp).padding(horizontal = 4.dp),
                textAlign = TextAlign.Center
            )
            Column(Modifier.width(150.dp).padding(horizontal = 4.dp)) {
                Text(cardLabel, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (tx.bankName.isNotBlank()) {
                    Text(tx.bankName, fontSize = 10.sp, color = Color.Gray, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
            Text(
                "${tx.currency} ${formatMoney(tx.amount)}",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (tx.isCredit) Color(0xFF1565C0) else Color(0xFF2E7D32),
                modifier = Modifier.width(100.dp).padding(horizontal = 4.dp),
                textAlign = TextAlign.Center
            )
            Column(Modifier.width(185.dp).padding(horizontal = 4.dp)) {
                if (isIpn) {
                    Text("-", fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                } else {
                    Text(
                        tx.merchant.ifBlank { "-" },
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                        Checkbox(
                            checked = tx.isOnline,
                            onCheckedChange = { onToggleOnline(tx, it) },
                            modifier = Modifier.size(28.dp)
                        )
                        Text("أونلاين", fontSize = 10.sp)
                    }
                }
            }
            Box(
                Modifier.width(200.dp).padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (tx.mainCategory.isBlank()) Color(0xFFFFF3E0) else Color(0xFFE8F5E9))
                    .clickable { onClickCategory(tx) }
                    .padding(6.dp)
            ) {
                Text(
                    catLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        HorizontalDivider(color = Color(0xFFE0E0E0))
    }
}

@Composable
fun DashboardScreen(vm: MainViewModel) {
    val data by vm.dashboard.collectAsState()
    val start by vm.startDate.collectAsState()
    val end by vm.endDate.collectAsState()
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()) }

    fun pickDate(initial: Long?, isStart: Boolean) {
        val cal = Calendar.getInstance()
        if (initial != null) cal.timeInMillis = initial
        DatePickerDialog(
            context,
            { _, y, m, d ->
                val c = Calendar.getInstance()
                c.set(y, m, d, if (isStart) 0 else 23, if (isStart) 0 else 59, if (isStart) 0 else 59)
                c.set(Calendar.MILLISECOND, if (isStart) 0 else 999)
                if (isStart) vm.setDateRange(c.timeInMillis, end)
                else vm.setDateRange(start, c.timeInMillis)
            },
            cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("الفترة الزمنية (افتراضيًا كل المعاملات حتى اللحظة)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { pickDate(start, true) }, modifier = Modifier.weight(1f)) {
                        Text("من: ${if (start != null) dateFmt.format(Date(start!!)) else "البداية"}", fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = { pickDate(end, false) }, modifier = Modifier.weight(1f)) {
                        Text("إلى: ${if (end != null) dateFmt.format(Date(end!!)) else "الآن"}", fontSize = 11.sp)
                    }
                }
                if (start != null || end != null) {
                    TextButton(onClick = { vm.setDateRange(null, null) }) {
                        Text("إعادة تعيين إلى كل الفترات")
                    }
                }
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text("إجمالي المصروف", style = MaterialTheme.typography.labelLarge)
                Text("EGP ${formatMoney(data.totalSpent)}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))
                Text("عدد العمليات: ${data.count}", style = MaterialTheme.typography.bodySmall)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("1) الكريديت مقابل الكاش (ديبيت + IPN + Cash)", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                CreditVsCashPieChart(data.creditTotal, data.cashTotal)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("2) إجمالي المصروف حسب التصنيف الرئيسي (EGP)", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                CategoryBarChart(data.categoryTotals)
            }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("3) الكريديت الأونلاين مقابل الكريديت غير الأونلاين", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OnlineVsOfflineCredit(data.onlineCredit, data.offlineCredit)
            }
        }
    }
}

@Composable
fun CategoryPickerDialog(
    tx: TransactionEntity,
    categoriesFlow: StateFlow<List<CategoryEntity>>,
    onAddMain: (String) -> Unit,
    onAddSub: (String, String) -> Unit,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val categories by categoriesFlow.collectAsState()
    val mains = categories.map { it.mainName }.distinct()
    var selectedMain by remember { mutableStateOf(tx.mainCategory.ifBlank { mains.firstOrNull() ?: "" }) }
    val subs = categories.filter { it.mainName == selectedMain && it.subName.isNotBlank() }.map { it.subName }.distinct()
    var selectedSub by remember { mutableStateOf(tx.subCategory) }

    var addingMain by remember { mutableStateOf(false) }
    var addingSub by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تصنيف المعاملة") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("التصنيف الرئيسي:", fontWeight = FontWeight.Bold)
                FlowRowSimple(mains) { main ->
                    FilterChip(
                        selected = selectedMain == main,
                        onClick = {
                            selectedMain = main
                            selectedSub = ""
                        },
                        label = { Text(main, fontSize = 12.sp) }
                    )
                }
                TextButton(onClick = { addingMain = !addingMain; addingSub = false; newName = "" }) {
                    Text("+ إضافة تصنيف رئيسي")
                }
                if (addingMain) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("اسم التصنيف") }, modifier = Modifier.weight(1f), singleLine = true)
                        TextButton(onClick = {
                            if (newName.isNotBlank()) {
                                onAddMain(newName)
                                selectedMain = newName.trim()
                                selectedSub = ""
                                newName = ""
                                addingMain = false
                            }
                        }) { Text("إضافة") }
                    }
                }

                if (selectedMain.isNotBlank()) {
                    HorizontalDivider()
                    Text("التصنيف الفرعي:", fontWeight = FontWeight.Bold)
                    FlowRowSimple(listOf("") + subs) { sub ->
                        FilterChip(
                            selected = selectedSub == sub,
                            onClick = { selectedSub = sub },
                            label = { Text(if (sub.isBlank()) "بدون فرعي" else sub, fontSize = 12.sp) }
                        )
                    }
                    TextButton(onClick = { addingSub = !addingSub; addingMain = false; newName = "" }) {
                        Text("+ إضافة تصنيف فرعي داخل ($selectedMain)")
                    }
                    if (addingSub) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("اسم الفرعي") }, modifier = Modifier.weight(1f), singleLine = true)
                            TextButton(onClick = {
                                if (newName.isNotBlank()) {
                                    onAddSub(selectedMain, newName)
                                    selectedSub = newName.trim()
                                    newName = ""
                                    addingSub = false
                                }
                            }) { Text("إضافة") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedMain, selectedSub) }, enabled = selectedMain.isNotBlank()) {
                Text("حفظ التصنيف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowSimple(items: List<String>, content: @Composable (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.forEach { content(it) }
    }
}

@Composable
fun AddCashDialog(
    categoriesFlow: StateFlow<List<CategoryEntity>>,
    onAddMain: (String) -> Unit,
    onAddSub: (String, String) -> Unit,
    onSave: (Long, Double, String, String, Boolean, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val categories by categoriesFlow.collectAsState()
    val mains = categories.map { it.mainName }.distinct()
    var timestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var amountText by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf("EGP") }
    var merchant by remember { mutableStateOf("") }
    var isOnline by remember { mutableStateOf(false) }
    var main by remember { mutableStateOf(mains.firstOrNull() ?: "") }
    val subs = categories.filter { it.mainName == main && it.subName.isNotBlank() }.map { it.subName }.distinct()
    var sub by remember { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة معاملة كاش يدوية") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
                        DatePickerDialog(context, { _, y, m, d ->
                            val c = Calendar.getInstance().apply {
                                timeInMillis = timestamp
                                set(Calendar.YEAR, y)
                                set(Calendar.MONTH, m)
                                set(Calendar.DAY_OF_MONTH, d)
                            }
                            timestamp = c.timeInMillis
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("التاريخ: ${dateFmt.format(Date(timestamp))}")
                }
                OutlinedTextField(value = amountText, onValueChange = { amountText = it }, label = { Text("المبلغ") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("العملة") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = merchant, onValueChange = { merchant = it }, label = { Text("المتجر (اختياري)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isOnline, onCheckedChange = { isOnline = it })
                    Text("معاملة أونلاين")
                }
                HorizontalDivider()
                Text("التصنيف الرئيسي:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                DropdownSelector(mains, main) { main = it; sub = "" }
                if (subs.isNotEmpty()) {
                    Text("التصنيف الفرعي:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    DropdownSelector(listOf("") + subs, sub) { sub = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = amountText.toDoubleOrNull()?.let { it > 0 } == true,
                onClick = {
                    val amt = amountText.replace(",", ".").toDoubleOrNull() ?: return@TextButton
                    onSave(timestamp, amt, currency, merchant, isOnline, main, sub)
                }
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
fun DropdownSelector(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
            Text(selected.ifBlank { "اختر..." }, modifier = Modifier.weight(1f))
            Text("▼")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(text = { Text(opt.ifBlank { "بدون فرعي" }) }, onClick = {
                    onSelect(opt)
                    expanded = false
                })
            }
        }
    }
}

private fun exportExcel(context: Context, list: List<TransactionEntity>) {
    if (list.isEmpty()) return
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val headers = listOf("التاريخ", "البنك", "نوع ورقم الكارت", "القيمة", "العملة", "المتجر", "أونلاين", "التصنيف الرئيسي", "التصنيف الفرعي", "الرصيد المتبقي")
    val rows = list.map {
        listOf(
            fmt.format(Date(it.timestamp)),
            it.bankName,
            (it.cardType + " " + it.cardNumber).trim(),
            formatMoney(it.amount),
            it.currency,
            it.merchant,
            if (it.isOnline) "نعم" else "لا",
            it.mainCategory,
            it.subCategory,
            it.availableBalance?.let { b -> formatMoney(b) } ?: ""
        )
    }
    val dir = context.getExternalFilesDir(null) ?: context.filesDir
    val file = File(dir, "transactions_${System.currentTimeMillis()}.xlsx")
    FileOutputStream(file).use { XlsxWriter.write(it, headers, rows) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "حفظ / مشاركة Excel"))
}