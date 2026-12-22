package com.kazim.hesabketab

import org.junit.Assert.*
import org.junit.Test

class LedgerTest {
    @Test fun dailyExpensesCountOnceInMonth() {
        val ledger = Ledger("100".toBigDecimal(), listOf(
            Entry(0, "rent", "120".toBigDecimal()),
            Entry(2, "bread", "1.25".toBigDecimal()),
            Entry(2, "milk", "2.25".toBigDecimal()),
            Entry(3, "bus", "1.00".toBigDecimal())
        ))
        assertEquals("124.50", ledger.spent.toPlainString())
        assertEquals("-24.50", ledger.available.toPlainString())
        assertEquals("3.50", ledger.total(2).toPlainString())
        assertEquals("4.50", ledger.daily.toPlainString())
        assertEquals("0", ledger.total(1).toPlainString())
    }

    @Test fun parseAmounts() {
        assertEquals("123.45", amount("۱۲٣٫۴۵")?.toPlainString())
        listOf("-1", "0.001", "1e3", "").forEach { assertNull(amount(it)) }
    }

    @Test fun changingFundsLeavesDailyTotalsIntact() {
        val book = Ledger(entries = listOf(Entry(31, "bus", 25.toBigDecimal())))
        val updated = book.copy(funds = 500.toBigDecimal())
        assertEquals(500.toBigDecimal(), updated.resources)
        assertEquals(475.toBigDecimal(), updated.available)
        assertEquals(book.daily, updated.total(31))
    }
}

class FinanceTest {
    @Test fun allowanceAndDebt() {
        val book = Ledger(1000.toBigDecimal(), listOf(
            Entry(INCOME, "salary", 500.toBigDecimal()),
            Entry(0, "rent", 200.toBigDecimal()),
            Entry(1, "bread", 100.toBigDecimal()),
            Entry(SAVING, "goal", 400.toBigDecimal()),
            Entry(LEND, "loan", 900.toBigDecimal(), paid = 450.toBigDecimal())
        ), budget = 800.toBigDecimal())
        assertEquals("500", book.income.toPlainString())
        assertEquals("1500", book.resources.toPlainString())
        assertEquals(book.available, book.copy(budget = 0.toBigDecimal()).available)
        assertEquals("800", book.available.toPlainString())
        assertEquals("166.66", book.allowance(3).toPlainString())
        assertEquals("450", book.outstanding(LEND).toPlainString())
        assertEquals("0.00", book.copy(budget = 1.toBigDecimal()).allowance(3).toPlainString())
    }

    @Test fun backupRoundTrip() {
        val data = "حساب‌های ماه قبل"
        val bytes = Backup.encrypt(data, "password1")
        assertEquals(data, Backup.decrypt(bytes, "password1"))
        assertTrue(runCatching { Backup.decrypt(bytes, "password2") }.isFailure)
        bytes[bytes.lastIndex] = (bytes.last() + 1).toByte()
        assertTrue(runCatching { Backup.decrypt(bytes, "password1") }.isFailure)
    }
}

class PlanTest {
    private val food = Entry(PLAN, "خوراک", 1000.toBigDecimal(), planId = "food")
    private val travel = Entry(PLAN, "سفر", 500.toBigDecimal(), planId = "travel")

    @Test fun plansDoNotSpendAndUnusedLimitsCannotMaskOverruns() {
        val book = Ledger(3000.toBigDecimal(), listOf(food, travel,
            Entry(2, "نان", 300.toBigDecimal(), planId = "food"),
            Entry(1, "برنج", 800.toBigDecimal(), planId = "food"),
            Entry(2, "گل", 100.toBigDecimal())))
        val comparison = PlanComparison(book.entries)
        assertEquals(1500.toBigDecimal(), comparison.planned)
        assertEquals(1200.toBigDecimal(), book.spent)
        assertEquals(1800.toBigDecimal(), book.available)
        val second = comparison.forDay(2)
        assertEquals("50", second.percent)
        assertEquals(200.toBigDecimal(), second.within)
        assertEquals(100.toBigDecimal(), second.excess)
        assertEquals(100.toBigDecimal(), second.outside)
        assertEquals(book.daily, comparison.total.actual)
        assertEquals(1100.toBigDecimal(), comparison.spent(food))
        assertNull(comparison.forDay(3).percent)
    }

    @Test fun onlyUniqueTitlesMatchAndRemovedItemsBecomeUnplanned() {
        val row = Entry(4, "نان", 40.toBigDecimal(), planId = "food")
        val comparison = PlanComparison(listOf(food, row))
        assertEquals(food, comparison.suggest(" خوراک "))
        assertNull(PlanComparison(listOf(food, travel.copy(title = "خوراک"))).suggest("خوراک"))
        assertEquals(row.cost, PlanComparison(listOf(row)).total.outside)
        assertEquals(row.cost, PlanComparison(listOf(food.copy(title = "جدید"), row)).total.within)
    }
}
