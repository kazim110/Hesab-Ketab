package com.kazim.hesabketab

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import java.math.BigDecimal
import kotlin.math.roundToInt

val violet = Color(0xFF797EF5)
val aqua = Color(0xFF77C6D1)
val rose = Color(0xFFFFA8BE)
private val shades = listOf(violet, aqua, rose, Color(0xFFFFC374), Color(0xFF9885CC),
    Color(0xFF69ACFF), Color(0xFFD97992), Color(0xFF64BE99), Color(0xFF8792AC))
private fun categoryColor(name: String): Color = when (name) {
    "خانه" -> violet
    "خوراک" -> aqua
    "آموزش" -> rose
    "ترانسپورت" -> shades[3]
    "صحت" -> shades[4]
    "اینترنت" -> shades[5]
    "پوشاک" -> shades[6]
    "تفریح" -> shades[7]
    else -> shades.last()
}

private val glyphs = mapOf(
    "eye" to "M2 12Q12 -3 22 12Q12 27 2 12ZM15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12Z",
    "hidden" to "M3 3L21 21M9 5Q16 3 22 12L19 16M5 8L2 12Q8 21 16 18M9 10Q8 16 14 15",
    "خانه" to "M3 3H10V10H3ZM14 3H21V10H14ZM3 14H10V21H3ZM14 14H21V21H14Z",
    "روزانه" to "M5 5H19Q21 5 21 7V19Q21 21 19 21H5Q3 21 3 19V7Q3 5 5 5ZM3 10H21M8 3V7M16 3V7M8 15H10M14 15H16",
    "ماهانه" to "M5 3H19V21L15.5 19L12 21L8.5 19L5 21ZM9 8H15M9 12H15M9 16H12",
    "گزارش" to "M10 3A9 9 0 1 0 21 14H10ZM14 2V10H22A9 9 0 0 0 14 2Z",
    "تنظیمات" to "M3 6H21M3 12H16M3 18H21",
    "ماه قبل" to "M9 5L16 12L9 19",
    "ماه بعد" to "M15 5L8 12L15 19",
    "درآمد" to "M19 5L5 19M5 8V19H16",
    "پس‌انداز" to "M3 6H19V20H3ZM3 6L16 2V6M20 10H14Q11 13 14 16H20Z",
    "افزودن" to "M12 4V20M4 12H20",
    "جستجو" to "M18 10A7.5 7.5 0 1 1 3 10A7.5 7.5 0 1 1 18 10M16 16L21 21"
).mapValues { PathParser().parsePathString(it.value).toPath() }

@Composable
fun Symbol(name: String, dimension: Int = 22, tint: Color = LocalContentColor.current) {
    Canvas(Modifier.size(dimension.dp)) {
        val path = Path().apply {
            addPath(glyphs.getValue(name))
            transform(Matrix().apply { scale(this@Canvas.size.width / 24, this@Canvas.size.height / 24) })
        }
        drawPath(path, tint, style = Stroke(1.65.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
fun Dock(active: String, addLabel: String, add: () -> Unit, select: (String) -> Unit) {
    Surface(shadowElevation = 10.dp, shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)) {
        Row(Modifier.navigationBarsPadding().fillMaxWidth().padding(horizontal = 5.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically) {
            listOf("خانه", "روزانه", "", "ماهانه", "گزارش").forEach { title ->
                if (title.isEmpty()) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Surface(add, Modifier.size(52.dp).semantics { contentDescription = addLabel },
                            shape = CircleShape, color = violet, shadowElevation = 4.dp) {
                            Box(contentAlignment = Alignment.Center) { Symbol("افزودن", 26, Color.White) }
                        }
                    }
                } else {
                    val color = if (active == title) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    Column(Modifier.weight(1f).semantics { selected = title == active }.clickable { select(title) }
                        .padding(vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Symbol(title, tint = color)
                        Text(title, color = color, fontSize = 12.sp, lineHeight = 19.sp,
                            fontWeight = if (title == active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
        }
    }
}

@Composable
fun Overview(book: Ledger, days: Int, plan: () -> Unit, add: (Int) -> Unit) {
    val limit = if (book.budget.signum() > 0) book.budget else book.resources
    val fraction = if (limit.signum() > 0) book.spent.toFloat() / limit.toFloat() else 0f
    val progress = chartMotion(fraction.coerceIn(0f, 1f))
    val track = MaterialTheme.colorScheme.surfaceVariant
    Surface(shape = RoundedCornerShape(20.dp), shadowElevation = 1.dp) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("ماندهٔ قابل استفاده", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    Balance(book.available, 23.sp, LocalContentColor.current, MaterialTheme.colorScheme.error)
                    if (days > 0) {
                        Spacer(Modifier.height(8.dp))
                        Text("سهم روزانه • $days روز".fa(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(book.allowance(days).money(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Box(Modifier.size(108.dp).clickable(onClick = plan), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                        val style = Stroke(9.dp.toPx(), cap = StrokeCap.Round)
                        drawArc(track, 135f, 270f, false, style = style)
                        if (progress > 0) drawArc(Brush.horizontalGradient(listOf(violet, aqua)), 135f,
                            270f * progress, false, style = style)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (fraction >= 10f) "۹۹۹٪+" else if (limit.signum() > 0) "${(fraction*100).roundToInt()}٪".fa() else "—",
                            fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (book.budget.signum() > 0) "از سقف مصرف" else if (book.resources.signum() > 0) "از کل پول" else "تعیین سقف",
                            fontSize = 11.sp, lineHeight = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp), color = track)
            Line("کل مصارف ماه", book.spent)
            Row {
                listOf("مصارف روزانه" to book.daily, "برنامهٔ ماه" to book.total(PLAN)).forEachIndexed { i, pair ->
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(if (i == 0) violet else rose, CircleShape))
                            Text(pair.first, Modifier.padding(start = 6.dp), fontSize = 13.sp)
                        }
                        Text(pair.second.money(), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    }
                }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(INCOME, SAVING).forEach { type ->
            val income = type == INCOME
            val label = kinds.getValue(type)
            Surface({ add(type) }, Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                color = if (income) Color(0xFF696EDB) else aqua, contentColor = if (income) Color.White else Color(0xFF103F4B)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Symbol(label, 20)
                        Spacer(Modifier.weight(1f))
                        Text(if (income) "＋ درآمد" else "＋ پس‌انداز ماه", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text((if (income) book.income else book.total(SAVING)).money(),
                        fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
        }
    }
}

@Composable
fun Breakdown(book: Ledger) {
    val parts = book.entries.filter { it.day >= 0 }.groupBy { it.category }
        .mapValues { it.value.sumOf(Entry::cost) }.toList().sortedByDescending { it.second }
    if (book.spent.signum() == 0) {
        Text("با ثبت اولین مصرف، سهم دسته‌ها اینجا نمایش داده می‌شود.", fontSize = 14.sp)
        return
    }
    val reveal = chartMotion()
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(158.dp)) {
            var start = -90f
            parts.forEach { pair ->
                val sweep = pair.second.toFloat() / book.spent.toFloat() * 360f
                val gap = if (parts.size > 1) minOf(2f, sweep / 3) else 0f
                drawArc(categoryColor(pair.first), start, (sweep-gap)*reveal, false, style = Stroke(23.dp.toPx()))
                start += sweep
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("جمع ماه", fontSize = 13.sp)
            Text(book.spent.money(), fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.widthIn(max = 118.dp))
        }
    }
    parts.forEach { (label, value) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(categoryColor(label), CircleShape))
            Text(label, Modifier.weight(1f).padding(start = 8.dp))
            Text("${(value.toFloat()/book.spent.toFloat()*100).roundToInt()}٪".fa(), fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 10.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.money(), fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun Trend(history: List<Pair<Int,BigDecimal>>) {
    val reveal = chartMotion()
    val line = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.fillMaxWidth().height(120.dp).padding(10.dp)) {
        val max = history.maxOf { it.second }.toFloat().coerceAtLeast(1f)
        for (i in 0..3) drawLine(line, Offset(0f, size.height*i/3), Offset(size.width, size.height*i/3))
        val points = history.mapIndexed { i, pair ->
            Offset(size.width*i/(history.size-1), size.height*(1f-reveal*pair.second.toFloat()/max))
        }
        points.zipWithNext().forEach { (p,q) -> drawLine(violet,p,q,2.dp.toPx()) }
        points.forEach { drawCircle(aqua, 4.dp.toPx(), it) }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        history.reversed().forEach { Text(months[it.first%12], fontSize = 11.sp) }
    }
}

@Composable
fun ExpenseRow(entry: Entry, status: String?, edit: () -> Unit) {
    val tint = categoryColor(entry.category)
    Surface(edit, shape = RoundedCornerShape(15.dp), shadowElevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(tint.copy(alpha = .16f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center) {
                Symbol(if (entry.day == 0) "ماهانه" else "روزانه", 21, tint)
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(entry.title, fontWeight = FontWeight.SemiBold)
                if (status != null) Text(status, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Text(entry.category + if (entry.repeats) " • هر ماه" else "", fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(entry.cost.money(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
fun SpendingStrip(book: Ledger, days: Int) {
    val totals = (1..days).map { book.total(it).toFloat() }
    val peak = totals.maxOrNull() ?: 0f
    if (peak <= 0) return
    val reveal = chartMotion()
    Canvas(Modifier.fillMaxWidth().height(42.dp)) {
        val dx = size.width / days
        val bar = minOf(dx * .55f, 6.dp.toPx())
        totals.forEachIndexed { index, total ->
            val x = size.width - dx * (index + .5f)
            val height = reveal * (size.height - bar) * total / peak
            drawLine(if (total == 0f) Color.White.copy(alpha = .25f) else Color(0xFFB2EFF2),
                Offset(x, size.height - bar / 2), Offset(x, size.height - bar / 2 - height),
                bar, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun ReportHeader(title: String, icon: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(36.dp).background(color.copy(alpha = .18f), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center) { Symbol(icon, 20, color) }
        Text(title, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DayReport(day: Int, month: String, rows: List<Entry>, active: Boolean, open: () -> Unit) {
    Surface(open, Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        border = if (active) BorderStroke(1.dp, violet) else null, shadowElevation = 1.dp) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp).background(violet.copy(alpha = .13f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center) { Symbol("روزانه", 21, violet) }
            Column(Modifier.weight(1f)) {
                Text("$day $month".fa(), fontWeight = FontWeight.SemiBold)
                Text("${rows.size} مورد مصرف".fa(), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(rows.sumOf { it.cost }.money(), fontWeight = FontWeight.SemiBold)
            Symbol("ماه بعد", 16, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
