package com.masroof.almohandes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val forest = Color(0xFF17352D)
private val mint = Color(0xFFB8E2CD)
private val cream = Color(0xFFF5F7F3)
private val muted = Color(0xFF718078)
private fun money(v: Double) = String.format(Locale.getDefault(), "%,.0f", v)

data class Expense(val id: Long, val name: String, val amount: Double, val date: String)
data class Obligation(val id: Long, val name: String, val amount: Double)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("masroof_data", MODE_PRIVATE)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = forest, secondary = mint, background = cream)) {
                MasroofApp(
                    load = { prefs.getString("state", null) },
                    save = { prefs.edit().putString("state", it).apply() }
                )
            }
        }
    }
}

@Composable
private fun MasroofApp(load: () -> String?, save: (String) -> Unit) {
    var budgetText by remember { mutableStateOf("") }
    var expenses by remember { mutableStateOf(listOf<Expense>()) }
    var obligations by remember { mutableStateOf(listOf<Obligation>()) }
    var currency by remember { mutableStateOf("ل.س") }
    var tab by remember { mutableIntStateOf(0) }
    var ready by remember { mutableStateOf(false) }
    var addExpense by remember { mutableStateOf(false) }
    var addObligation by remember { mutableStateOf(false) }
    var editBudget by remember { mutableStateOf(false) }

    fun saveState() {
        val root = JSONObject().put("budget", budgetText).put("currency", currency)
        val ex = JSONArray()
        expenses.forEach { ex.put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount).put("date", it.date)) }
        val ob = JSONArray()
        obligations.forEach { ob.put(JSONObject().put("id", it.id).put("name", it.name).put("amount", it.amount)) }
        root.put("expenses", ex).put("obligations", ob)
        save(root.toString())
    }

    LaunchedEffect(Unit) {
        load()?.let { raw ->
            runCatching {
                val root = JSONObject(raw)
                budgetText = root.optString("budget", "")
                currency = root.optString("currency", "ل.س")
                val ex = root.optJSONArray("expenses") ?: JSONArray()
                expenses = (0 until ex.length()).map {
                    val x = ex.getJSONObject(it)
                    Expense(x.getLong("id"), x.getString("name"), x.getDouble("amount"), x.getString("date"))
                }
                val ob = root.optJSONArray("obligations") ?: JSONArray()
                obligations = (0 until ob.length()).map {
                    val x = ob.getJSONObject(it)
                    Obligation(x.getLong("id"), x.getString("name"), x.getDouble("amount"))
                }
            }
        }
        ready = true
    }
    LaunchedEffect(budgetText, expenses, obligations, currency, ready) { if (ready) saveState() }

    val now = Calendar.getInstance()
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val month = today.substring(0, 7)
    val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH)
    val day = now.get(Calendar.DAY_OF_MONTH)
    val budget = budgetText.toDoubleOrNull() ?: 0.0
    val monthExpenses = expenses.filter { it.date.startsWith(month) }
    val monthSpent = monthExpenses.sumOf { it.amount }
    val fixedTotal = obligations.sumOf { it.amount }
    val balance = (budget - fixedTotal - monthSpent).coerceAtLeast(0.0)
    val spentBeforeToday = monthExpenses.filter { it.date < today }.sumOf { it.amount }
    val daysRemaining = (daysInMonth - day + 1).coerceAtLeast(1)
    // Daily allowance is recalculated from the remaining monthly pool; unspent daily amounts naturally carry forward.
    val todayAllowance = (budget - fixedTotal - spentBeforeToday).coerceAtLeast(0.0) / daysRemaining
    val todaySpent = monthExpenses.filter { it.date == today }.sumOf { it.amount }
    val todayRemaining = todayAllowance - todaySpent

    Scaffold(
        containerColor = cream,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                NavigationBarItem(tab == 0, { tab = 0 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("الرئيسية") })
                NavigationBarItem(tab == 1, { tab = 1 }, icon = { Icon(Icons.Default.ReceiptLong, null) }, label = { Text("الجرد") })
                NavigationBarItem(tab == 2, { tab = 2 }, icon = { Icon(Icons.Default.AccountBalanceWallet, null) }, label = { Text("الالتزامات") })
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp)) {
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("مصروف المهندس", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = forest)
                    Text(listOf("خلّي مصروفك تحت السيطرة", "جرد مشتريات الشهر", "التزاماتك الشهرية")[tab], color = muted, fontSize = 13.sp)
                }
                Icon(Icons.Default.AccountBalanceWallet, null, tint = forest, modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.height(18.dp))
            when (tab) {
                0 -> {
                    Card(colors = CardDefaults.cardColors(containerColor = forest), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(20.dp)) {
                            Text("المتبقي من ميزانية الشهر", color = mint, fontSize = 13.sp)
                            Text("${money(balance)} $currency", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(16.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                SummaryMetric("الميزانية", money(budget))
                                SummaryMetric("المصروف", money(monthSpent))
                                SummaryMetric("الالتزامات", money(fixedTotal))
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp)) {
                            Text("المتاح اليوم", color = muted)
                            Text("${money(todayAllowance)} $currency", fontSize = 27.sp, color = forest, fontWeight = FontWeight.Bold)
                            Text("صرفتي اليوم: ${money(todaySpent)} $currency", color = muted, fontSize = 12.sp)
                            Text(if (todayRemaining >= 0) "المتبقي لليوم: ${money(todayRemaining)} $currency" else "تجاوزتي ميزانية اليوم بمقدار ${money(-todayRemaining)} $currency", color = if (todayRemaining >= 0) forest else Color(0xFFB34B4B), fontSize = 12.sp)
                            Text("الرصيد غير المصروف يبقى ضمن ميزانية الأيام القادمة.", color = muted, fontSize = 12.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { addExpense = true }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(15.dp)) {
                            Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("إضافة مصروف")
                        }
                        OutlinedButton(onClick = { editBudget = true }, modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(15.dp)) { Text("ميزانية الشهر") }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("آخر المصاريف", fontWeight = FontWeight.Bold, color = forest, fontSize = 17.sp)
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(monthExpenses.sortedByDescending { it.id }.take(12), key = { it.id }) { item ->
                            ExpenseItem(item, currency, onDelete = { expenses = expenses.filterNot { it.id == item.id } })
                        }
                    }
                }
                1 -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("تجميع حسب اسم الغرض", fontWeight = FontWeight.SemiBold, color = forest)
                        Text("${monthExpenses.size} عملية", color = muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    val groups = monthExpenses.groupBy { it.name.trim().lowercase(Locale.getDefault()) }
                        .map { (_, list) -> list.first().name to list }
                        .sortedByDescending { it.second.sumOf { e -> e.amount } }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        items(groups) { (name, list) ->
                            var expanded by remember { mutableStateOf(false) }
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.clickable { expanded = !expanded }.padding(15.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f)) {
                                            Text(name, color = forest, fontWeight = FontWeight.Bold)
                                            Text("${list.size} مرات شراء", color = muted, fontSize = 12.sp)
                                        }
                                        Text("${money(list.sumOf { it.amount })} $currency", color = forest, fontWeight = FontWeight.Bold)
                                    }
                                    if (expanded) {
                                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                        list.sortedByDescending { it.date }.forEach { e ->
                                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(e.date, fontSize = 12.sp, color = muted)
                                                Text("${money(e.amount)} $currency", fontSize = 12.sp, color = forest)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text("إجمالي مصروف الشهر: ${money(monthSpent)} $currency", fontWeight = FontWeight.Bold, color = forest, modifier = Modifier.padding(vertical = 12.dp))
                }
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("الالتزامات الشهرية", fontWeight = FontWeight.Bold, color = forest)
                        Button(onClick = { addObligation = true }) { Icon(Icons.Default.Add, null); Text("إضافة") }
                    }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(obligations, key = { it.id }) { item ->
                            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
                                Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.SemiBold, color = forest)
                                        Text("${money(item.amount)} $currency", color = muted, fontSize = 13.sp)
                                    }
                                    IconButton(onClick = { obligations = obligations.filterNot { it.id == item.id } }) {
                                        Icon(Icons.Default.Delete, null, tint = Color(0xFFB85C5C))
                                    }
                                }
                            }
                        }
                    }
                    Text("مجموع الالتزامات: ${money(fixedTotal)} $currency", fontWeight = FontWeight.Bold, color = forest, modifier = Modifier.padding(vertical = 12.dp))
                }
            }
        }
    }

    if (addExpense) {
        AddItemDialog("إضافة مصروف", "اسم الغرض", "السعر", currency, onDismiss = { addExpense = false }) { name, amount ->
            expenses = expenses + Expense(System.currentTimeMillis(), name, amount, today)
            addExpense = false
        }
    }
    if (addObligation) {
        AddItemDialog("إضافة التزام", "اسم الالتزام", "المبلغ", currency, onDismiss = { addObligation = false }) { name, amount ->
            obligations = obligations + Obligation(System.currentTimeMillis(), name, amount)
            addObligation = false
        }
    }
    if (editBudget) {
        var value by remember { mutableStateOf(budgetText) }
        var curr by remember { mutableStateOf(currency) }
        AlertDialog(
            onDismissRequest = { editBudget = false },
            title = { Text("ميزانية الشهر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value, { value = it }, label = { Text("المبلغ الشهري") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(curr, { curr = it }, label = { Text("العملة") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    budgetText = value.filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
                    currency = curr.ifBlank { "ل.س" }
                    editBudget = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { editBudget = false }) { Text("إلغاء") } }
        )
    }
}

@Composable
private fun SummaryMetric(label: String, value: String) {
    Column {
        Text(label, color = mint, fontSize = 11.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun ExpenseItem(item: Expense, currency: String, onDelete: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(14.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.SemiBold, color = forest)
                Text("${item.date}  •  ${money(item.amount)} $currency", color = muted, fontSize = 12.sp)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, null, tint = Color(0xFFB85C5C)) }
        }
    }
}

@Composable
private fun AddItemDialog(title: String, nameLabel: String, amountLabel: String, currency: String, onDismiss: () -> Unit, onSave: (String, Double) -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(nameLabel) }, singleLine = true)
                OutlinedTextField(amount, { amount = it }, label = { Text("$amountLabel ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val parsed = amount.replace(',', '.').toDoubleOrNull()
                if (name.isNotBlank() && parsed != null && parsed > 0) onSave(name.trim(), parsed)
            }) { Text("إضافة") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } }
    )
}
