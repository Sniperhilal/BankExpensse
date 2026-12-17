package com.example.bankexpense.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Locale

fun formatMoney(v: Double): String =
    if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.2f", v)

@Composable
fun CreditVsCashPieChart(credit: Double, cash: Double) {
    val total = credit + cash
    val creditPct = if (total > 0) credit / total * 100 else 0.0
    val cashPct = if (total > 0) cash / total * 100 else 0.0
    val creditColor = Color(0xFF1E88E5)
    val cashColor = Color(0xFF43A047)

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.size(180.dp)) {
            val stroke = 40.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)
            if (total <= 0) {
                drawArc(Color.LightGray, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            } else {
                val creditSweep = (creditPct * 3.6).toFloat()
                drawArc(creditColor, -90f, creditSweep, false, topLeft, arcSize, style = Stroke(stroke))
                drawArc(cashColor, -90f + creditSweep, 360f - creditSweep, false, topLeft, arcSize, style = Stroke(stroke))
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            LegendItem("كريديت", credit, creditPct, creditColor)
            LegendItem("كاش (ديبيت + IPN + Cash)", cash, cashPct, cashColor)
        }
    }
}

@Composable
fun LegendItem(label: String, value: Double, pct: Double, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(6.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text("EGP ${formatMoney(value)} (${String.format(Locale.US, "%.1f", pct)}%)", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun CategoryBarChart(items: List<Pair<String, Double>>) {
    if (items.isEmpty()) {
        Text("لا توجد بيانات", style = MaterialTheme.typography.bodySmall)
        return
    }
    val maxVal = items.maxOf { it.second }.coerceAtLeast(1.0)
    val total = items.sumOf { it.second }.coerceAtLeast(1.0)
    val colors = listOf(
        Color(0xFF1E88E5), Color(0xFF43A047), Color(0xFFFB8C00), Color(0xFF8E24AA),
        Color(0xFFE53935), Color(0xFF00ACC1), Color(0xFF6D4C41), Color(0xFF3949AB)
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEachIndexed { idx, (name, valAmt) ->
            val color = colors[idx % colors.size]
            val fraction = (valAmt / maxVal).toFloat().coerceIn(0.02f, 1f)
            val pct = valAmt / total * 100
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("EGP ${formatMoney(valAmt)} (${String.format(Locale.US, "%.1f", pct)}%)", style = MaterialTheme.typography.labelSmall)
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xFFE0E0E0))) {
                    Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(color))
                }
            }
        }
    }
}

@Composable
fun OnlineVsOfflineCredit(online: Double, offline: Double) {
    val total = online + offline
    val onlinePct = if (total > 0) online / total * 100 else 0.0
    val offlinePct = if (total > 0) offline / total * 100 else 0.0
    val onlineColor = Color(0xFF00897B)
    val offlineColor = Color(0xFF5E35B1)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color(0xFFE0F2F1)).padding(12.dp)
            ) {
                Text("كريديت أونلاين", style = MaterialTheme.typography.labelMedium, color = onlineColor)
                Text("EGP ${formatMoney(online)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${String.format(Locale.US, "%.1f", onlinePct)}%", style = MaterialTheme.typography.bodySmall)
            }
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(Color(0xFFEDE7F6)).padding(12.dp)
            ) {
                Text("كريديت غير أونلاين", style = MaterialTheme.typography.labelMedium, color = offlineColor)
                Text("EGP ${formatMoney(offline)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${String.format(Locale.US, "%.1f", offlinePct)}%", style = MaterialTheme.typography.bodySmall)
            }
        }
        if (total > 0) {
            val onlineFrac = (onlinePct / 100.0).toFloat().coerceIn(0f, 1f)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                if (onlineFrac > 0f) Box(Modifier.weight(onlineFrac).fillMaxHeight().background(onlineColor))
                if (1f - onlineFrac > 0f) Box(Modifier.weight(1f - onlineFrac).fillMaxHeight().background(offlineColor))
            }
        }
    }
}