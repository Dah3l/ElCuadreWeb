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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Menu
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

// Sistema visual compartido: tarjetas con borde suave, títulos y etiquetas
private val Line = Color(0xFFEDE6DA)
private val AppCardShape = RoundedCornerShape(18.dp)
private val AppCardBorder = BorderStroke(1.dp, Line)

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 4.dp, bottom = 2.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
        if (subtitle != null) Text(subtitle, color = Color.Gray, fontSize = 13.sp)
    }
}

@Composable
private fun Pill(text: String, fg: Color, bg: Color) {
    Text(
        text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
        modifier = Modifier.background(bg, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 4.dp)
    )
}

@Composable
private fun BrandHeader() {
    Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).background(Accent, CircleShape), contentAlignment = Alignment.Center) {
            Text("🧮", fontSize = 34.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text("El Cuadre", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
    }
}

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

/** Confirmación obligatoria antes de cualquier acción que mueva dinero o datos. */
@Composable
private fun ConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    danger: Boolean = false,
    highlight: String? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                if (highlight != null) {
                    Text(
                        highlight, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Accent,
                        modifier = Modifier.fillMaxWidth().background(AccentSoft, RoundedCornerShape(12.dp)).padding(14.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                }
                Text(body)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (danger) ButtonDefaults.buttonColors(containerColor = Danger) else ButtonDefaults.buttonColors()
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun paymentLabel(payment: String): String = if (payment == "EFECTIVO") "Efectivo" else "Transferencia"

@Composable
private fun App(dao: CuadreDao) {
    val employees by dao.employees().collectAsStateWithLifecycle(emptyList())
    val products by dao.products().collectAsStateWithLifecycle(emptyList())
    val shifts by dao.shifts().collectAsStateWithLifecycle(emptyList())
    val openShift by dao.openShift().collectAsStateWithLifecycle(null)
    val sales by dao.sales().collectAsStateWithLifecycle(emptyList())
    val expenses by dao.expenses().collectAsStateWithLifecycle(emptyList())
    val saleItems by dao.saleItems().collectAsStateWithLifecycle(emptyList())
    var user by remember { mutableStateOf<Employee?>(null) }
    var tab by remember { mutableStateOf("Hoy") }
    var message by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }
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

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet {
                // Encabezado del menú con el usuario y el estado del turno
                Column(Modifier.fillMaxWidth().background(Accent).padding(horizontal = 20.dp, vertical = 22.dp)) {
                    Text("El Cuadre", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Spacer(Modifier.height(6.dp))
                    Text("${current.name} · ${if (current.role == "DUENO") "Dueño" else "Dependiente"}", color = Color.White, fontSize = 14.sp)
                    Spacer(Modifier.height(8.dp))
                    Pill(
                        if (openShift == null) "Sin turno abierto" else "Turno de ${openShift!!.employeeName}",
                        fg = if (openShift == null) Warn else Accent,
                        bg = if (openShift == null) Color(0xFFFFE8C7) else Color.White
                    )
                }
                Spacer(Modifier.height(4.dp))
                Spacer(Modifier.height(8.dp))
                @Composable fun drawerItem(name: String, hint: String) {
                    NavigationDrawerItem(
                        label = {
                            Column {
                                Text(name, fontWeight = if (tab == name) FontWeight.Bold else FontWeight.Normal)
                                Text(hint, color = Color.Gray, fontSize = 12.sp)
                            }
                        },
                        selected = tab == name,
                        onClick = { tab = name; scope.launch { drawerState.close() } },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                    )
                }
                Text("Principal", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 6.dp, bottom = 2.dp))
                drawerItem("Hoy", "Resumen del turno y accesos")
                drawerItem("Vender", "Buscar por nombre o precio y cobrar")
                Text("Negocio", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp))
                drawerItem("Inventario", "Productos y stock")
                drawerItem("Gastos", "Salidas del turno")
                drawerItem("Caja", "Abrir, cerrar e historial de turnos")
                if (current.role == "DUENO") {
                    Text("Administración", color = Color.Gray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp))
                    drawerItem("Ajustes", "Empleados y dueños")
                }
                Spacer(Modifier.weight(1f))
                HorizontalDivider()
                NavigationDrawerItem(
                    label = { Text("Salir") },
                    selected = false,
                    onClick = { scope.launch { drawerState.close() }; confirmLogout = true },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    ) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        // Cabecera: menú a la izquierda, título y estado del turno, salir a la derecha
        Surface(color = Color.White, shadowElevation = 2.dp) {
            Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }) {
                        Icon(Icons.Filled.Menu, contentDescription = "Abrir menú", tint = Ink)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                        Text(if (tab == "Hoy") "El Cuadre" else tab, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            if (openShift == null) "Sin turno abierto · ${current.name}" else "Turno de ${openShift!!.employeeName} desde ${fmtDate(openShift!!.openedAt)}",
                            color = if (openShift == null) Warn else Accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { confirmLogout = true }) {
                        Icon(Icons.Filled.ExitToApp, contentDescription = "Salir", tint = Color.Gray)
                    }
                }
                if (message.isNotBlank()) {
                    Text(
                        message, color = Accent, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp).background(AccentSoft, RoundedCornerShape(10.dp)).padding(10.dp).fillMaxWidth()
                    )
                }
            }
        }
        Box(Modifier.weight(1f)) {
            when (tab) {
                "Hoy" -> Today(openShift, shiftSales, shiftExpenses, products, sales, expenses, current.role == "DUENO") { tab = it }
                "Vender" -> Sell(products, saleItems, openShift, current, dao, ::say)
                "Inventario" -> Inventory(products, current, dao, ::say)
                "Gastos" -> Expenses(shiftExpenses, expenses, openShift, current, dao, ::say)
                "Caja" -> Cash(openShift, shifts, sales, expenses, saleItems, current, dao, ::say, onClosed = { tab = "Hoy"; user = null }) { text ->
                    val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                    context.startActivity(Intent.createChooser(intent, "Compartir cierre"))
                }
                "Ajustes" -> if (current.role == "DUENO") Settings(employees, current, dao, ::say)
                             else Today(openShift, shiftSales, shiftExpenses, products, sales, expenses, false) { tab = it }
                else -> Today(openShift, shiftSales, shiftExpenses, products, sales, expenses, current.role == "DUENO") { tab = it }
            }
            if (tab != "Vender") ExtendedFloatingActionButton(
                onClick = { tab = "Vender" },
                modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
                containerColor = Accent, contentColor = Color.White
            ) { Text("＋  Vender", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        }
    }
    }
    if (confirmLogout) ConfirmDialog(
        title = "¿Salir de tu sesión?",
        body = "Vas a salir como ${current.name}." + if (openShift != null) " Ojo: el turno de ${openShift!!.employeeName} sigue abierto; salir no lo cierra ni mueve dinero." else " No hay turno abierto.",
        confirmLabel = "Sí, salir",
        onDismiss = { confirmLogout = false },
        onConfirm = { confirmLogout = false; tab = "Hoy"; user = null }
    )
}

@Composable
private fun CreateOwner(onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        BrandHeader()
        Text("Crea el dueño del negocio. Todo queda guardado en este teléfono, sin internet.", color = Color.Gray)
        Spacer(Modifier.height(20.dp))
        Field("Tu nombre", name) { name = it }
        Field("PIN de 4 a 6 números", pin, pin = true) { pin = it.filter { c -> c.isDigit() }.take(6) }
        if (error.isNotBlank()) Text(error, color = Danger)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            if (name.isBlank() || pin.length < 4) error = "Escribe tu nombre y un PIN de al menos 4 números."
            else { error = ""; confirm = true }
        }, Modifier.fillMaxWidth().height(54.dp)) { Text("Crear negocio") }
    }
    if (confirm) ConfirmDialog(
        title = "¿Crear el negocio?",
        body = "Dueño: ${name.trim()}\n\nSerá el primer dueño, con acceso total: Ajustes, empleados, otros dueños y todo el dinero. Guarda bien tu PIN; sin él no podrás entrar como dueño.",
        confirmLabel = "Sí, crear dueño",
        onDismiss = { confirm = false },
        onConfirm = { confirm = false; onCreate(name.trim(), pin) }
    )
}

@Composable
private fun Login(employees: List<Employee>, onLogin: (Employee) -> Unit) {
    var selected by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        BrandHeader()
        Text("Elige tu nombre y escribe tu PIN. Cada venta, gasto y cierre queda a tu nombre.", color = Color.Gray)
        Spacer(Modifier.height(18.dp))
        employees.forEach { employee ->
            val isSelected = selected?.id == employee.id
            Card(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { selected = employee; pin = ""; error = "" },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = if (isSelected) AccentSoft else Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Accent else Color(0xFFEDE6DA))
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Avatar con inicial del nombre
                    Box(
                        Modifier.size(42.dp).background(if (isSelected) Accent else Color(0xFFEDE6DA), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            employee.name.trim().take(1).uppercase(),
                            color = if (isSelected) Color.White else Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(employee.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text(if (employee.role == "DUENO") "Dueño" else "Dependiente", color = Color.Gray, fontSize = 12.sp)
                    }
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
private fun Stat(title: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Card(
        if (onClick != null) modifier.clickable { onClick() } else modifier,
        colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp, maxLines = 2)
            Spacer(Modifier.height(4.dp))
            Text(value, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink, maxLines = 1)
        }
    }
}

@Composable
private fun Today(shift: Shift?, shiftSales: List<Sale>, shiftExpenses: List<Expense>, products: List<Product>, sales: List<Sale>, expenses: List<Expense>, isOwner: Boolean, go: (String) -> Unit) {
    val low = products.filter { it.stock <= it.minStock }
    val profitCup = shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents - it.costCents } - shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            if (shift == null) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8C7)), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Abre un turno para empezar a vender", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Así cada venta y cada peso queda amarrado al empleado del turno.", color = Color.Gray)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { go("Caja") }, Modifier.fillMaxWidth().height(54.dp)) { Text("Abrir turno", fontSize = 17.sp) }
                    }
                }
            } else {
                Card(colors = CardDefaults.cardColors(containerColor = AccentSoft), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Turno abierto", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Accent)
                        Text("Para vender usa el botón flotante «Vender» de abajo a la derecha, siempre a mano.", color = Color.Gray)
                    }
                }
            }
        }
        item { SectionHeader("Resumen del turno") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Ventas del turno CUP", money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents }), Modifier.weight(1f)) { go("Caja") }
                if (isOwner) Stat("Ganancia CUP", money(profitCup), Modifier.weight(1f)) { go("Caja") }
                else Stat("Ventas del turno USD", money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD"), Modifier.weight(1f)) { go("Caja") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat("Efectivo CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "EFECTIVO" }.sumOf { it.totalCents }), Modifier.weight(1f)) { go("Caja") }
                Stat("Transferencia CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents }), Modifier.weight(1f)) { go("Caja") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Stat(if (isOwner) "Ventas USD" else "Ventas en efectivo USD", money(shiftSales.filter { it.currency == "USD" && (isOwner || it.payment == "EFECTIVO") }.sumOf { it.totalCents }, "USD"), Modifier.weight(1f)) { go("Caja") }
                Stat("Gastos del turno CUP", money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }), Modifier.weight(1f)) { go("Gastos") }
            }
        }
        if (low.isNotEmpty()) item {
            Card(Modifier.fillMaxWidth().clickable { go("Inventario") }, colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8C7)), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Stock bajo: ${low.size} producto(s)", fontWeight = FontWeight.Bold, color = Warn)
                        Text(low.take(3).joinToString(" · ") { "${it.name} (${trimNum(it.stock)} ${it.unit})" }, color = Color.Gray, fontSize = 12.sp)
                    }
                    Text("Ver ›", color = Warn, fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Text("Ir a", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { go("Inventario") }, Modifier.weight(1f).height(52.dp)) { Text("Inventario") }
                OutlinedButton(onClick = { go("Gastos") }, Modifier.weight(1f).height(52.dp)) { Text("Gastos") }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { go("Caja") }, Modifier.weight(1f).height(52.dp)) { Text("Caja y turnos") }
                if (isOwner) OutlinedButton(onClick = { go("Ajustes") }, Modifier.weight(1f).height(52.dp)) { Text("Ajustes") }
                else Spacer(Modifier.weight(1f))
            }
        }
        item { Text("Últimas ventas", fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        if (sales.isEmpty()) item { Text("Todavía no hay ventas.", color = Color.Gray) }
        items(sales.take(3)) { sale ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold)
                        Text("${sale.employeeName} · ${fmtDate(sale.createdAt)}", color = Color.Gray, fontSize = 12.sp)
                    }
                    Text(if (sale.payment == "EFECTIVO") "Efectivo" else "Transferencia", color = Accent, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item { Spacer(Modifier.height(92.dp)) }
    }
}

private fun trimNum(value: Double): String = if (value % 1.0 == 0.0) value.toLong().toString() else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

@Composable
private fun Sell(products: List<Product>, saleItems: List<SaleItem>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var searchByPrice by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("Todos") }
    var cart by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    var currencyMenu by remember { mutableStateOf(false) }
    var confirmSale by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val categories = products.map { it.category }.distinct().sorted()
    val soldQty = saleItems.groupBy { it.productId }.mapValues { entry -> entry.value.sumOf { it.quantity } }
    val searched = products.filter { product ->
        if (query.isBlank()) true
        else if (searchByPrice) {
            val cents = parseMoney(query)
            cents > 0 && (product.priceCents == cents || (product.priceCents / 100.0).toString().startsWith(query.trim()))
        } else product.name.contains(query, true) || product.category.contains(query, true)
    }
    val visible = when (filter) {
        "Todos" -> searched.sortedBy { it.name.lowercase() }
        "Más vendidos" -> searched.sortedByDescending { soldQty[it.id] ?: 0.0 }
        else -> searched.filter { it.category == filter }.sortedBy { it.name.lowercase() }
    }
    val total = cart.entries.sumOf { (id, qty) -> Math.round((products.firstOrNull { it.id == id }?.priceCents ?: 0) * qty) }
    val cost = cart.entries.sumOf { (id, qty) -> Math.round((products.firstOrNull { it.id == id }?.costCents ?: 0) * qty) }
    val cartCount = cart.values.sum()

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        if (shift == null) {
            Text("Abre un turno en Caja antes de vender. Puedes mirar productos, pero no cobrar.", color = Warn, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!searchByPrice, { searchByPrice = false; query = "" }, label = { Text("Buscar por nombre") })
            FilterChip(searchByPrice, { searchByPrice = true; query = "" }, label = { Text("Buscar por precio") })
        }
        OutlinedTextField(
            value = query,
            onValueChange = { value -> query = if (searchByPrice) value.filter { it.isDigit() || it == '.' || it == ',' }.take(9) else value },
            label = { Text(if (searchByPrice) "Precio exacto, ej. 250" else "Nombre o categoría del producto") },
            placeholder = { Text(if (searchByPrice) "Escribe el precio" else "Ej. pan, jugo, comida") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = if (searchByPrice) KeyboardType.Decimal else KeyboardType.Text),
            trailingIcon = if (query.isNotBlank()) ({ TextButton(onClick = { query = "" }) { Text("Limpiar") } }) else null,
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Todos", "Más vendidos").plus(categories).forEach { name ->
                FilterChip(filter == name, { filter = name }, label = { Text(name) })
            }
        }
        Text("${visible.size} producto(s) · toca un producto para añadirlo", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(vertical = 4.dp))
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (visible.isEmpty()) item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8C7)), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("No aparece ningún producto", fontWeight = FontWeight.Bold, color = Warn)
                        Text(if (searchByPrice && query.isNotBlank()) "Ningún producto cuesta ${money(parseMoney(query))}. Revisa el precio o busca por nombre." else "Prueba con otro nombre, otra categoría o añade el producto en Inventario.", color = Color.Gray)
                    }
                }
            }
            items(visible) { product ->
                val qty = cart[product.id] ?: 0.0
                Card(
                    Modifier.fillMaxWidth().clickable { cart = cart + (product.id to qty + 1) },
                    colors = CardDefaults.cardColors(containerColor = if (qty > 0) AccentSoft else Color.White)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text("${product.category} · quedan ${trimNum(product.stock)} ${product.unit}" + if (filter == "Más vendidos" && (soldQty[product.id] ?: 0.0) > 0) " · vendidos ${trimNum(soldQty[product.id] ?: 0.0)}" else "", color = if (product.stock <= product.minStock) Warn else Color.Gray, fontSize = 12.sp)
                            Spacer(Modifier.height(4.dp))
                            Pill(money(product.priceCents), fg = Accent, bg = AccentSoft)
                        }
                        if (qty > 0) {
                            OutlinedButton(onClick = {
                                cart = cart.toMutableMap().apply { val next = qty - 1; if (next <= 0) remove(product.id) else put(product.id, next) }
                            }) { Text("−", fontSize = 18.sp) }
                            Text(trimNum(qty), Modifier.padding(horizontal = 8.dp), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Button(onClick = { cart = cart + (product.id to qty + 1) }) { Text("+", fontSize = 18.sp) }
                        } else {
                            Button(onClick = { cart = cart + (product.id to 1.0) }) { Text("Añadir") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(4.dp)) }
        }
        // Carrito siempre visible encima del cobro: qué se vende, cantidad y precio por línea.
        Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Carrito · ${trimNum(cartCount)} producto(s)", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (cart.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Vaciar", color = Danger) }
                }
                if (cart.isEmpty()) Text("Todavía no has añadido productos. Toca uno de la lista.", color = Color.Gray, fontSize = 13.sp)
                cart.entries.forEach { (id, qty) ->
                    val product = products.firstOrNull { it.id == id }
                    if (product != null) Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text("${product.name} × ${trimNum(qty)}", fontWeight = FontWeight.SemiBold)
                            Text("${money(product.priceCents, currency)} c/u", color = Color.Gray, fontSize = 12.sp)
                        }
                        TextButton(onClick = {
                            cart = cart.toMutableMap().apply { val next = qty - 1; if (next <= 0) remove(id) else put(id, next) }
                        }) { Text("−", fontSize = 18.sp) }
                        TextButton(onClick = { cart = cart + (id to qty + 1) }) { Text("+", fontSize = 18.sp) }
                        Text(money(Math.round(product.priceCents * qty), currency), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf("EFECTIVO" to "Efectivo", "TRANSFERENCIA" to "Transferencia").forEach { (value, label) ->
                Button(
                    onClick = { payment = value },
                    modifier = Modifier.weight(1f).height(52.dp),
                    colors = if (payment == value) ButtonDefaults.buttonColors(containerColor = Accent)
                             else ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Ink)
                ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            }
            Box {
                OutlinedButton(onClick = { currencyMenu = true }, Modifier.height(52.dp)) { Text("$currency ▾", fontWeight = FontWeight.Bold) }
                DropdownMenu(expanded = currencyMenu, onDismissRequest = { currencyMenu = false }) {
                    listOf("CUP", "USD").forEach { value ->
                        DropdownMenuItem(text = { Text(value) }, onClick = { currency = value; currencyMenu = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = AccentSoft), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Total a cobrar", fontWeight = FontWeight.Bold)
                        Text("Pago: ${paymentLabel(payment)} · $currency", color = Accent, fontWeight = FontWeight.Bold)
                        if (user.role == "DUENO") Text("Ganancia bruta: ${money(total - cost, currency)}", color = Color.Gray, fontSize = 12.sp)
                    }
                    Text(money(total, currency), fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink)
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { confirmSale = true },
                    enabled = shift != null && cart.isNotEmpty(), modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Cobrar ${money(total, currency)} · ${paymentLabel(payment)}", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
    if (confirmClear) ConfirmDialog(
        title = "¿Vaciar el carrito?",
        body = "Se quitarán ${trimNum(cartCount)} producto(s) por ${money(total, currency)}. No se ha cobrado nada todavía.",
        confirmLabel = "Sí, vaciar",
        danger = true,
        onDismiss = { confirmClear = false },
        onConfirm = { confirmClear = false; cart = emptyMap() }
    )
    if (confirmSale && shift != null) {
        val lines = cart.entries.mapNotNull { (id, qty) ->
            products.firstOrNull { it.id == id }?.let { prod ->
                "• ${prod.name} × ${trimNum(qty)}  —  ${money(prod.priceCents, currency)} c/u  =  ${money(Math.round(prod.priceCents * qty), currency)}"
            }
        }.joinToString("\n")
        ConfirmDialog(
            title = "¿Confirmar esta venta?",
            highlight = "${money(total, currency)}  ·  ${paymentLabel(payment)}",
            body = "$lines\n\nEmpleado: ${user.name}\n\nRevisa bien: el total de arriba es lo que vas a cobrar y el método es ${paymentLabel(payment).lowercase()} en $currency. Al confirmar se descuenta el inventario y la venta queda guardada en el turno.",
            confirmLabel = "Sí, cobrar ${money(total, currency)}",
            onDismiss = { confirmSale = false },
            onConfirm = {
                confirmSale = false
                val activeShift = shift
                scope.launch {
                    val saleId = dao.insertSale(Sale(shiftId = activeShift.id, employeeId = user.id, employeeName = user.name, payment = payment, currency = currency, totalCents = total, costCents = cost))
                    val items = cart.entries.mapNotNull { (id, qty) ->
                        products.firstOrNull { it.id == id }?.let { prod -> SaleItem(saleId = saleId, productId = prod.id, productName = prod.name, quantity = qty, priceCents = prod.priceCents, costCents = prod.costCents) }
                    }
                    dao.insertSaleItems(items)
                    items.forEach { dao.addStock(it.productId, -it.quantity, System.currentTimeMillis(), user.id) }
                    cart = emptyMap(); query = ""
                    say("Venta guardada por ${money(total, currency)} en ${paymentLabel(payment).lowercase()} a nombre de ${user.name}.")
                }
            }
        )
    }
}

@Composable
private fun Inventory(products: List<Product>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var editing by remember { mutableStateOf<Product?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pendingMove by remember { mutableStateOf<Pair<Product, Double>?>(null) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionHeader("Inventario", "Productos, precios y stock") }
            Button(onClick = { editing = null; showForm = true }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nuevo")
            }
        }
        Field("Buscar producto o categoría", query) { query = it }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(products.filter { it.name.contains(query, true) || it.category.contains(query, true) }) { product ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Row {
                            Column(Modifier.weight(1f)) {
                                Text(product.name, fontWeight = FontWeight.Bold)
                                Text("${product.category} · " + (if (user.role == "DUENO") "costo ${money(product.costCents)} · " else "") + "precio ${money(product.priceCents)}", color = Color.Gray, fontSize = 12.sp)
                                Spacer(Modifier.height(6.dp))
                                if (product.stock <= product.minStock) Pill("Stock bajo · ${trimNum(product.stock)} ${product.unit}", fg = Warn, bg = Color(0xFFFFE8C7))
                                else Pill("Stock ${trimNum(product.stock)} ${product.unit}", fg = Accent, bg = AccentSoft)
                            }
                            TextButton(onClick = { editing = product; showForm = true }) { Text("Editar") }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { pendingMove = product to 1.0 }) { Text("+1 entrada") }
                            OutlinedButton(onClick = { pendingMove = product to -1.0 }) { Text("−1 ajuste") }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(92.dp)) }
        }
    }
    if (showForm) ProductDialog(editing, user, dao, { showForm = false }, say)
    pendingMove?.let { (product, delta) ->
        ConfirmDialog(
            title = if (delta > 0) "¿Registrar entrada de stock?" else "¿Registrar ajuste de stock?",
            body = "${product.name}\nStock actual: ${trimNum(product.stock)} ${product.unit}\nCambio: ${if (delta > 0) "+1" else "−1"} ${product.unit}\nStock resultante: ${trimNum(product.stock + delta)} ${product.unit}\nEmpleado: ${user.name}\n\nEl movimiento queda guardado a tu nombre.",
            confirmLabel = if (delta > 0) "Sí, sumar 1" else "Sí, restar 1",
            danger = delta < 0,
            onDismiss = { pendingMove = null },
            onConfirm = {
                pendingMove = null
                scope.launch {
                    dao.addStock(product.id, delta, System.currentTimeMillis(), user.id)
                    dao.insertStockMove(StockMove(productId = product.id, productName = product.name, employeeId = user.id, employeeName = user.name, delta = delta, reason = if (delta > 0) "Entrada rápida" else "Ajuste -1"))
                    say(if (delta > 0) "Entrada registrada en ${product.name}." else "Ajuste registrado en ${product.name}.")
                }
            }
        )
    }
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
    var error by remember { mutableStateOf("") }
    var confirmSave by remember { mutableStateOf(false) }
    var confirmRetire by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (product == null) "Nuevo producto" else "Editar producto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("Nombre", name) { name = it }
                Field("Categoría", category) { category = it }
                Field("Unidad (unidad, libra, paquete)", unit) { unit = it }
                if (user.role == "DUENO") MoneyField("Costo CUP", cost) { cost = it }
                MoneyField("Precio CUP", price) { price = it }
                Field("Stock actual", stock, number = true) { stock = it }
                Field("Avisar si baja de", minStock, number = true) { minStock = it }
                if (error.isNotBlank()) Text(error, color = Danger)
            }
        },
        confirmButton = {
            Button(onClick = {
                if (name.isBlank()) { error = "Escribe el nombre del producto."; return@Button }
                error = ""; confirmSave = true
            }) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (product != null) TextButton(onClick = { confirmRetire = true }) { Text("Retirar", color = Danger) }
                TextButton(onClick = close) { Text("Cancelar") }
            }
        }
    )
    if (confirmSave) ConfirmDialog(
        title = if (product == null) "¿Crear este producto?" else "¿Guardar estos cambios?",
        body = "${name.trim()}\nCategoría: ${category.ifBlank { "General" }} · Unidad: ${unit.ifBlank { "unidad" }}\n${if (user.role == "DUENO") "Costo: ${money(parseMoney(cost))}\n" else ""}Precio: ${money(parseMoney(price))}\nStock: ${stock.ifBlank { "0" }} · Avisar si baja de ${minStock.ifBlank { "5" }}" +
            if (product != null) "\n\nAntes: ${if (user.role == "DUENO") "costo ${money(product.costCents)}, " else ""}precio ${money(product.priceCents)}, stock ${trimNum(product.stock)}. Los cambios afectan ventas futuras; las ya guardadas conservan su precio y costo." else "",
        confirmLabel = "Sí, guardar",
        onDismiss = { confirmSave = false },
        onConfirm = {
            confirmSave = false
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
        }
    )
    if (confirmRetire && product != null) ConfirmDialog(
        title = "¿Retirar este producto?",
        body = "${product.name} dejará de aparecer para vender, con stock ${trimNum(product.stock)} ${product.unit}. Su historial de ventas se conserva. Esta acción queda a nombre de ${user.name}.",
        confirmLabel = "Sí, retirar",
        danger = true,
        onDismiss = { confirmRetire = false },
        onConfirm = {
            confirmRetire = false
            scope.launch { dao.deactivateProduct(product.id, System.currentTimeMillis(), user.id); say("Producto retirado: ${product.name}."); close() }
        }
    )
}

@Composable
private fun Expenses(shiftExpenses: List<Expense>, all: List<Expense>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var concept by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    var error by remember { mutableStateOf("") }
    var confirmExpense by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionHeader("Gastos del turno", "Lo que sale de caja en este turno")
            if (shift == null) Text("Abre un turno en Caja para registrar gastos.", color = Warn)
            Field("Concepto", concept) { concept = it }
            MoneyField("Monto", amount) { amount = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(payment == "EFECTIVO", { payment = "EFECTIVO" }, label = { Text("Efectivo") })
                FilterChip(payment == "TRANSFERENCIA", { payment = "TRANSFERENCIA" }, label = { Text("Transferencia") })
                FilterChip(currency == "CUP", { currency = "CUP" }, label = { Text("CUP") })
                FilterChip(currency == "USD", { currency = "USD" }, label = { Text("USD") })
            }
            if (error.isNotBlank()) Text(error, color = Danger)
            Button(onClick = {
                if (concept.isBlank() || parseMoney(amount) <= 0) { error = "Escribe el concepto y un monto mayor que cero."; return@Button }
                error = ""; confirmExpense = true
            }, enabled = shift != null, modifier = Modifier.fillMaxWidth()) { Text("Guardar gasto") }
            Spacer(Modifier.height(8.dp))
            Text("Este turno: ${money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents })}", fontWeight = FontWeight.Bold)
        }
        items(all.take(30)) { expense ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Row(Modifier.padding(14.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(expense.concept, fontWeight = FontWeight.SemiBold)
                        Text("${expense.employeeName} · ${fmtDate(expense.createdAt)} · ${if (expense.payment == "EFECTIVO") "Efectivo" else "Transferencia"}", color = Color.Gray, fontSize = 12.sp)
                    }
                    Text(money(expense.amountCents, expense.currency), fontWeight = FontWeight.Bold)
                }
            }
        }
        item { Spacer(Modifier.height(92.dp)) }
    }
    if (confirmExpense && shift != null) ConfirmDialog(
        title = "¿Confirmar este gasto?",
        highlight = "${money(parseMoney(amount), currency)}  ·  ${paymentLabel(payment)}",
        body = "Concepto: ${concept.trim()}\nEmpleado: ${user.name}\n\nEste gasto se descuenta del cierre del turno. Revisa el monto y el tipo de pago de arriba.",
        confirmLabel = "Sí, guardar gasto",
        onDismiss = { confirmExpense = false },
        onConfirm = {
            confirmExpense = false
            val active = shift
            if (active != null) scope.launch {
                dao.insertExpense(Expense(shiftId = active.id, employeeId = user.id, employeeName = user.name, concept = concept.trim(), payment = payment, currency = currency, amountCents = parseMoney(amount)))
                say("Gasto guardado a nombre de ${user.name}.")
                concept = ""; amount = ""
            }
        }
    )
}

private data class HistoryRequest(val title: String, val sales: List<Sale>)

@Composable
private fun SaleHistoryDialog(request: HistoryRequest, saleItems: List<SaleItem>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(request.title, fontWeight = FontWeight.Bold) },
        text = {
            if (request.sales.isEmpty()) Text("No hay ventas en este apartado todavía.")
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(request.sales.sortedByDescending { it.createdAt }) { sale ->
                    val lines = saleItems.filter { it.saleId == sale.id }
                    Card(colors = CardDefaults.cardColors(containerColor = AccentSoft), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Accent)
                                    Text("${fmtDate(sale.createdAt)} · ${sale.employeeName}", color = Color.Gray, fontSize = 12.sp)
                                }
                                Text(paymentLabel(sale.payment), fontWeight = FontWeight.Bold)
                            }
                            Spacer(Modifier.height(6.dp))
                            if (lines.isEmpty()) Text("Sin detalle de productos guardado.", color = Color.Gray, fontSize = 12.sp)
                            lines.forEach { item ->
                                Row {
                                    Text("${item.productName} × ${trimNum(item.quantity)}", Modifier.weight(1f))
                                    Text("${money(item.priceCents, sale.currency)} c/u = ${money(Math.round(item.priceCents * item.quantity), sale.currency)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("Cerrar") } }
    )
}

@Composable
private fun CashTile(title: String, amount: String, summary: String, modifier: Modifier = Modifier, onHistory: () -> Unit) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(amount, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            Text(summary, color = Color.Gray, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onHistory, Modifier.fillMaxWidth()) { Text("Ver historial de ventas") }
        }
    }
}

@Composable
private fun Cash(shift: Shift?, shifts: List<Shift>, allSales: List<Sale>, allExpenses: List<Expense>, saleItems: List<SaleItem>, user: Employee, dao: CuadreDao, say: (String) -> Unit, onClosed: () -> Unit, share: (String) -> Unit) {
    var openingCup by remember { mutableStateOf("") }
    var openingUsd by remember { mutableStateOf("") }
    var countedCup by remember { mutableStateOf("") }
    var countedUsd by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var confirmOpen by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var confirmShare by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<HistoryRequest?>(null) }
    val scope = rememberCoroutineScope()
    val sales = allSales.filter { it.shiftId == shift?.id }
    val expenses = allExpenses.filter { it.shiftId == shift?.id }
    val isOwner = user.role == "DUENO"
    val visibleShifts = if (isOwner) shifts else shifts.filter { it.employeeId == user.id }

    fun expected(currency: String, opening: Long): Long =
        opening + sales.filter { it.currency == currency && it.payment == "EFECTIVO" }.sumOf { it.totalCents } -
            expenses.filter { it.currency == currency && it.payment == "EFECTIVO" }.sumOf { it.amountCents }
    fun transfers(currency: String): Long =
        sales.filter { it.currency == currency && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents } -
            expenses.filter { it.currency == currency && it.payment == "TRANSFERENCIA" }.sumOf { it.amountCents }
    fun tileSummary(currency: String, payment: String): String {
        val group = sales.filter { it.currency == currency && it.payment == payment }
        val expenseTotal = expenses.filter { it.currency == currency && it.payment == payment }.sumOf { it.amountCents }
        return "${group.size} venta(s) · ${money(group.sumOf { it.totalCents }, currency)}" +
            if (expenseTotal > 0) " · gastos ${money(expenseTotal, currency)}" else ""
    }
    fun openHistory(shiftId: Long, currency: String? = null, payment: String? = null) {
        val group = allSales.filter { it.shiftId == shiftId && (currency == null || it.currency == currency) && (payment == null || it.payment == payment) }
        val label = when {
            currency != null && payment != null -> "${paymentLabel(payment)} $currency"
            currency != null -> "Ventas $currency"
            else -> "Todas las ventas del turno"
        }
        history = HistoryRequest("Historial · $label", group)
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (shift == null) {
            item {
                SectionHeader("Abrir turno", "Empleado: ${user.name}. El fondo es el efectivo con que empieza la caja.")
                MoneyField("Fondo inicial CUP", openingCup) { openingCup = it }
                MoneyField("Fondo inicial USD", openingUsd) { openingUsd = it }
                Button(onClick = { confirmOpen = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("Abrir mi turno") }
            }
        } else {
            val expCup = expected("CUP", shift.openingCupCents)
            val expUsd = expected("USD", shift.openingUsdCents)
            val diffCup = parseMoney(countedCup) - expCup
            val diffUsd = parseMoney(countedUsd) - expUsd
            item {
                SectionHeader("Cerrar turno de ${shift.employeeName}", "Abierto ${fmtDate(shift.openedAt)} · fondo ${money(shift.openingCupCents)} / ${money(shift.openingUsdCents, "USD")}")
                Text("Cada apartado trae su resumen y su historial: ventas agrupadas por venta, con fecha, hora, productos, cantidad y precio.", color = Color.Gray, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CashTile("Efectivo esperado CUP", money(expCup), tileSummary("CUP", "EFECTIVO"), Modifier.weight(1f)) { openHistory(shift.id, "CUP", "EFECTIVO") }
                    CashTile("Transferencias CUP", money(transfers("CUP")), tileSummary("CUP", "TRANSFERENCIA"), Modifier.weight(1f)) { openHistory(shift.id, "CUP", "TRANSFERENCIA") }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CashTile("Efectivo esperado USD", money(expUsd, "USD"), tileSummary("USD", "EFECTIVO"), Modifier.weight(1f)) { openHistory(shift.id, "USD", "EFECTIVO") }
                    CashTile("Transferencias USD", money(transfers("USD"), "USD"), tileSummary("USD", "TRANSFERENCIA"), Modifier.weight(1f)) { openHistory(shift.id, "USD", "TRANSFERENCIA") }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = { openHistory(shift.id) }, Modifier.fillMaxWidth()) { Text("Ver todas las ventas de este turno (${sales.size})") }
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
                Button(onClick = { confirmClose = true }, Modifier.fillMaxWidth().height(52.dp)) { Text("Cerrar turno y salir") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { confirmShare = true }, Modifier.fillMaxWidth()) { Text("Compartir resumen por WhatsApp") }
                Text("Al cerrar el turno tu sesión se cierra sola y vuelve la pantalla del PIN. Así el siguiente dependiente no puede abrir turno con tus credenciales.", color = Color.Gray, fontSize = 12.sp)
                if (confirmClose) ConfirmDialog(
                    title = "¿Cerrar el turno?",
                    body = "Empleado del turno: ${shift.employeeName}\nCierra: ${user.name}\n\nCUP esperado: ${money(expCup)} · contado: ${money(parseMoney(countedCup))} · diferencia: ${money(diffCup)}\nUSD esperado: ${money(expUsd, "USD")} · contado: ${money(parseMoney(countedUsd), "USD")} · diferencia: ${money(diffUsd, "USD")}\nTransferencias CUP: ${money(transfers("CUP"))} · USD: ${money(transfers("USD"), "USD")}" +
                        (if (note.isNotBlank()) "\nNota: ${note.trim()}" else "") +
                        "\n\nAl confirmar: el turno queda en el historial, ya no se vende ni se gasta en él y tu sesión se cierra automáticamente. El siguiente empleado tendrá que entrar con su propio PIN.",
                    confirmLabel = "Sí, cerrar y salir",
                    danger = diffCup != 0L || diffUsd != 0L,
                    onDismiss = { confirmClose = false },
                    onConfirm = {
                        confirmClose = false
                        scope.launch {
                            val closed = shift.copy(
                                closedAt = System.currentTimeMillis(), countedCupCents = parseMoney(countedCup), countedUsdCents = parseMoney(countedUsd),
                                expectedCupCents = expCup, expectedUsdCents = expUsd, transferCupCents = transfers("CUP"), transferUsdCents = transfers("USD"),
                                note = note.trim(), closedBy = user.id
                            )
                            dao.updateShift(closed)
                            say("Turno cerrado. Diferencia CUP: ${money(diffCup)}.")
                            onClosed()
                        }
                    }
                )
                if (confirmShare) ConfirmDialog(
                    title = "¿Compartir el resumen?",
                    body = "Se abrirá WhatsApp u otra app para enviar el cierre de ${shift.employeeName}: ventas, esperado, contado, diferencia y transferencias. Revisa que los montos contados sean los correctos antes de enviarlo.",
                    confirmLabel = "Sí, compartir",
                    onDismiss = { confirmShare = false },
                    onConfirm = {
                        confirmShare = false
                        share(
                            "CIERRE DE TURNO — El Cuadre\nEmpleado: ${shift.employeeName}\nApertura: ${fmtDate(shift.openedAt)}\n" +
                                "Ventas CUP: ${money(sales.filter { it.currency == "CUP" }.sumOf { it.totalCents })}\n" +
                                "Efectivo esperado CUP: ${money(expCup)}\nEfectivo contado CUP: ${money(parseMoney(countedCup))}\nDiferencia CUP: ${money(diffCup)}\n" +
                                "Transferencias CUP: ${money(transfers("CUP"))}\nEfectivo esperado USD: ${money(expUsd, "USD")}\n" +
                                "Efectivo contado USD: ${money(parseMoney(countedUsd), "USD")}\nDiferencia USD: ${money(diffUsd, "USD")}\n" +
                                if (note.isNotBlank()) "Nota: $note" else ""
                        )
                    }
                )
            }
        }
        item {
            Text(if (isOwner) "Historial de turnos · todos" else "Mis turnos anteriores", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(if (isOwner) "Como dueño puedes abrir el historial de ventas de cualquier turno." else "Solo ves tus turnos. El dueño ve todos.", color = Color.Gray, fontSize = 12.sp)
        }
        if (visibleShifts.isEmpty()) item { Text("Todavía no hay turnos.", color = Color.Gray) }
        items(visibleShifts.take(50)) { itemShift ->
            val shiftSales = allSales.filter { it.shiftId == itemShift.id }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("${itemShift.employeeName} · ${fmtDate(itemShift.openedAt)}", fontWeight = FontWeight.Bold)
                    if (itemShift.closedAt == null) Text("Abierto ahora", color = Accent, fontWeight = FontWeight.Bold)
                    else {
                        val diff = (itemShift.countedCupCents ?: 0) - (itemShift.expectedCupCents ?: 0)
                        Text("Cerrado ${fmtDate(itemShift.closedAt)} · esperado ${money(itemShift.expectedCupCents ?: 0)} · contado ${money(itemShift.countedCupCents ?: 0)} · diferencia ${money(diff)}", color = if (diff == 0L) Accent else Danger, fontSize = 12.sp)
                        Text("Transferencias CUP ${money(itemShift.transferCupCents ?: 0)} · USD ${money(itemShift.transferUsdCents ?: 0, "USD")}", color = Color.Gray, fontSize = 12.sp)
                        if (itemShift.note.isNotBlank()) Text(itemShift.note, color = Color.Gray, fontSize = 12.sp)
                    }
                    Text("${shiftSales.size} venta(s) · CUP ${money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents })} · USD ${money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD")}", color = Color.Gray, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { openHistory(itemShift.id) }, Modifier.fillMaxWidth()) { Text("Ver historial de ventas") }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { openHistory(itemShift.id, "CUP", "EFECTIVO") }, Modifier.weight(1f)) { Text("Efectivo CUP") }
                        OutlinedButton(onClick = { openHistory(itemShift.id, "CUP", "TRANSFERENCIA") }, Modifier.weight(1f)) { Text("Transf. CUP") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(92.dp)) }
    }
    history?.let { SaleHistoryDialog(it, saleItems) { history = null } }
    if (confirmOpen && shift == null) ConfirmDialog(
        title = "¿Abrir tu turno?",
        body = "Empleado: ${user.name}\nFondo inicial CUP: ${money(parseMoney(openingCup))}\nFondo inicial USD: ${money(parseMoney(openingUsd), "USD")}\n\nEse fondo es el efectivo con que empieza la caja y contra él se calculará el cierre. Cuenta bien antes de confirmar.",
        confirmLabel = "Sí, abrir turno",
        onDismiss = { confirmOpen = false },
        onConfirm = {
            confirmOpen = false
            scope.launch {
                dao.insertShift(Shift(employeeId = user.id, employeeName = user.name, openingCupCents = parseMoney(openingCup), openingUsdCents = parseMoney(openingUsd)))
                say("Turno abierto para ${user.name}.")
            }
        }
    )
}

@Composable
private fun Settings(employees: List<Employee>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    // Defensa extra: aunque algo navegara hasta aquí, un dependiente no ve Ajustes.
    if (user.role != "DUENO") {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text("Ajustes solo para dueños", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Tu cuenta es de dependiente. Pide a un dueño que haga este cambio con su PIN.", color = Color.Gray)
        }
        return
    }
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("DEPENDIENTE") }
    var error by remember { mutableStateOf("") }
    var confirmCreate by remember { mutableStateOf(false) }
    var pendingRetire by remember { mutableStateOf<Employee?>(null) }
    var pendingRole by remember { mutableStateOf<Pair<Employee, String>?>(null) }
    val scope = rememberCoroutineScope()
    val owners = employees.count { it.role == "DUENO" }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            SectionHeader("Empleados", "Cada empleado entra con su PIN y todo queda guardado a su nombre. Puede haber más de un dueño; todos los dueños ven Ajustes y pueden crear otros dueños.")
        }
        items(employees) { employee ->
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(employee.name + if (employee.id == user.id) " (tú)" else "", fontWeight = FontWeight.Bold)
                            Text(if (employee.role == "DUENO") "Dueño · acceso total" else "Dependiente", color = Color.Gray, fontSize = 12.sp)
                        }
                    }
                    if (employee.id != user.id) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            if (employee.role != "DUENO") {
                                OutlinedButton(onClick = { pendingRole = employee to "DUENO" }) { Text("Hacer dueño") }
                            } else if (owners > 1) {
                                OutlinedButton(onClick = { pendingRole = employee to "DEPENDIENTE" }) { Text("Pasar a dependiente") }
                            }
                            if (!(employee.role == "DUENO" && owners <= 1)) {
                                TextButton(onClick = { pendingRetire = employee }) { Text("Retirar", color = Danger) }
                            }
                        }
                    }
                }
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            SectionHeader("Añadir empleado", "Elige el rol: un dueño tiene acceso total, incluidos Ajustes y crear otros dueños.")
            Field("Nombre", name) { name = it }
            Field("PIN de 4 a 6 números", pin, pin = true) { pin = it.filter { c -> c.isDigit() }.take(6) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(role == "DEPENDIENTE", { role = "DEPENDIENTE" }, label = { Text("Dependiente") })
                FilterChip(role == "DUENO", { role = "DUENO" }, label = { Text("Dueño") })
            }
            if (error.isNotBlank()) Text(error, color = Danger)
            Button(onClick = {
                val clean = name.trim()
                when {
                    clean.isBlank() || pin.length < 4 -> error = "Escribe el nombre y un PIN de al menos 4 números."
                    employees.any { it.name.equals(clean, ignoreCase = true) } -> error = "Ya existe un empleado con ese nombre. Usa otro para que cada PIN quede claro."
                    else -> { error = ""; confirmCreate = true }
                }
            }, Modifier.fillMaxWidth()) { Text(if (role == "DUENO") "Crear dueño" else "Crear dependiente") }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = AccentSoft), shape = AppCardShape, border = AppCardBorder, elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text("Sin internet", fontWeight = FontWeight.Bold)
                    Text("Productos, turnos, ventas, gastos y cierres viven en este teléfono. El respaldo exportable llega en el bloque de reportes; mientras tanto no borres los datos de la app.")
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (confirmCreate) ConfirmDialog(
        title = if (role == "DUENO") "¿Crear otro dueño?" else "¿Crear este dependiente?",
        body = "Nombre: ${name.trim()}\nRol: ${if (role == "DUENO") "Dueño" else "Dependiente"}\nCreado por: ${user.name}\n\n" +
            if (role == "DUENO") "Ojo: un dueño tiene acceso total al dinero, a Ajustes, a retirar empleados y a crear más dueños. Confirma solo si es de tu entera confianza y entrégale su PIN en persona."
            else "Podrá vender, gastar y cerrar turnos con su PIN, pero no verá Ajustes ni podrá crear empleados.",
        confirmLabel = if (role == "DUENO") "Sí, crear dueño" else "Sí, crear dependiente",
        danger = role == "DUENO",
        onDismiss = { confirmCreate = false },
        onConfirm = {
            confirmCreate = false
            val clean = name.trim(); val chosenRole = role
            scope.launch {
                dao.insertEmployee(Employee(name = clean, pinHash = pinHash(clean, pin), role = chosenRole))
                say(if (chosenRole == "DUENO") "Dueño creado: $clean. Ya puede entrar con su PIN y ver Ajustes." else "Dependiente creado: $clean.")
                name = ""; pin = ""; role = "DEPENDIENTE"
            }
        }
    )
    pendingRetire?.let { employee ->
        ConfirmDialog(
            title = "¿Retirar a ${employee.name}?",
            body = "Rol actual: ${if (employee.role == "DUENO") "Dueño" else "Dependiente"}.\n\nYa no podrá entrar con su PIN. Su historial de ventas, gastos y cierres se conserva a su nombre. Esta acción la hace ${user.name}.",
            confirmLabel = "Sí, retirar",
            danger = true,
            onDismiss = { pendingRetire = null },
            onConfirm = {
                pendingRetire = null
                scope.launch { dao.deactivateEmployee(employee.id); say("Empleado retirado: ${employee.name}. Su historial se conserva.") }
            }
        )
    }
    pendingRole?.let { (employee, newRole) ->
        ConfirmDialog(
            title = if (newRole == "DUENO") "¿Hacer dueño a ${employee.name}?" else "¿Pasar a dependiente a ${employee.name}?",
            body = if (newRole == "DUENO")
                "Tendrá acceso total: dinero, Ajustes, retirar empleados y crear más dueños, con su mismo PIN. Confirma solo si es de tu entera confianza."
            else
                "Perderá el acceso a Ajustes y ya no podrá crear ni retirar empleados. Seguirá entrando con su mismo PIN como dependiente.",
            confirmLabel = if (newRole == "DUENO") "Sí, hacer dueño" else "Sí, pasar a dependiente",
            danger = true,
            onDismiss = { pendingRole = null },
            onConfirm = {
                pendingRole = null
                scope.launch {
                    dao.updateEmployeeRole(employee.id, newRole)
                    say(if (newRole == "DUENO") "${employee.name} ahora es dueño." else "${employee.name} ahora es dependiente.")
                }
            }
        )
    }
}
