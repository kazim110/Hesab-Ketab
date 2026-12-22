package com.kazim.hesabketab

import android.app.TimePickerDialog
import android.os.Build
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*

@Composable
fun Settings(store: MonthStore, close: () -> Unit, restored: () -> Unit) {
    val host = LocalContext.current as MainActivity
    val prefs = host.options
    var minute by remember { mutableIntStateOf(prefs.getInt("minute", -1)) }
    var candidate by remember { mutableIntStateOf(-1) }
    fun message(text: String) = Toast.makeText(host, text, Toast.LENGTH_LONG).show()
    fun schedule(time: Int) {
        minute = time
        prefs.edit().putInt("minute", time).apply()
        Reminder.schedule(host, time)
    }
    val permission = rememberLauncherForActivityResult(RequestPermission()) {
        if (it) schedule(candidate) else message("اجازهٔ نمایش اعلان داده نشد.")
    }
    val scope = rememberCoroutineScope()
    var creating by remember { mutableStateOf(false) }
    val reading = host.fileUri != null
    var password by remember { mutableStateOf("") }
    var repeatPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    fun transfer(uri: Uri?) {
        busy = true
        scope.launch {
            try {
                val encrypted = withContext(Dispatchers.IO) {
                    val resolver = host.contentResolver
                    if (uri != null) {
                        val bytes = requireNotNull(resolver.openInputStream(uri)).use { stream ->
                            val data = java.io.ByteArrayOutputStream()
                            val chunk = ByteArray(8192)
                            while (true) {
                                val n = stream.read(chunk)
                                if (n < 0) break
                                require(data.size() + n <= 32 * 1024 * 1024)
                                data.write(chunk, 0, n)
                            }
                            data.toByteArray()
                        }
                        val raw = Backup.decrypt(bytes, password)
                        ensureActive()
                        store.restore(raw)
                        null
                    } else {
                        val bytes = Backup.encrypt(store.backup(), password)
                        require(bytes.size <= 32 * 1024 * 1024)
                        bytes
                    }
                }
                if (encrypted != null) {
                    host.pendingExport.encrypted = encrypted
                    host.createFile.launch("Hesab-Ketab.hkb")
                    creating = false
                } else {
                    message("حساب‌ها بازیابی شدند")
                    restored()
                }
                password = ""; repeatPassword = ""
                host.fileUri = null
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                message("عملیات انجام نشد. رمز، فایل و فضای ذخیره را بررسی کنید.")
            } finally { busy = false }
        }
    }
    AlertDialog(onDismissRequest = { if (!busy) close() }, title = { Text("تنظیمات") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("واحد پول", style = MaterialTheme.typography.titleMedium)
            Choices(currencies, store.currency, store::chooseCurrency)
            Text("واحد همهٔ حساب‌ها تغییر می‌کند. مبلغ‌ها با نرخ ارز تبدیل نمی‌شوند.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider()
            fun dark(value: Boolean) {
                host.dark = value
                prefs.edit().putBoolean("dark", value).apply()
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("حالت تاریک", Modifier.weight(1f))
                Switch(host.dark, { dark(it) })
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("قفل با اثر انگشت یا رمز گوشی", Modifier.weight(1f))
                Switch(host.secured, { enabled -> host.authenticate { host.setLock(enabled) } })
            }
            HorizontalDivider()
            Text("یادآوری روزانه")
            if (minute >= 0) Text("زمان نمایش اعلان ممکن است با محدودیت‌های باتری اندروید کمی تغییر کند.")
            TextButton({
                val initial = if (minute < 0) 1200 else minute
                TimePickerDialog(host, { _, h, m ->
                    candidate = h * 60 + m
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else schedule(candidate)
                }, initial / 60, initial % 60, true).show()
            }) { Text(if (minute < 0) "انتخاب ساعت" else "تغییر ساعت • %02d:%02d".format(minute / 60, minute % 60).fa()) }
            if (minute >= 0) TextButton({ schedule(-1) }) { Text("خاموش کردن یادآوری") }
            HorizontalDivider()
            TextButton({
                val manager = android.appwidget.AppWidgetManager.getInstance(host)
                val widget = android.content.ComponentName(host, ExpenseWidget::class.java)
                if (!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(widget, null, null))
                    message("از بخش ویجت‌های صفحهٔ اصلی، حساب و کتاب را انتخاب کنید.")
            }) { Text("افزودن ویجت ثبت سریع") }
            HorizontalDivider()
            Text("پشتیبان همهٔ ماه‌ها")
            TextButton({ creating = true }) { Text("ساخت پشتیبان رمزدار") }
            TextButton({ host.chooseFile.launch(arrayOf("*/*")) }) { Text("بازیابی پشتیبان") }
        }
    }, confirmButton = { TextButton(close, enabled = !busy) { Text("بستن") } })
    if (creating || reading) {
        val uri = host.fileUri
        fun cancel() { if (!busy) { creating = false; host.fileUri = null; password = ""; repeatPassword = "" } }
        AlertDialog(onDismissRequest = { cancel() }, title = { Text(if (reading) "جایگزینی حساب‌ها" else "رمز پشتیبان") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(if (reading) "با بازیابی، حساب‌ها و واحد پول فعلی با اطلاعات فایل جایگزین می‌شوند."
                    else "رمز را در جای امن نگه دارید. بدون آن بازیابی ممکن نیست.")
                    OutlinedTextField(password, { password = it }, enabled = !busy, label = { Text("رمز حداقل ۸ حرف") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    if (!reading) OutlinedTextField(repeatPassword, { repeatPassword = it }, enabled = !busy,
                    label = { Text("تکرار رمز") }, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), singleLine = true)
                    if (busy) LinearProgressIndicator()
                    else if (!reading && repeatPassword.isNotEmpty() && password != repeatPassword)
                        Text("رمزها یکسان نیستند", color = MaterialTheme.colorScheme.error)
                }
            }, confirmButton = {
                Button({ transfer(uri) }, enabled = !busy && password.length >= 8 && (reading || password == repeatPassword)) {
                    Text(if (reading) "تأیید جایگزینی" else "انتخاب مسیر")
                }
            }, dismissButton = { TextButton({ cancel() }, enabled = !busy) { Text("انصراف") } })
    }
}
