package com.kazim.hesabketab

import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asAndroidBitmap
import android.icu.util.Calendar
import android.icu.util.ULocale
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*

class DesignTest {
    @get:Rule val ui = createComposeRule()

    @Test fun sampleScreens() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val prefs = context.getSharedPreferences("visual-test-only", 0)
        prefs.edit().clear().commit()
        val store = MonthStore(prefs)
        val now = Calendar.getInstance(ULocale("fa_AF@calendar=persian"))
        val month = now.get(Calendar.YEAR)*12 + now.get(Calendar.MONTH)
        val day = now.get(Calendar.DATE)
        listOf(24000, 16000, 23000, 12500, 18500).forEachIndexed { index, n ->
            store.save(month - 5 + index, Ledger(entries = listOf(Entry(0,"خانه",n.toBigDecimal()))))
        }
        val data = listOf(
            Entry(PLAN, "خرید خانه", 6000.toBigDecimal(), "خوراک", planId = "food"),
            Entry(PLAN, "رفت‌وآمد", 3000.toBigDecimal(), "ترانسپورت", planId = "ride"),
            Entry(PLAN, "کرایهٔ خانه", 8000.toBigDecimal(), "خانه", planId = "rent"),
            Entry(PLAN, "کورس زبان", 2500.toBigDecimal(), "آموزش", planId = "class"),
            Entry(day, "خرید میوه", 450.toBigDecimal(), "خوراک", planId = "food"),
            Entry(day, "کرایهٔ تاکسی", 150.toBigDecimal(), "ترانسپورت", planId = "ride"),
            Entry(day, "کتاب", 600.toBigDecimal(), "آموزش"),
            Entry(2, "خواروبار", 2950.toBigDecimal(), "خوراک", planId = "food"),
            Entry(5, "سرویس موتر", 2250.toBigDecimal(), "ترانسپورت", planId = "ride"),
            Entry(14, "خرید هفته", 1800.toBigDecimal(), "خوراک", planId = "food"),
            Entry(19, "مواد غذایی", 700.toBigDecimal(), "خوراک", planId = "food"),
            Entry(23, "نان و شیر", 600.toBigDecimal(), "خوراک", planId = "food"),
            Entry(1, "کرایه", 8000.toBigDecimal(), "خانه", planId = "rent"),
            Entry(4, "کورس", 2500.toBigDecimal(), "آموزش", planId = "class"),
            Entry(INCOME, "معاش", 35000.toBigDecimal()),
            Entry(INCOME, "کار اضافی", 5000.toBigDecimal()),
            Entry(SAVING, "سفر", 3500.toBigDecimal()),
            Entry(SAVING, "تحصیل", 1500.toBigDecimal()),
            Entry(BORROW, "احمد", 6000.toBigDecimal(), paid = 2500.toBigDecimal()),
            Entry(LEND, "مریم", 3000.toBigDecimal()),
            Entry(LEND, "علی", 1000.toBigDecimal(), paid = 1000.toBigDecimal())
        )
        store.save(month, Ledger(5000.toBigDecimal(), data, 32000.toBigDecimal(), 8000.toBigDecimal()))
        var dark by androidx.compose.runtime.mutableStateOf(false)
        ui.setContent { AccountTheme(dark) { Accounts(store, prefs = prefs) } }
        fun capture(name: String) {
            ui.mainClock.advanceTimeBy(600)
            ui.waitForIdle()
            val image = ui.onRoot().captureToImage().asAndroidBitmap()
            context.cacheDir.resolve("$name.png").outputStream().use {
                image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        }
        capture("overview")
        ui.onNodeWithText("تنظیم موجودی اول ماه").performScrollTo()
        capture("home-cards")
        ui.onNodeWithText("گزارش").performClick()
        ui.onNodeWithText("جمع ماه").assertExists()
        capture("report")
        ui.onNodeWithText("روزانه").performClick()
        ui.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("خرید میوه"))
        capture("journal")
        ui.onNodeWithText("خرید میوه").performTouchInput { swipeUp() }
        ui.waitForIdle()
        capture("day-cards")
        ui.onNodeWithText("ماهانه").performClick()
        capture("monthly")
        ui.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("کرایهٔ خانه"))
        ui.onNodeWithText("کورس زبان").performScrollTo()
        capture("monthly-cards")
        ui.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("نمایش هر", substring = true))
        ui.onNodeWithText("نمایش هر", substring = true).performScrollTo().performClick()
        ui.onNodeWithText("نمایش کمتر").performScrollTo().assertExists()
        ui.onNodeWithText("نمایش کمتر").performClick()
        ui.onAllNodesWithText("خانه").onLast().performClick()
        ui.onNodeWithText("قرض‌ها").performClick()
        ui.onNodeWithText("بخشی پرداخت شد").assertExists()
        ui.onNodeWithText("تسویه شد").assertExists()
        capture("loans")
        ui.onNodeWithText("احمد").performClick()
        ui.onNodeWithText("تسویهٔ کامل").performClick()
        ui.onNodeWithText("ذخیره").performClick()
        ui.onAllNodesWithText("تسویه شد").assertCountEquals(2)
        Assert.assertEquals(0, store.load(month).outstanding(BORROW).signum())
        Assert.assertEquals(3000.toBigDecimal(), store.load(month).outstanding(LEND))
        ui.onNodeWithText("خلاصه").performScrollTo().performClick()
        ui.onAllNodesWithText("خانه").onLast().performClick()
        ui.runOnIdle { dark = true }
        capture("night")
        prefs.edit().clear().commit()
    }

    @Test fun animatedBalanceAndChart() {
        var value by androidx.compose.runtime.mutableIntStateOf(100)
        var fraction = 0f
        ui.setContent {
            AccountTheme(false) {
                fraction = chartMotion(value / 1000f)
                Balance(value.toBigDecimal(), 22.sp,
                    Color.Black, Color.Red)
            }
        }
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        try {
            ui.runOnIdle { value = 800 }
            ui.mainClock.advanceTimeBy(96)
            ui.onNodeWithText("۱۰۰ افغانی", substring = true).assertExists()
            ui.onNodeWithText("۸۰۰ افغانی", substring = true).assertExists()
            Assert.assertTrue(fraction > .1f && fraction < .8f)
            ui.mainClock.advanceTimeBy(600)
            ui.onNodeWithText("۱۰۰ افغانی", substring = true).assertDoesNotExist()
            ui.onNodeWithText("۸۰۰ افغانی", substring = true).assertExists()
            Assert.assertEquals(.8f, fraction, .001f)
        } finally {
            ui.mainClock.autoAdvance = true
        }
    }
}
