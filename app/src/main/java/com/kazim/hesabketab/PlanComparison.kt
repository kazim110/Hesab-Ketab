package com.kazim.hesabketab

import java.math.BigDecimal
import java.math.RoundingMode

data class MatchTotals(
    val within: BigDecimal = BigDecimal.ZERO,
    val excess: BigDecimal = BigDecimal.ZERO,
    val outside: BigDecimal = BigDecimal.ZERO
) {
    val actual get() = within + excess + outside
    val percent get() = if (actual.signum() == 0) null else
        within.movePointRight(2).divide(actual, 1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    operator fun plus(other: MatchTotals) =
        MatchTotals(within + other.within, excess + other.excess, outside + other.outside)
}

// Allocate each purchase against its own allowance, in day and then recording order.
// Unused money in one item cannot conceal overspending in another.
class PlanComparison(val entries: List<Entry>) {
    val plans = entries.withIndex().filter { it.value.day == PLAN }
    val byId = plans.associate { it.value.planId to it.value }
    val planned = plans.sumOf { it.value.cost }
    private val used = mutableMapOf<String, BigDecimal>()
    private val days = mutableMapOf<Int, MatchTotals>()
    private val purchases = mutableMapOf<Int, MatchTotals>()
    val total: MatchTotals

    init {
        for ((index, row) in entries.withIndex().filter { it.value.day > 0 }.sortedBy { it.value.day }) {
            val plan = byId[row.planId]
            val result = if (plan == null) MatchTotals(outside = row.cost) else {
                val prior = spent(plan)
                val within = row.cost.min((plan.cost - prior).max(BigDecimal.ZERO))
                used[plan.planId] = prior + row.cost
                MatchTotals(within, row.cost - within)
            }
            purchases[index] = result
            days[row.day] = forDay(row.day) + result
        }
        total = days.values.fold(MatchTotals(), MatchTotals::plus)
    }

    fun spent(plan: Entry) = used[plan.planId] ?: BigDecimal.ZERO
    fun forDay(day: Int) = days[day] ?: MatchTotals()
    fun purchase(index: Int) = purchases.getValue(index)
    fun suggest(title: String): Entry? =
        plans.singleOrNull { it.value.title.trim().equals(title.trim(), ignoreCase = true) }?.value
}
