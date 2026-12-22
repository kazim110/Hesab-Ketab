package com.kazim.hesabketab

import android.content.SharedPreferences
import androidx.compose.runtime.*
import org.json.JSONArray
import org.json.JSONObject

val currencies = listOf("افغانی", "تومان", "دالر")
val LocalCurrency = compositionLocalOf { currencies.first() }

class MonthStore(private val prefs: SharedPreferences) {
    var currency by mutableStateOf(prefs.getString("currency", null)?.takeIf { it in currencies } ?: currencies.first())
        private set

    fun chooseCurrency(unit: String) {
        require(unit in currencies)
        prefs.edit().putString("currency", unit).apply()
        currency = unit
    }

    private fun decode(raw: String): Ledger {
        val json = JSONObject(raw)
        val rows = json.getJSONArray("rows")
        fun number(value: String) = requireNotNull(amount(value))
        return Ledger(number(json.getString("funds")), List(rows.length()) {
            val row = rows.getJSONArray(it)
            val entry = Entry(row.getInt(0), row.getString(1), number(row.getString(2)),
                row.optString(3, "سایر"), number(row.optString(4, "0")),
                row.optString(5, ""), row.optBoolean(6), planId = row.optString(7, ""))
            require(entry.day in PLAN..31 && entry.paid <= entry.cost && entry.title.isNotBlank())
            require(entry.day != PLAN || (entry.planId.isNotBlank() && entry.cost.signum() > 0))
            require(!entry.repeats || ((entry.day == 0 || entry.day == PLAN) && entry.repeatId.isNotBlank()))
            entry
        }, number(json.optString("budget", "0")), number(json.optString("goal", "0")),
            json.optString("skip", "").split(',').filter { it.isNotBlank() }.toSet())
    }

    fun monthsSaved() = prefs.all.keys.mapNotNull { it.toIntOrNull() }.sorted()

    // Recurrences are projected until a month is saved. A local edit or deletion overrides the series.
    fun load(month: Int): Ledger {
        val local = prefs.getString("$month", null)?.let(::decode) ?: Ledger()
        val active = linkedMapOf<String, Entry>()
        for (key in monthsSaved().filter { it < month }) {
            val past = decode(prefs.getString("$key", null)!!)
            past.skipped.forEach { active.remove(it) }
            past.entries.filter { it.repeatId.isNotEmpty() }.forEach {
                if (it.repeats) active[it.repeatId] = it else active.remove(it.repeatId)
            }
        }
        val hidden = local.skipped + local.entries.map { it.repeatId }
        return local.copy(entries = local.entries + active.filterKeys { it !in hidden }.values.map { it.copy(projected = true) })
    }

    fun save(month: Int, ledger: Ledger) {
        val rows = JSONArray()
        ledger.entries.filterNot { it.projected }.forEach {
            rows.put(JSONArray().put(it.day).put(it.title).put(it.cost.toPlainString())
                .put(it.category).put(it.paid.toPlainString()).put(it.repeatId).put(it.repeats).put(it.planId))
        }
        val json = JSONObject().put("funds", ledger.funds.toPlainString()).put("rows", rows)
            .put("budget", ledger.budget.toPlainString()).put("goal", ledger.goal.toPlainString())
            .put("skip", ledger.skipped.joinToString(","))
        prefs.edit().putString("$month", json.toString()).apply()
    }

    fun backup() = JSONObject().put("version", 1).put("currency", currency).put("months", JSONObject(prefs.all.filterKeys { it.toIntOrNull() != null })).toString()
    fun restore(raw: String) {
        val root = JSONObject(raw)
        require(root.getInt("version") == 1)
        val data = root.getJSONObject("months")
        val unit = root.optString("currency", currencies.first())
        require(unit in currencies)
        val edit = prefs.edit().clear().putString("currency", unit)
        for (key in data.keys()) {
            require(key.toInt() in 12000..24000)
            val value = data.getString(key)
            decode(value)
            edit.putString(key, value)
        }
        check(edit.commit())
        currency = unit
    }
}
