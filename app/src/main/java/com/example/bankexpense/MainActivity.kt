package com.example.bankexpense

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.bankexpense.data.Transaction
import com.example.bankexpense.excel.XlsxWriter
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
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
        setContent { MaterialTheme { MainScreen() } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(vm: MainViewModel = viewModel()) {
    val transactions by vm.transactions.collectAsState()
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("الكل", "كريديت", "ديبيت", "IPN")

    val filtered = when (tab) {
        1 -> transactions.filter { it.transactionType == "CREDIT_CARD" }
        2 -> transactions.filter { it.transactionType == "DEBIT_CARD" }
        3 -> transactions.filter { it.transactionType == "IPN_TRANSFER" }
        else -> transactions
    }

    val context = LocalContext.current

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text("مصروفاتي") })
                TabRow(selectedTabIndex = tab) {
                    tabs.forEachIndexed { i, title ->
                        Tab(selected = tab == i, onClick = { tab = i }, text = { Text(title) })
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { exportExcel(context, filtered) },
                icon = { Icon(Icons.Default.Share, null) },
                text = { Text("تصدير Excel") }
            )
        }
    ) { padding ->
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("لا توجد معاملات بعد.\nستظهر تلقائيًا عند وصول رسائل بنكية.")
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered) { tx -> TransactionCard(tx) }
            }
        }
    }
}

@Composable
fun TransactionCard(tx: Transaction) {
    val date = remember(tx.timestamp) {
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(tx.timestamp))
    }
    val typeLabel = when (tx.transactionType) {
        "CREDIT_CARD" -> "كريديت كارد"
        "DEBIT_CARD" -> "ديبيت كارد"
        "IPN_TRANSFER" -> "IPN Transfer"
        else -> tx.transactionType
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${tx.amount} EGP", style = MaterialTheme.typography.titleMedium)
                Text(typeLabel, style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("الفئة: ${tx.category}", style = MaterialTheme.typography.bodySmall)
                Text(date, style = MaterialTheme.typography.bodySmall)
            }
            tx.merchant?.let { Text("التاجر: $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

private fun exportExcel(context: android.content.Context, list: List<Transaction>) {
    if (list.isEmpty()) return
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
    val headers = listOf("التاريخ", "المبلغ", "النوع", "الفئة", "التاجر")
    val rows = list.map { listOf(fmt.format(Date(it.timestamp)), it.amount.toString(), it.transactionType, it.category, it.merchant ?: "") }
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