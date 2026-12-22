package com.kazim.hesabketab

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import java.math.BigDecimal

@Composable
fun Choices(values: List<String>, selected: String, change: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEach { FilterChip(it == selected, { change(it) }, { Text(it) }) }
    }
}

@Composable
private fun Meter(label: String, value: BigDecimal, limit: BigDecimal) {
    Line(label, value)
    val fraction = if (limit.signum() > 0) value.toFloat() / limit.toFloat() else 0f
    val animated = chartMotion(fraction.coerceIn(0f, 1f))
    LinearProgressIndicator(progress = { animated },
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}

@Composable
fun Dashboard(store: MonthStore, book: Ledger, month: Int, section: String, navigate: (String) -> Unit, days: Int,
              add: (Int) -> Unit, edit: (Int) -> Unit, save: (Ledger) -> Unit, open: (Int, Int) -> Unit) {
    var plan by rememberSaveable { mutableStateOf<PlanField?>(null) }
    val period = "${months[month % 12]} ${month / 12}".fa()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(15.dp)) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("خلاصه","قرض‌ها","جستجو").forEach { label ->
                    val active = section == label
                    Surface({ navigate(label) }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                        color = if (active) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent) {
                        Row(Modifier.heightIn(min = 42.dp), horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically) {
                            if (label == "جستجو") Symbol(label, 16)
                            Text(label, Modifier.padding(horizontal = 4.dp), fontSize = 14.sp,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        when (section) {
            "خلاصه" -> {
                Overview(book, days, { plan = PlanField.LIMIT }, add)
                Panel {
                    ReportHeader("پس‌انداز $period", "پس‌انداز", aqua)
                    Line("پول کنارگذاشته‌شده", book.total(SAVING))
                    if (book.goal.signum() > 0) {
                        Line("هدف ماه", book.goal)
                        val saved = book.total(SAVING)
                        val ratio = chartMotion((saved.toFloat() / book.goal.toFloat()).coerceIn(0f, 1f))
                        LinearProgressIndicator(progress = { ratio }, modifier = Modifier.fillMaxWidth(), color = aqua)
                        if (saved >= book.goal) Text("به هدف این ماه رسیدید.", color = MaterialTheme.colorScheme.primary)
                        else Line("باقی‌مانده تا هدف", book.goal - saved)
                    } else {
                        Text("برای پس‌انداز کردن نیازی به تعیین هدف نیست.", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton({ plan = PlanField.GOAL }) {
                        Text(if (book.goal.signum() > 0) "ویرایش هدف ماه" else "تعیین هدف ماه")
                    }
                    Records(book, SAVING, edit)
                }
                Panel {
                    ReportHeader("درآمد $period", "درآمد", violet)
                    Line("مجموع دریافتی‌ها", book.income)
                    Records(book, INCOME, edit)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Line("موجودی اول ماه", book.funds)
                    TextButton({ edit(-2) }) { Text("تنظیم موجودی اول ماه") }
                }
                Panel {
                    ReportHeader("سقف مصرف $period", "گزارش", rose)
                    if (book.budget.signum() > 0) {
                        Meter("مصرف از ${book.budget.money()}", book.spent, book.budget)
                        if (book.spent >= book.budget * "0.8".toBigDecimal())
                            Text(if (book.spent >= book.budget) "سقف مصرف تمام شده است" else "حداقل ۸۰٪ سقف مصرف استفاده شده است",
                                color = MaterialTheme.colorScheme.error)
                    } else Text("تعیین سقف مصرف اختیاری است.", style = MaterialTheme.typography.bodySmall)
                    TextButton({ plan = PlanField.LIMIT }) { Text("تنظیم سقف مصرف") }
                }
            }
            "گزارش" -> {
                Panel {
                    Text("سهم دسته‌ها از مصارف", fontWeight = FontWeight.Bold)
                    Breakdown(book)
                }
                Panel {
                    Text("مصارف شش ماه اخیر", fontWeight = FontWeight.Bold)
                    val history = remember(book, month) { (month downTo month - 5).map { it to store.load(it).spent } }
                    Trend(history)
                    val max = history.maxOf { it.second }
                    history.forEach { (m, value) -> Meter("${months[m%12]} ${m/12}".fa(), value, max) }
                }
            }
            "قرض‌ها" -> LoanCards(store, book, month, add, open)
            else -> Search(book, edit)
        }
    }
    plan?.let { field ->
        val goal = field == PlanField.GOAL
        val current = if (goal) book.goal else book.budget
        var raw by rememberSaveable(field, month) { mutableStateOf(current.toPlainString()) }
        AlertDialog(onDismissRequest = { plan = null },
            title = { Text(if (goal) "هدف پس‌انداز $period" else "سقف مصرف $period") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (goal) "تا پایان این ماه چقدر می‌خواهید کنار بگذارید؟ تعیین هدف از موجودی کم نمی‌کند."
                        else "سقف مصرف فقط برای کنترل خرج است و پولی به حساب اضافه نمی‌کند.")
                    NumberField("مبلغ به ${LocalCurrency.current}", raw) { raw = it }
                    Text(if (goal) "با وارد کردن صفر، هدف حذف می‌شود و پس‌اندازهای ثبت‌شده باقی می‌مانند."
                        else "برای برداشتن سقف، صفر وارد کنید.", style = MaterialTheme.typography.bodySmall)
                }
            }, confirmButton = { Button({
                val value = requireNotNull(amount(raw))
                save(if (goal) book.copy(goal = value) else book.copy(budget = value))
                plan = null
            }, enabled = amount(raw) != null) { Text("ذخیره") } },
            dismissButton = { TextButton({ plan = null }) { Text("انصراف") } })
    }
}

private enum class PlanField { LIMIT, GOAL }

@Composable
private fun Records(book: Ledger, type: Int, edit: (Int) -> Unit) {
    val indices = book.entries.indices.filter { book.entries[it].day == type }
    if (indices.isEmpty()) return
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    indices.reversed().forEach { index ->
        val record = book.entries[index]
        Row(Modifier.fillMaxWidth().clickable { edit(index) }.heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(record.title, Modifier.weight(1f))
            Text(record.cost.money(), fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(6.dp))
            Symbol("ماه بعد", 15, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun NumberField(label: String, value: String, modifier: Modifier = Modifier, update: (String) -> Unit) {
    OutlinedTextField(value, update, modifier, label = { Text(label) }, singleLine = true,
        isError = value.isNotBlank() && amount(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
}

@Composable
private fun Search(book: Ledger, edit: (Int) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf("") }
    var min by rememberSaveable { mutableStateOf("") }
    var max by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("همه") }
    Panel {
        OutlinedTextField(query, { query = it }, label = { Text("عنوان در ماه انتخاب‌شده") }, singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            NumberField("روز", day, Modifier.weight(1f)) { day = it }
            NumberField("از مبلغ", min, Modifier.weight(1f)) { min = it }
            NumberField("تا مبلغ", max, Modifier.weight(1f)) { max = it }
        }
        Choices(listOf("همه") + categories, category) { category = it }
        val matches = book.entries.indices.filter {
            val row = book.entries[it]
            row.title.contains(query.trim(), ignoreCase = true) &&
                (day.isBlank() || row.day == day.latin().toIntOrNull()) &&
                (min.isBlank() || amount(min)?.let { row.cost >= it } == true) &&
                (max.isBlank() || amount(max)?.let { row.cost <= it } == true) &&
                (category == "همه" || (row.day >= 0 || row.day == PLAN) && row.category == category)
        }
        Text("${matches.size} نتیجه".fa())
        matches.forEach { i ->
            val row = book.entries[i]
            val label = kinds[row.day] ?: if (row.day == PLAN) "برنامهٔ ماه" else if (row.day == 0) "مصرف قبلی" else "روز ${row.day}".fa()
            Line("${row.title} • $label", row.cost) { edit(i) }
        }
    }
}
