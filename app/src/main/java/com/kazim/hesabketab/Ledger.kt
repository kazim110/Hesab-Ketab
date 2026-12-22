package com.kazim.hesabketab

import java.math.BigDecimal

val months = "حمل ثور جوزا سرطان اسد سنبله میزان عقرب قوس جدی دلو حوت".split(" ")

fun String.latin() = map { it.digitToIntOrNull()?.digitToChar() ?: it }.joinToString("")
fun String.fa() = map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")
fun amount(raw: String): BigDecimal? {
    val value = raw.trim().latin().replace('٫', '.')
    if (!Regex("""[0-9]{1,12}(\.[0-9]{1,2})?""").matches(value)) return null
    return value.toBigDecimal()
}

// Day zero is an undated expense. Positive days belong to the same monthly total.
const val PLAN = -5
const val INCOME = -1
const val SAVING = -2
const val BORROW = -3
const val LEND = -4
val categories = listOf("سایر", "خوراک", "خانه", "ترانسپورت", "صحت", "آموزش", "اینترنت", "پوشاک", "تفریح")
val kinds = mapOf(INCOME to "درآمد", SAVING to "پس‌انداز", BORROW to "قرض گرفته", LEND to "قرض داده")
data class Entry(
    val day: Int, val title: String, val cost: BigDecimal,
    val category: String = "سایر", val paid: BigDecimal = BigDecimal.ZERO,
    val repeatId: String = "", val repeats: Boolean = false, val projected: Boolean = false,
    val planId: String = ""
)
data class Ledger(
    val funds: BigDecimal = BigDecimal.ZERO, val entries: List<Entry> = emptyList(),
    val budget: BigDecimal = BigDecimal.ZERO, val goal: BigDecimal = BigDecimal.ZERO,
    val skipped: Set<String> = emptySet()
) {
    fun total(day: Int) = entries.filter { it.day == day }.sumOf { it.cost }
    val daily = entries.filter { it.day > 0 }.sumOf { it.cost }
    val income = total(INCOME)
    val resources = funds + income
    val spent = daily + total(0)
    val available = resources - spent - total(SAVING)
    val remaining = if (budget.signum() > 0) available.min(budget - spent) else available
    fun allowance(days: Int) = remaining.max(BigDecimal.ZERO)
        .divide(days.toBigDecimal(), 2, java.math.RoundingMode.DOWN)
    fun outstanding(kind: Int) = entries.filter { it.day == kind }.sumOf { it.cost - it.paid }
}
