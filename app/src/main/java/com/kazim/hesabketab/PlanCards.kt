package com.kazim.hesabketab

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.math.BigDecimal

@Composable
fun PlanCard(comparison: PlanComparison, name: String, add: () -> Unit, edit: (Int) -> Unit) {
    Surface(shape = RoundedCornerShape(18.dp), shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            ReportHeader("برنامهٔ مصارف $name", "ماهانه", violet)
            if (comparison.plans.isEmpty()) {
                Text("فهرست خریدها و مبلغ پیش‌بینی‌شدهٔ هر مورد را اینجا بنویسید. فقط مصرف واقعی از موجودی کم می‌شود.",
                    Modifier.padding(vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
            } else {
                Line("جمع برنامه", comparison.planned)
                Line("مصرف واقعی روزها", comparison.total.actual)
                MatchSummary(comparison.total)
            }
            OutlinedButton(add, Modifier.fillMaxWidth()) { Text("＋ افزودن به برنامهٔ ماه") }
            comparison.plans.forEach { (index, plan) ->
                val used = comparison.spent(plan)
                val left = plan.cost - used
                HorizontalDivider(Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Column(Modifier.fillMaxWidth().clickable { edit(index) }.padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(plan.title, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Text(plan.category + if (plan.repeats) " • هر ماه" else "", style = MaterialTheme.typography.bodySmall)
                        Symbol("ماه بعد", 16)
                    }
                    Text("مصرف ${used.money()} از ${plan.cost.money()}", style = MaterialTheme.typography.bodyMedium)
                    val over = left.signum() < 0
                    val color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    LinearProgressIndicator(progress = { (used.toFloat() / plan.cost.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(), color = color)
                    Text(difference(left), color = color, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun difference(left: BigDecimal) = when (left.signum()) {
    -1 -> "${left.abs().money()} بیشتر از برنامه"
    0 -> "تمام مبلغ برنامه مصرف شد"
    else -> "${left.money()} باقی مانده"
}

@Composable
fun MatchSummary(totals: MatchTotals) {
    val percent = totals.percent ?: return
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text("${percent.fa()}٪ مطابق برنامهٔ ماه", fontWeight = FontWeight.Bold)
            Line("در محدودهٔ برنامه", totals.within)
            if (totals.excess.signum() > 0) Line("بیشتر از برنامه", totals.excess)
            if (totals.outside.signum() > 0) Line("خارج از فهرست", totals.outside)
        }
    }
}

@Composable
fun PlanPicker(comparison: PlanComparison, selected: Entry?, value: BigDecimal?, old: Entry?, select: (Entry?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Text("مورد مربوط در برنامهٔ ماه", fontWeight = FontWeight.SemiBold)
    Box {
        OutlinedButton({ expanded = true }, Modifier.fillMaxWidth()) {
            Text(selected?.title ?: "خارج از فهرست", Modifier.weight(1f))
            Text("▾")
        }
        DropdownMenu(expanded, { expanded = false }, modifier = Modifier.heightIn(max = 280.dp)) {
            DropdownMenuItem(text = { Text("خارج از فهرست") }, onClick = { select(null); expanded = false })
            comparison.plans.forEach { (_, plan) ->
                DropdownMenuItem(text = {
                    Column {
                        Text(plan.title)
                        Text("${plan.category} • ${plan.cost.money()}", style = MaterialTheme.typography.bodySmall)
                    }
                }, onClick = { select(plan); expanded = false })
            }
        }
    }
    if (selected != null) {
        val previously = if (old?.planId == selected.planId) old.cost else BigDecimal.ZERO
        val revised = comparison.spent(selected) - previously + (value ?: BigDecimal.ZERO)
        val left = selected.cost - revised
        Text("جمع ماه با این خرید • ${revised.money()} از ${selected.cost.money()}", fontSize = 13.sp)
        Text(difference(left), color = if (left.signum() < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
    }
}
