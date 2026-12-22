package com.kazim.hesabketab

import android.icu.util.Calendar
import android.icu.util.ULocale
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val accent = Color(0xFF575BCB)
private val ink = Color(0xFF22243C)
private val paper = Color(0xFFF7F8FC)
private fun calendar() = Calendar.getInstance(ULocale("fa_AF@calendar=persian"))
@Composable
fun BigDecimal.money() = if (LocalHidden.current) "••••" else "\u200E" + DecimalFormat("#,##0.##",
    DecimalFormatSymbols(Locale.US)).format(this).fa() + " " + LocalCurrency.current

// Only encrypted bytes survive configuration changes while the system picker is open.
class PendingExport : ViewModel() {
    var encrypted: ByteArray? = null

    fun write(context: android.content.Context, uri: android.net.Uri?) {
        val data = encrypted
        encrypted = null
        if (uri == null) return
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    requireNotNull(data)
                    requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(data) }
                }.isSuccess
            }
            val message = if (saved) "پشتیبان رمزگذاری‌شده ذخیره شد" else "ذخیره نشد. دوباره پشتیبان بگیرید."
            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
        }
    }
}

class MainActivity : ComponentActivity() {
    val options by lazy { getSharedPreferences("options", MODE_PRIVATE) }
    private var quickAdd by mutableStateOf(false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        quickAdd = quickAdd || intent.action == ExpenseWidget.ADD_TODAY
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("pendingExpense", quickAdd)
        super.onSaveInstanceState(outState)
    }

    var dark by mutableStateOf(false)
    var secured by mutableStateOf(false)
    private var locked by mutableStateOf(false)
    var fileUri by mutableStateOf<android.net.Uri?>(null)
    val pendingExport by lazy { ViewModelProvider(this)[PendingExport::class.java] }
    val createFile = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/octet-stream")) {
        pendingExport.write(applicationContext, it)
    }
    val chooseFile = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) {
        fileUri = it
    }
    private var success: (() -> Unit)? = null
    private val credential = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) success?.invoke()
        success = null
    }

    fun setLock(enabled: Boolean) {
        secured = enabled
        options.edit().putBoolean("lock", enabled).apply()
        if (enabled) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        else window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        locked = false
    }

    @Suppress("DEPRECATION")
    fun authenticate(done: () -> Unit) {
        val manager = getSystemService(android.app.KeyguardManager::class.java)
        if (!manager.isDeviceSecure) {
            android.widget.Toast.makeText(this, "ابتدا قفل گوشی را فعال کنید", android.widget.Toast.LENGTH_LONG).show()
            return
        }
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle("ورود به حساب و کتاب")
                .setDeviceCredentialAllowed(true).build().authenticate(android.os.CancellationSignal(),
                    mainExecutor, object : android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: android.hardware.biometrics.BiometricPrompt.AuthenticationResult) {
                            done()
                        }
                    })
        } else {
            success = done
            credential.launch(manager.createConfirmDeviceCredentialIntent("حساب و کتاب", null))
        }
    }

    override fun onStop() {
        if (secured && !isChangingConfigurations) locked = true
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_HesabKetab)
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            splashScreen.setOnExitAnimationListener { splash ->
                splash.animate().alpha(0f).setDuration(200).withEndAction { splash.remove() }.start()
            }
        }
        quickAdd = savedInstanceState?.getBoolean("pendingExpense")
            ?: (intent.action == ExpenseWidget.ADD_TODAY && intent.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0)
        enableEdgeToEdge()
        val store = MonthStore(getSharedPreferences("accounts", MODE_PRIVATE))
        dark = options.getBoolean("dark", false)
        setLock(options.getBoolean("lock", false))
        locked = secured
        setContent {
            SideEffect {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            AccountTheme(dark) {
                if (locked) {
                    Surface(Modifier.fillMaxSize()) {
                        Box(contentAlignment = Alignment.Center) {
                            Button({ authenticate { locked = false } }) { Text("باز کردن حساب و کتاب") }
                        }
                    }
                } else Accounts(store, quickAdd) { quickAdd = false }
            }
        }
    }
}

@Composable
internal fun AccountTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(typography = com.kazim.hesabketab.ui.theme.Typography, colorScheme = if (dark) darkColorScheme(
            primary = Color(0xFFB7BAFF), background = Color(0xFF121320), surface = Color(0xFF202237),
            secondaryContainer = Color(0xFF3C4079), onSecondaryContainer = Color.White,
            surfaceVariant = Color(0xFF363954), onSurfaceVariant = Color(0xFFCED0E7)
        ) else lightColorScheme(primary = accent, background = paper,
            secondaryContainer = Color(0xFFE6E8FF), onSecondaryContainer = accent,
            surfaceVariant = Color(0xFFEBEDF7), onSurfaceVariant = Color(0xFF636782),
            surfaceContainerHigh = Color.White, outlineVariant = Color(0xFFE1E3F0),
            onBackground = ink, surface = Color.White, onSurface = ink)) {
            content()
        }
    }
}

@Composable
internal fun Accounts(
    store: MonthStore,
    quickAdd: Boolean = false,
    prefs: android.content.SharedPreferences = LocalContext.current.getSharedPreferences("display", 0),
    consumed: () -> Unit = {}
) {
    var hidden by remember { mutableStateOf(prefs.getBoolean("hide", false)) }
    CompositionLocalProvider(LocalHidden provides hidden, LocalCurrency provides store.currency) {
        AccountScreens(store, quickAdd, consumed) {
            hidden = !hidden
            prefs.edit().putBoolean("hide", hidden).apply()
        }
    }
}

@Composable
private fun AccountScreens(store: MonthStore, quickAdd: Boolean, consumed: () -> Unit, toggle: () -> Unit) {
    val now = calendar()
    val current = now.get(Calendar.YEAR) * 12 + now.get(Calendar.MONTH)
    var month by rememberSaveable { mutableIntStateOf(current) }
    var day by rememberSaveable { mutableIntStateOf(now.get(Calendar.DATE)) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var section by rememberSaveable { mutableStateOf("خلاصه") }
    val monthly = tab == 2
    var more by rememberSaveable { mutableStateOf(false) }
    var kind by rememberSaveable { mutableIntStateOf(0) }
    val name = months[month % 12]
    val period = "$name ${month / 12}".fa()
    val days = remember(month) {
        calendar().apply { set(month / 12, month % 12, 1) }.getActualMaximum(Calendar.DATE)
    }
    var currentBook by remember(month) { mutableStateOf(store.load(month)) }
    // The lazy list and its comparison must use the same immutable snapshot.
    val book = currentBook
    val comparison = remember(book) { PlanComparison(book.entries) }
    val dailyReports = remember(book) {
        book.entries.filter { it.day > 0 }.groupBy { it.day }.toSortedMap(reverseOrder())
    }
    fun save(value: Ledger) {
        store.save(month, value)
        currentBook = store.load(month)
    }
    val scope = rememberCoroutineScope()
    var editor by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(quickAdd) {
        if (quickAdd) {
            // Never replace an unfinished form on a second widget tap.
            if (editor == null) {
                val today = calendar()
                month = today.get(Calendar.YEAR) * 12 + today.get(Calendar.MONTH)
                day = today.get(Calendar.DATE)
                tab = 1
                more = false
                editor = -1
            }
            consumed()
        }
    }
    val selected = if (tab == 0) kind else if (monthly) PLAN else day
    val heading = if (monthly) "برنامهٔ مصارف $period" else "مصارف $day $name".fa()
    Scaffold(bottomBar = {
        val active = when (tab) {
            1 -> "روزانه"
            2 -> "ماهانه"
            else -> if (section == "گزارش") "گزارش" else "خانه"
        }
        Dock(active, if (monthly) "ثبت مصرف برنامه‌ریزی‌شده" else "ثبت مصرف $day $name".fa(),
            { if (tab == 0) tab = 1; editor = -1 }) { label ->
            tab = when (label) { "روزانه" -> 1; "ماهانه" -> 2; else -> 0 }
            section = if (label == "گزارش") label else "خلاصه"
        }
    }) { padding ->
        Column(Modifier.padding(padding).padding(horizontal = 16.dp)) {
            val compact = LocalConfiguration.current.screenHeightDp < 500
            val list = key(month, tab, section) { rememberLazyListState() }
            val controls: @Composable () -> Unit = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ more = true }, Modifier.semantics { contentDescription = "تنظیمات" }) {
                            Symbol("تنظیمات")
                        }
                        val hidden = LocalHidden.current
                        IconButton(toggle, Modifier.semantics {
                            contentDescription = if (hidden) "نمایش مبلغ‌ها" else "پنهان کردن مبلغ‌ها"
                        }) { Symbol(if (hidden) "hidden" else "eye") }
                        Text("حساب و کتاب", Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        TextButton({
                            val today = calendar()
                            month = today.get(Calendar.YEAR) * 12 + today.get(Calendar.MONTH)
                            day = today.get(Calendar.DATE)
                            tab = 1
                            scope.launch { list.scrollToItem(0) }
                        }, Modifier.width(72.dp), contentPadding = PaddingValues(0.dp)) { Text("امروز") }

                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
                        IconButton({ month--; day = 1 }, Modifier.semantics { contentDescription = "ماه قبل" }, enabled = month > 12000) {
                            Symbol("ماه قبل", 17)
                        }
                        Text(period, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        IconButton({ month++; day = 1 }, Modifier.semantics { contentDescription = "ماه بعد" }, enabled = month < 24000) {
                            Symbol("ماه بعد", 17)
                        }
                    }
                }
            }
            if (!compact) controls()
            key(month, tab, section) {
                LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(9.dp),
                    contentPadding = PaddingValues(vertical = 10.dp)) {
                    if (compact) item { controls() }
                    if (tab == 0) {
                        item {
                            Dashboard(store, book, month, section, { section = it }, if (month < current) 0 else if (month == current)
                                days - now.get(Calendar.DATE) + 1 else days,
                                { kind = it; editor = -1 }, { editor = it }, { save(it) },
                                { target, index ->
                                    month = target; day = 1
                                    kind = store.load(target).entries[index].day
                                    editor = index
                                })
                        }
                    } else {
                        item {
                            Surface(shape = RoundedCornerShape(20.dp), color = Color(0xFF6065D5), contentColor = Color.White) {
                                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (monthly) "ماندهٔ قابل استفاده در $name" else "جمع مصارف روزانهٔ $name")
                                    val value = if (monthly) book.available else book.daily
                                    Balance(value, 26.sp, Color.White, Color(0xFFFFD4E1))
                                    if (monthly) {
                                        HorizontalDivider(color = Color.White.copy(alpha = .2f))
                                        Line("موجودی اول ماه", book.funds) { editor = -2 }
                                        Line("درآمد این ماه", book.income)
                                        Line("کل مصارف ماه", book.spent)
                                        if (book.total(SAVING).signum() > 0) Line("پس‌انداز ثبت‌شده", book.total(SAVING))
                                        OutlinedButton({ editor = -2 }) { Text("تنظیم موجودی اول ماه", color = Color.White) }
                                    } else {
                                        SpendingStrip(book, days)
                                        Text("در ${book.entries.filter { it.day > 0 }.map { it.day }.distinct().size} روز مصرف ثبت شده است".fa())
                                    }
                                }
                            }
                        }
                        if (!monthly) item {
                            val state = rememberLazyListState((day - 3).coerceAtLeast(0))
                            LaunchedEffect(day) { state.scrollToItem((day - 3).coerceAtLeast(0)) }
                            LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(days) { i ->
                                    val d = i + 1
                                    val date = calendar().apply { set(month / 12, month % 12, d) }
                                    val weekday = listOf("یک", "دو", "سه", "چهار", "پنج", "جمعه", "شنبه")[date.get(Calendar.DAY_OF_WEEK)-1]
                                    Surface({ day = d }, shape = RoundedCornerShape(16.dp),
                                        color = if (day == d) violet else MaterialTheme.colorScheme.surface,
                                        contentColor = if (day == d) Color.White else MaterialTheme.colorScheme.onSurface) {
                                        Column(Modifier.width(48.dp).padding(vertical = 7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(weekday, fontSize = 11.sp, lineHeight = 16.sp)
                                            Text("$d".fa(), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                            Box(Modifier.size(5.dp).background(if (book.entries.any { it.day == d })
                                                if (day == d) Color.White else aqua else Color.Transparent, androidx.compose.foundation.shape.CircleShape))
                                        }
                                    }
                                }
                            }
                        }
                        if (monthly) {
                            item { PlanCard(comparison, name, { editor = -1 }, { editor = it }) }
                            item {
                                MonthDays(name, dailyReports, book.daily) { day = it; tab = 1 }
                            }
                            if (book.entries.any { it.day == 0 }) item { MonthExtras(book) { editor = it } }
                        } else {
                            item { Line(heading, book.total(selected)) }
                            if (comparison.plans.isNotEmpty() && book.total(day).signum() > 0)
                                item { MatchSummary(comparison.forDay(day)) }
                            val indices = book.entries.indices.filter { book.entries[it].day == selected }
                            if (indices.isEmpty()) item {
                                Surface(shape = RoundedCornerShape(16.dp)) {
                                    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Symbol("روزانه", 32, violet)
                                        Text("هنوز مصرفی ثبت نشده است.", Modifier.padding(top = 10.dp))
                                        Text("برای ثبت مصرف روی ＋ بزنید.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                                    }
                                }
                            }
                            items(indices) { index ->
                                val entry = book.entries[index]
                                val plan = comparison.byId[entry.planId]
                                val result = comparison.purchase(index)
                                val status = when {
                                    comparison.plans.isEmpty() -> null
                                    plan == null -> "خارج از فهرست"
                                    result.excess.signum() > 0 -> "${plan.title} • ${result.excess.money()} بیشتر از برنامه"
                                    else -> "${plan.title} • مطابق برنامه"
                                }
                                ExpenseRow(entry, status) { editor = index }
                            }
                            if (indices.isNotEmpty()) item { Text("برای ویرایش یا حذف، روی مورد بزنید.", fontSize = 13.sp) }
                            if (dailyReports.isNotEmpty()) {
                                item { Text("گزارش روزهای $name", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 12.dp)) }
                                items(dailyReports.keys.toList()) { d ->
                                    DayReport(d, name, dailyReports.getValue(d), day == d) {
                                        day = d
                                        scope.launch { list.scrollToItem(0) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (more || (LocalContext.current as? MainActivity)?.fileUri != null) Settings(store, { more = false }, { currentBook = store.load(month); more = false })
    editor?.let { index ->
        val old = book.entries.getOrNull(index)
        val type = if (index == -2) 0 else old?.day ?: selected
        EditDialog(index == -2, old, book.funds, when {
            type == PLAN -> "برنامهٔ مصارف $period"
            type == 0 -> "مصرف قبلی بدون تاریخ"
            type == SAVING -> if (old == null) "ثبت پس‌انداز $period" else "ویرایش پس‌انداز $period"
            tab == 0 -> kinds[type] ?: "مصرف"
            else -> heading
        },
            type, comparison, { editor = null }) { entry ->
            val rows = book.entries.toMutableList()
            if (index == -2) save(book.copy(funds = requireNotNull(entry).cost))
            else {
                if (entry == null && old?.day == PLAN) {
                    rows.replaceAll { row ->
                        if (row.day > 0 && row.planId == old.planId) row.copy(planId = "") else row
                    }
                }
                if (entry == null) rows.removeAt(index)
                else if (old == null) rows.add(entry)
                else rows[index] = entry
                val removed = old?.repeatId.orEmpty()
                save(book.copy(entries = rows, skipped = if (entry == null && removed.isNotEmpty())
                    book.skipped + removed else book.skipped))
            }
            editor = null
        }
    }
}

@Composable
fun Line(label: String, value: BigDecimal, action: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().then(if (action == null) Modifier else Modifier.clickable(onClick = action))
        .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Text(value.money(), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EditDialog(
    fundsMode: Boolean, old: Entry?, funds: BigDecimal, heading: String,
    type: Int, comparison: PlanComparison, close: () -> Unit, submit: (Entry?) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var raw by rememberSaveable {
        mutableStateOf((if (fundsMode) funds else old?.cost)?.toPlainString().orEmpty())
    }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var category by rememberSaveable { mutableStateOf(old?.category ?: "سایر") }
    var repeat by rememberSaveable { mutableStateOf(old?.repeats ?: false) }
    var paid by rememberSaveable { mutableStateOf(old?.paid?.toPlainString() ?: "0") }
    var converting by rememberSaveable { mutableStateOf(false) }
    val planning = type == PLAN || converting
    var chosen by rememberSaveable { mutableStateOf(old?.planId) }
    val linked = if (type <= 0) null else if (chosen == null) comparison.suggest(title)
        else comparison.byId[chosen]
    val debt = !fundsMode && (type == BORROW || type == LEND)
    val value = amount(raw)
    val valid = value != null && (!debt || (amount(paid)?.let { it <= value } == true)) && (fundsMode || (value.signum() > 0 && title.isNotBlank()))
    AlertDialog(onDismissRequest = close, title = {
        Text(if (deleting) "حذف «$title»؟" else if (fundsMode) "موجودی اول ماه" else if (type == INCOME) "درآمد این ماه" else heading)
    }, text = {
        if (deleting && type == PLAN) Text("خریدهای واقعی حذف نمی‌شوند و در بخش خارج از فهرست می‌مانند.")
        if (!deleting) Column(Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                fundsMode -> Text("فقط پولی را بنویسید که از قبل داشتید. اگر ماه را بدون مانده شروع کردید، صفر بگذارید.")
                type == SAVING -> Text("فقط مبلغی را بنویسید که واقعاً کنار گذاشته‌اید. هر بار ثبت، از ماندهٔ قابل استفاده کم می‌شود و به پس‌انداز همین ماه اضافه می‌شود.")
                type == INCOME -> Text("پولی را که این ماه دریافت کردید، مثل معاش، اینجا ثبت کنید. اگر قبلاً آن را در موجودی اول ماه نوشته‌اید، دوباره وارد نکنید.")
                type == PLAN -> Text("مبلغی را که برای این مورد در نظر دارید وارد کنید. خرید واقعی را در بخش روزانه ثبت کنید.")
                type == 0 -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(converting, { converting = it })
                        Text("تبدیل به برنامهٔ ماه")
                    }
                    Text(if (converting) "با ذخیره، این مبلغ از مصارف واقعی خارج می‌شود و به موجودی برمی‌گردد."
                        else "این مورد از قبل به‌عنوان مصرف واقعی ثبت شده است.")
                }
            }
            if (!fundsMode) OutlinedTextField(title, { title = it }, singleLine = true,
                label = { Text(if (planning) "عنوان برنامه، مثل خوراک" else if (debt) "نام شخص" else if (type == SAVING) "عنوان پس‌انداز، مثلاً سفر" else if (type == INCOME) "منبع درآمد" else if (type < 0) "عنوان" else "شرح مصرف") })
            OutlinedTextField(raw, { raw = it }, singleLine = true,
                label = { Text(if (planning) "مبلغ پیش‌بینی‌شده به ${LocalCurrency.current}" else "مبلغ به ${LocalCurrency.current}") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = raw.isNotBlank() && (value == null || (!fundsMode && value.signum() == 0)),
                supportingText = { Text("تا دو رقم اعشار، بدون جداکنندهٔ هزارگان") })
            if (type > 0 && comparison.plans.isNotEmpty()) {
                PlanPicker(comparison, linked, value, old) { plan ->
                    chosen = plan?.planId.orEmpty()
                    if (plan != null) {
                        if (title.isBlank()) title = plan.title
                        category = plan.category
                    }
                }
            }
            if (!fundsMode && (type >= 0 || planning)) {
                Choices(categories, category) { category = it }
                if (type == 0 || planning) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(repeat, { repeat = it })
                    Text("تکرار خودکار در ماه‌های بعد")
                }
            }
            if (debt) {
                OutlinedTextField(paid, { paid = it }, singleLine = true,
                    label = { Text("جمع تسویه تا امروز") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = amount(paid)?.let { value == null || it > value } != false)
                TextButton({ paid = raw }) { Text("تسویهٔ کامل") }
            }
            if (old != null) TextButton({ deleting = true }) {
                Text(if (type == PLAN) "حذف از برنامه" else if (type >= 0) "حذف مصرف" else "حذف مورد", color = MaterialTheme.colorScheme.error)
            }
        }
    }, confirmButton = {
        Button({ submit(if (deleting) null else Entry(if (planning) PLAN else type, title.trim(), value!!,
            if (chosen == null && linked != null && category == "سایر") linked.category else category,
            amount(paid)!!, old?.repeatId?.takeIf { it.isNotBlank() }
                ?: if (repeat) java.util.UUID.randomUUID().toString() else "", repeat,
            planId = if (planning) old?.planId?.takeIf { it.isNotEmpty() } ?: java.util.UUID.randomUUID().toString()
                else linked?.planId.orEmpty())) }, enabled = deleting || valid) {
            Text(if (deleting) "حذف" else "ذخیره")
        }
    }, dismissButton = { TextButton(close) { Text("انصراف") } })
}
