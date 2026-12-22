package com.kazim.hesabketab

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal

@Composable
private fun ReportGroup(
    title: String, icon: String, tint: Color, amount: BigDecimal,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { ReportHeader(title, icon, tint) }
                Text(amount.money(), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            HorizontalDivider(Modifier.padding(vertical = 9.dp), color = MaterialTheme.colorScheme.outlineVariant)
            content()
        }
    }
}

@Composable
private fun DetailRow(label: String, subtitle: String, value: BigDecimal, tint: Color, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = open).padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(8.dp).background(tint, RoundedCornerShape(4.dp)))
        Column(Modifier.weight(1f)) {
            Text(label, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(value.money(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Symbol("ماه بعد", 16, MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun MonthDays(month: String, days: Map<Int, List<Entry>>, total: BigDecimal, open: (Int) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    ReportGroup("جمع مصارف روزانه", "روزانه", violet, total) {
        if (days.isEmpty()) Text("این ماه هنوز مصرف روزانه ندارید.", style = MaterialTheme.typography.bodyMedium)
        days.entries.take(if (expanded) days.size else 3).forEach { (day, rows) ->
            DetailRow("$day $month".fa(), "${rows.size} مورد مصرف".fa(), rows.sumOf { it.cost }, violet) { open(day) }
        }
        if (days.size > 3) TextButton({ expanded = !expanded }, Modifier.fillMaxWidth()) {
            Text(if (expanded) "نمایش کمتر" else "نمایش هر ${days.size} روز".fa())
        }
    }
}

@Composable
fun MonthExtras(book: Ledger, edit: (Int) -> Unit) {
    ReportGroup("مصارف قبلی بدون تاریخ", "ماهانه", rose, book.total(0)) {
        val indices = book.entries.indices.filter { book.entries[it].day == 0 }
        if (indices.isEmpty()) Text("برای ثبت مواردی مثل کرایه روی ＋ بزنید.", style = MaterialTheme.typography.bodyMedium)
        indices.forEach { i ->
            val row = book.entries[i]
            DetailRow(row.title, row.category + if (row.repeats) " • هر ماه" else "", row.cost, rose) { edit(i) }
        }
    }
}

private data class Loan(val month: Int, val index: Int, val entry: Entry) {
    val remaining = entry.cost - entry.paid
    val settled = remaining.signum() == 0
}

@Composable
fun LoanCards(store: MonthStore, book: Ledger, month: Int, add: (Int) -> Unit, open: (Int, Int) -> Unit) {
    val loans = remember(book, month) {
        store.monthsSaved().reversed().flatMap { m ->
            store.load(m).entries.mapIndexedNotNull { i, row ->
                if (row.day == BORROW || row.day == LEND) Loan(m, i, row) else null
            }
        }.sortedBy { it.settled }
    }
    Text("ماندهٔ قرض‌ها در همهٔ ماه‌ها", fontWeight = FontWeight.Bold)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(BORROW, LEND).forEach { type ->
            val borrowed = type == BORROW
            Surface({ add(type) }, Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                color = if (borrowed) Color(0xFF696EDB) else aqua,
                contentColor = if (borrowed) Color.White else Color(0xFF103F4B)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (borrowed) "بدهی من" else "طلب من", fontSize = 14.sp)
                    Text(loans.filter { it.entry.day == type }.sumOf { it.remaining }.money(),
                        fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    HorizontalDivider(color = LocalContentColor.current.copy(alpha = .25f))
                    Text("＋ ${kinds[type]}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
    Text("قرض‌ها جدا از موجودی حساب می‌شوند. برای ویرایش یا تسویه، کارت شخص را بزنید.",
        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    if (loans.isEmpty()) Surface(shape = RoundedCornerShape(16.dp)) {
        Text("هنوز قرضی ثبت نشده است.", Modifier.fillMaxWidth().padding(20.dp))
    }
    loans.forEach { loan ->
        val row = loan.entry
        val tint = if (row.day == BORROW) violet else aqua
        Surface({ open(loan.month, loan.index) }, shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(row.title, fontWeight = FontWeight.Bold)
                        Text("${kinds[row.day]} • ${months[loan.month % 12]} ${loan.month / 12}".fa(),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = (if (loan.settled) aqua else tint).copy(alpha = .18f)) {
                        Text(when {
                            loan.settled -> "تسویه شد"
                            row.paid.signum() > 0 -> "بخشی پرداخت شد"
                            else -> "تسویه نشده"
                        }, Modifier.padding(horizontal = 10.dp, vertical = 5.dp), fontSize = 12.sp)
                    }
                }
                Line("مانده", loan.remaining)
                val fraction = if (loan.settled) 1f else row.paid.toFloat() / row.cost.toFloat()
                LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(),
                    color = tint, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("اصل قرض" to row.cost, "تسویه‌شده" to row.paid).forEach { (label, value) ->
                        Column(Modifier.weight(1f)) {
                            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            Text(value.money(), fontWeight = FontWeight.Medium, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
