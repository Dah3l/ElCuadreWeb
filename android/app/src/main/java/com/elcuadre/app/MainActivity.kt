package com.elcuadre.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Bg = Color(0xFFFFF8F0)
private val Ink = Color(0xFF1D1B16)
private val Accent = Color(0xFF0F766E)
private val AccentSoft = Color(0xFFD9F2EC)
private val Warn = Color(0xFFB45309)
private val Danger = Color(0xFFB42318)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CuadreDb.get(this).dao()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Accent, background = Bg, surface = Color.White, onBackground = Ink, onSurface = Ink)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { App(dao) }
            }
        }
    }
}

private fun fmtDate(ts: Long): String = SimpleDateFormat("dd/MM HH:mm", Locale("es")).format(Date(ts))

@Composable
private fun App(dao: CuadreDao) {
    val employees by dao.employees().collectAsStateWithLifecycle(emptyList())
    val products by dao.products().collectAsStateWithLifecycle(emptyList())
    val shifts by dao.shifts().collectAsStateWithLifecycle(emptyList())
    val openShift by dao.openShift().collectAsStateWithLifecycle(null)
    val sales by dao.sales().collectAsStateWithLifecycle(emptyList())
    val expenses by dao.expenses().collectAsStateWithLifecycle(emptyList())
    var user by remember { mutableStateOf<Employee?>(null) }
    var tab by remember { mutableStateOf("Hoy") }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun say(text: String) { message = text }

    if (employees.isEmpty()) {
        CreateOwner { name, pin ->
            scope.launch {
                val id = dao.insertEmployee(Employee(name = name, pinHash = pinHash(name, pin), role = "DUENO"))
                user = Employee(id = id, name = name, pinHash = pinHash(name, pin), role = "DUENO")
                say("Dueño creado. Bienvenido, $name.")
            }
        }
        return
    }
    val current = user
    if (current == null) {
        Login(employees) { user = it; say("Hola, ${it.name}") }
        return
    }

    val shiftSales = sales.filter { it.shiftId == openShift?.id }
    val shiftExpenses = expenses.filter { it.shiftId == openShift?.id }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("El Cuadre", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(
                        if (openShift == null) "Sin turno abierto · ${current.name}" else "Turno de ${openShift!!.employeeName} desde ${fmtDate(openShift!!.openedAt)}",
                        color = if (openShift == null) Warn else Accent, fontSize = 13.sp
                    )
                }
                TextButton(onClick = { user = null }) { Text("Salir") }
            }
            if (message.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(message, color = Accent, fontSize = 13.sp, modifier = Modifier.background(AccentSoft, RoundedCornerShape(10.dp)).padding(10.dp).fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Hoy", "Vender", "Inventario", "Gastos", "Caja", "Ajustes").forEach { name ->
                    FilterChip(selected = tab == name, onClick = { tab = name }, label = { Text(name) })
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                "Hoy" -> Today(openShift, shiftSales, shiftExpenses, products, sales, expenses) { tab = it }
                "Vender" -> Sell(products, openShift, current, dao, ::say)
                "Inventario" -> Inventory(products, current, dao, ::say)
                "Gastos" -> Expenses(shiftExpenses, expenses, openShift, current, dao, ::say)
                "Caja" -> Cash(openShift, shifts, shiftSales, shiftExpenses, current, dao, ::say) { text ->
                    val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                    context.startActivity(Intent.createChooser(intent, "Compartir cierre"))
                }
                else -> Settings(employees, current, dao, ::say)
            }
        }
    }
}

@Composable
private fun CreateOwner(onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("El Cuadre", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Crea el dueño del negocio. Todo queda guardado en este teléfono, sin internet.", color = Color.Gray)
        Spacer(Modifier.height(20.dp))
        Field("Tu nombre", name) { name = it }
        Field("PIN de 4 a 6 números", pin, pin = true) { pin = it.filter { c -> c.isDigit() }.take(6) }
        if (error.isNotBlank()) Text(error, color = Danger)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            if (name.isBlank() || pin.length < 4) error = "Escribe tu nombre y un PIN de al menos 4 números."
            else onCreate(name.trim(), pin)
        }, Modifier.fillMaxWidth().height(54.dp)) { Text("Crear negocio") }
    }
}

@Composable
private fun Login(employees: List<Employee>, onLogin: (Employee) -> Unit) {
    var selected by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("El Cuadre", fontSize = 36.sp, fontWeight = FontWeight.Bold)
        Text("Elige tu nombre y escribe tu PIN. Cada venta, gasto y cierre queda a tu nombre.", color = Color.Gray)
        Spacer(Modifier.height(18.dp))
        employees.forEach { employee ->
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = employee; pin = ""; error = "" },
                colors = CardDefaults.cardColors(containerColor = if (selected?.id == employee.id) AccentSoft else Color.White)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(employee.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text(if (employee.role == "DUENO") "Dueño" else "Dependiente", color = Color.Gray, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Field("PIN", pin, pin = true) { pin = it.filter { c -> c.isDigit() }.take(6) }
        if (error.isNotBlank()) Text(error, color = Danger)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            val employee = selected
            if (employee != null && employee.pinHash == pinHash(employee.name, pin)) onLogin(employee)
            else error = "PIN incorrecto."
        }, Modifier.fillMaxWidth().height(54.dp)) { Text("Entrar") }
    }
}

@Composable
private fun Field(label: String, value: String, pin: Boolean = false, number: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        visualTransformation = if (pin) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (pin || number) KeyboardType.Number else KeyboardType.Text),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
private fun MoneyField(label: String, value: String, onChange: (String) -> Unit) = Field(label, value, number = true, onChange = onChange)

@Composable
private fun Stat(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
    }
}

@Composable
private fun Today(shift: Shift?, shiftSales: List<Sale>, shiftExpenses: List<Expense>, products: List<Product>, sales: List<Sale>, expenses: List<Expense>, go: (String) -> Unit) {
    val low = products.filter { it.stock <= it.minStock }
    val profitCup = shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents - it.costCents } - shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if (shift == null) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8C7))) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Abre un turno para empezar a vender", fontWeight = FontWeight.Bold)
                        Text("Así cada venta y cada peso queda amarrado al empleado del turno.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { go("Caja") }) { Text("Abrir turno") }
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Ventas del turno", money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents }), Modifier.weight(1f))
                Stat("Ganancia CUP", money(profitCup), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Efectivo CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "EFECTIVO" }.sumOf { it.totalCents }), Modifier.weight(1f))
                Stat("Transferencia CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents }), Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Ventas USD", money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD"), Modifier.weight(1f))
                Stat("Gastos del turno", money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }), Modifier.weight(1f))
            }
        }
        if (low.isNotEmpty()) item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8C7))) {
                Column(Modifier.padding(16.dp)) {
                    Text("Stock bajo", fontWeight = FontWeight.Bold, color = Warn)
                    low.take(8).forEach { Text("• ${it.name}: ${trimNum(it.stock)} ${it.unit}") }
                }
            }
        }
        item { Text("Últimas ventas", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        if (sales.isEmpty()) item { Text("Todavía no hay ventas.", color = Color.Gray) }
        items(sales.take(10)) { sale ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold)
                        Text("${sale.employeeName} · ${fmtDate(sale.createdAt)}", color = Color.Gray, fontSize = 12.sp)
                    }
                    Text(if (sale.payment == "EFECTIVO") "Efectivo" else "Transferencia", color = Accent)
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

private fun trimNum(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

@Composable
private fun Sell(products: List<Product>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var cart by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    val scope = rememberCoroutineScope()
    val visible = products.filter { it.name.contains(query, true) || it.category.contains(query, true) }
    val total = cart.entries.sumOf { (id, qty) -> Math.round((products.firstOrNull { it.id == id }?.priceCents ?: 0) * qty) }
    val cost = cart.entries.sumOf { (id, qty) -> Math.round((products.firstOrNull { it.id == id }?.costCents ?: 0) * qty) }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        if (shift == null) Text("Abre un turno en Caja antes de vender.", color = Warn, fontWeight = FontWeight.Bold)
        Field("Buscar producto", query) { query = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            listOf("EFECTIVO" to "Efectivo", "TRANSFERENCIA" to "Transferencia").forEach { (value, label) ->
                FilterChip(payment == value, { payment = value }, label = { Text(label) })
            }
            listOf("CUP", "USD").forEach { value -> FilterChip(currency == value, { currency = value }, label = { Text(value) }) }
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (visible.isEmpty()) item { Text("No hay productos. Añádelos en Inventario.", color = Color.Gray) }
            items(visible) { product ->
                val qty = cart[product.id] ?: 0.0
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.SemiBold)
                            Text("${money(product.priceCents)} · quedan ${trimNum(product.stock)} ${product.unit}", color = if (product.stock <= product.minStock) Warn else Color.Gray, fontSize = 12.sp)
                        }
                        if (qty > 0) {
                            OutlinedButton(onClick = {
                                cart = cart.toMutableMap().apply { val next = qty - 1; if (next <= 0) remove(product.id) else put(product.id, next) }
                            }) { Text("−") }
                            Text(trimNum(qty), Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { cart = cart + (product.id to qty + 1) }) { Text("+") }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = AccentSoft)) {
            Column(Modifier.padding(14.dp)) {
                Row {
                    Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(money(total, currency), fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Text("Ganancia bruta: ${money(total - cost, currency)}", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        val activeShift = shift ?: return@Button
                        scope.launch {
                            val saleId = dao.insertSale(Sale(shiftId = activeShift.id, employeeId = user.id, employeeName = user.name, payment = payment, currency = currency, totalCents = total, costCents = cost))
                            val items = cart.entries.mapNotNull { (id, qty) ->
                                products.firstOrNull { it.id == id }?.let { p -> SaleItem(saleId = saleId, productId = p.id, productName = p.name, quantity = qty, priceCents = p.priceCents, costCents = p.costCents) }
                            }
                            dao.insertSaleItems(items)
                            items.forEach { dao.addStock(it.productId, -it.quantity, System.currentTimeMillis(), user.id) }
                            cart = emptyMap()
                            say("Venta guardada por ${money(total, currency)} a nombre de ${user.name}.")
                        }
                    },
                    enabled = shift != null && cart.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Cobrar") }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun Inventory(products: List<Product>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var editing by remember { mutableStateOf<Product?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Inventario", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Button(onClick = { editing = null; showForm = true }) { Text("Nuevo producto") }
        }
        Field("Buscar", query) { query = it }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(products.filter { it.name.contains(query, true) || it.category.contains(query, true) }) { product ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(Modifier.padding(14.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Text("${product.category} · costo ${money(product.costCents)} · precio ${money(product.priceCents)}", color = Color.Gray, fontSize = 12.sp)
                                Text("Stock: ${trimNum(product.stock)} ${product.unit}" + if (product.stock <= product.minStock) " · bajo" else "", color = if (product.stock <= product.minStock) Warn else Accent)
                            }
                            TextButton(onClick = { editing = product; showForm = true }) { Text("Editar") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { scope.launch { dao.addStock(product.id, 1.0, System.currentTimeMillis(), user.id); dao.insertStockMove(StockMove(productId = product.id, productName = product.name, employeeId = user.id, employeeName = user.name, delta = 1.0, reason = "Entrada rápida")); say("Entrada registrada en ${product.name}.") } }) { Text("+1 entrada") }
                            OutlinedButton(onClick = { scope.launch { dao.addStock(product.id, -1.0, System.currentTimeMillis(), user.id); dao.insertStockMove(StockMove(productId = product.id, productName = product.name, employeeId = user.id, employeeName = user.name, delta = -1.0, reason = "Ajuste -1")); say("Ajuste registrado en ${product.name}.") } }) { Text("−1 ajuste") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
    if (showForm) ProductDialog(editing, user, dao, { showForm = false }, say)
}

@Composable
private fun ProductDialog(product: Product?, user: Employee, dao: CuadreDao, close: () -> Unit, say: (String) -> Unit) {
    var name by remember { mutableStateOf(product?.name ?: "") }
    var category by remember { mutableStateOf(product?.category ?: "Comida") }
    var unit by remember { mutableStateOf(product?.unit ?: "unidad") }
    var cost by remember { mutableStateOf(product?.let { (it.costCents / 100.0).toString() } ?: "") }
    var price by remember { mutableStateOf(product?.let { (it.priceCents / 100.0).toString() } ?: "") }
    var stock by remember { mutableStateOf(product?.stock?.let { trimNum(it) } ?: "0") }
    var minStock by remember { mutableStateOf(product?.minStock?.let { trimNum(it) } ?: "5") }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (product == null) "Nuevo producto" else "Editar producto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("Nombre", name) { name = it }
                Field("Categoría", category) { category = it }
                Field("Unidad (unidad, libra, paquete)", unit) { unit = it }
                MoneyField("Costo CUP", cost) { cost = it }
                MoneyField("Precio CUP", price) { price = it }
                Field("Stock actual", stock, number = true) { stock = it }
                Field("Avisar si baja de", minStock, number = true) { minStock = it }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) return@Button
                scope.launch {
                    val value = Product(
                        id = product?.id ?: 0, name = name.trim(), category = category.ifBlank { "General" }, unit = unit.ifBlank { "unidad" },
                        costCents = parseMoney(cost), priceCents = parseMoney(price), stock = stock.toDoubleOrNull() ?: 0.0,
                        minStock = minStock.toDoubleOrNull() ?: 5.0, updatedAt = System.currentTimeMillis(), updatedBy = user.id
                    )
                    if (product == null) dao.insertProduct(value) else dao.updateProduct(value)
                    say("Producto guardado: ${value.name}.")
                    close()
                }
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (product != null) TextButton(onClick = { scope.launch { dao.deactivateProduct(product.id, System.currentTimeMillis(), user.id); say("Producto retirado: ${product.name}."); close() } }) { Text("Retirar", color = Danger) }
                TextButton(onClick = close) { Text("Cancelar") }
            }
        }
    )
}

@Composable
private fun Expenses(shiftExpenses: List<Expense>, all: List<Expense>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var concept by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Gastos del turno", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (shift == null) Text("Abre un turno en Caja para registrar gastos.", color = Warn)
            Field("Concepto", concept) { concept = it }
            MoneyField("Monto", amount) { amount = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(payment == "EFECTIVO", { payment = "EFECTIVO" }, label = { Text("Efectivo") })
                FilterChip(payment == "TRANSFERENCIA", { payment = "TRANSFERENCIA" }, label = { Text("Transferencia") })
                FilterChip(currency == "CUP", { currency = "CUP" }, label = { Text("CUP") })
                FilterChip(currency == "USD", { currency = "USD" }, label = { Text("USD") })
            }
            Button(onClick = {
                val active = shift ?: return@Button
                if (concept.isBlank() || parseMoney(amount) <= 0) return@Button
                scope.launch {
                    dao.insertExpense(Expense(shiftId = active.id, employeeId = user.id, employeeName = user.name, concept = concept.trim(), payment = payment, currency = currency, amountCents = parseMoney(amount)))
                    say("Gasto guardado a nombre de ${user.name}.")
                    concept = ""; amount = ""
                }
            }, enabled = shift != null, modifier = Modifier.fillMaxWidth()) { Text("Guardar gasto") }
            Spacer(Modifier.height(8.dp))
            Text("Este turno: ${money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents })}", fontWeight = FontWeight.Bold)
        }
        items(all.take(30)) { expense ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(expense.concept, fontWeight = FontWeight.SemiBold)
                        Text("${expense.employeeName} · ${fmtDate(expense.createdAt)} · ${if (expense.payment == "EFECTIVO") "Efectivo" else "Transferencia"}", color = Color.Gray, fontSize = 12.sp)
                    }
                    Text(money(expense.amountCents, expense.currency), fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Cash(shift: Shift?, shifts: List<Shift>, sales: List<Sale>, expenses: List<Expense>, user: Employee, dao: CuadreDao, say: (String) -> Unit, share: (String) -> Unit) {
    var openingCup by remember { mutableStateOf("") }
    var openingUsd by remember { mutableStateOf("") }
    var countedCup by remember { mutableStateOf("") }
    var countedUsd by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun expected(currency: String, opening: Long): Long =
        opening + sales.filter { it.currency == currency && it.payment == "EFECTIVO" }.sumOf { it.totalCents } -
            expenses.filter { it.currency == currency && it.payment == "EFECTIVO" }.sumOf { it.amountCents }
    fun transfers(currency: String): Long =
        sales.filter { it.currency == currency && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents } -
            expenses.filter { it.currency == currency && it.payment == "TRANSFERENCIA" }.sumOf { it.amountCents }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shift == null) {
            item {
                Text("Abrir turno", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Empleado: ${user.name}. El fondo es el efectivo con que empieza la caja.", color = Color.Gray)
                MoneyField("Fondo inicial CUP", openingCup) { openingCup = it }
                MoneyField("Fondo inicial USD", openingUsd) { openingUsd = it }
                Button(onClick = {
                    scope.launch {
                        dao.insertShift(Shift(employeeId = user.id, employeeName = user.name, openingCupCents = parseMoney(openingCup), openingUsdCents = parseMoney(openingUsd)))
                        say("Turno abierto para ${user.name}.")
                    }
                }, Modifier.fillMaxWidth().height(52.dp)) { Text("Abrir mi turno") }
            }
        } else {
            val expCup = expected("CUP", shift.openingCupCents)
            val expUsd = expected("USD", shift.openingUsdCents)
            val diffCup = parseMoney(countedCup) - expCup
            val diffUsd = parseMoney(countedUsd) - expUsd
            item {
                Text("Cerrar turno de ${shift.employeeName}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Abierto ${fmtDate(shift.openedAt)} · fondo ${money(shift.openingCupCents)} / ${money(shift.openingUsdCents, "USD")}", color = Color.Gray)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Efectivo esperado CUP", money(expCup), Modifier.weight(1f))
                    Stat("Transferencias CUP", money(transfers("CUP")), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Efectivo esperado USD", money(expUsd, "USD"), Modifier.weight(1f))
                    Stat("Transferencias USD", money(transfers("USD"), "USD"), Modifier.weight(1f))
                }
                MoneyField("Efectivo contado CUP", countedCup) { countedCup = it }
                if (countedCup.isNotBlank()) Text(
                    when { diffCup == 0L -> "CUP cuadra exacto."; diffCup > 0 -> "Sobran ${money(diffCup)}."; else -> "Faltan ${money(-diffCup)}." },
                    color = if (diffCup == 0L) Accent else Danger, fontWeight = FontWeight.Bold
                )
                MoneyField("Efectivo contado USD", countedUsd) { countedUsd = it }
                if (countedUsd.isNotBlank()) Text(
                    when { diffUsd == 0L -> "USD cuadra exacto."; diffUsd > 0 -> "Sobran ${money(diffUsd, "USD")}."; else -> "Faltan ${money(-diffUsd, "USD")}." },
                    color = if (diffUsd == 0L) Accent else Danger, fontWeight = FontWeight.Bold
                )
                Field("Nota del cierre", note) { note = it }
                Button(onClick = {
                    scope.launch {
                        val closed = shift.copy(
                            closedAt = System.currentTimeMillis(), countedCupCents = parseMoney(countedCup), countedUsdCents = parseMoney(countedUsd),
                            expectedCupCents = expCup, expectedUsdCents = expUsd, transferCupCents = transfers("CUP"), transferUsdCents = transfers("USD"),
                            note = note.trim(), closedBy = user.id
                        )
                        dao.updateShift(closed)
                        say("Turno cerrado. Diferencia CUP: ${money(diffCup)}.")
                    }
                }, Modifier.fillMaxWidth().height(52.dp)) { Text("Cerrar turno") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    share(
                        "CIERRE DE TURNO — El Cuadre\nEmpleado: ${shift.employeeName}\nApertura: ${fmtDate(shift.openedAt)}\n" +
                            "Ventas CUP: ${money(sales.filter { it.currency == "CUP" }.sumOf { it.totalCents })}\n" +
                            "Efectivo esperado CUP: ${money(expCup)}\nEfectivo contado CUP: ${money(parseMoney(countedCup))}\nDiferencia CUP: ${money(diffCup)}\n" +
                            "Transferencias CUP: ${money(transfers("CUP"))}\nEfectivo esperado USD: ${money(expUsd, "USD")}\n" +
                            "Efectivo contado USD: ${money(parseMoney(countedUsd), "USD")}\nDiferencia USD: ${money(diffUsd, "USD")}\n" +
                            if (note.isNotBlank()) "Nota: $note" else ""
                    )
                }, Modifier.fillMaxWidth()) { Text("Compartir resumen por WhatsApp") }
                Text("Para cambiar de turno: cierra este y el siguiente empleado entra con su PIN y abre el suyo con el fondo que queda.", color = Color.Gray, fontSize = 12.sp)
            }
        }
        item { Text("Historial de turnos", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        items(shifts.take(30)) { itemShift ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${itemShift.employeeName} · ${fmtDate(itemShift.openedAt)}", fontWeight = FontWeight.Bold)
                    if (itemShift.closedAt == null) Text("Abierto", color = Accent)
                    else {
                        val diff = (itemShift.countedCupCents ?: 0) - (itemShift.expectedCupCents ?: 0)
                        Text("Cerrado ${fmtDate(itemShift.closedAt)} · esperado ${money(itemShift.expectedCupCents ?: 0)} · contado ${money(itemShift.countedCupCents ?: 0)} · diferencia ${money(diff)}", color = if (diff == 0L) Accent else Danger, fontSize = 12.sp)
                        if (itemShift.note.isNotBlank()) Text(itemShift.note, color = Color.Gray, fontSize = 12.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun Settings(employees: List<Employee>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Empleados", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Cada empleado entra con su PIN y todo queda guardado a su nombre.", color = Color.Gray)
        }
        items(employees) { employee ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(employee.name, fontWeight = FontWeight.Bold)
                        Text(if (employee.role == "DUENO") "Dueño" else "Dependiente", color = Color.Gray, fontSize = 12.sp)
                    }
                    if (user.role == "DUENO" && employee.id != user.id) {
                        TextButton(onClick = { scope.launch { dao.deactivateEmployee(employee.id); say("Empleado retirado: ${employee.name}. Su historial se conserva.") } }) { Text("Retirar", color = Danger) }
                    }
                }
            }
        }
        if (user.role == "DUENO") item {
            Spacer(Modifier.height(8.dp))
            Text("Añadir dependiente", fontWeight = FontWeight.Bold)
            Field("Nombre", name) { name = it }
            Field("PIN de 4 a 6 números", pin, pin = true) { pin = it.filter { c -> c.isDigit() }.take(6) }
            Button(onClick = {
                if (name.isBlank() || pin.length < 4) return@Button
                scope.launch {
                    dao.insertEmployee(Employee(name = name.trim(), pinHash = pinHash(name.trim(), pin), role = "DEPENDIENTE"))
                    say("Dependiente creado: ${name.trim()}.")
                    name = ""; pin = ""
                }
            }, Modifier.fillMaxWidth()) { Text("Crear empleado") }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = AccentSoft)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Sin internet", fontWeight = FontWeight.Bold)
                    Text("Productos, turnos, ventas, gastos y cierres viven en este teléfono. El respaldo exportable llega en el bloque de reportes; mientras tanto no borres los datos de la app.")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
