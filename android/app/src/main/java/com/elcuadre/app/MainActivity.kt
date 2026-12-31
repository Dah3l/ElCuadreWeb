package com.elcuadre.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

// ---------------------------------------------------------------------------
// Identidad visual "Cuadre": azul noche + mango, verde para ingresos, coral para salidas.
// ---------------------------------------------------------------------------
private val Night = Color(0xFF13293D)
private val Ink = Color(0xFF1B2430)
private val Muted = Color(0xFF6B7280)
private val Crema = Color(0xFFF5F2EB)
private val Line = Color(0xFFE5DFD3)
private val Track = Color(0xFFEDE8DD)
private val Mango = Color(0xFFFFB020)
private val MangoSoft = Color(0xFFFFF1CF)
private val MangoText = Color(0xFF8A5A00)
private val Menta = Color(0xFF0E9F7E)
private val MentaSoft = Color(0xFFDCF4EC)
private val Coral = Color(0xFFE4572E)
private val CoralSoft = Color(0xFFFDE6DD)
private val Sky = Color(0xFF2F6DB5)
private val SkySoft = Color(0xFFE2ECF8)
private val OnNightMuted = Color(0xFFB9C8D8)

private val CardShape = RoundedCornerShape(20.dp)
private val FieldShape = RoundedCornerShape(14.dp)
private val ButtonShape = RoundedCornerShape(16.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = CuadreDb.get(this).dao()
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Night, onPrimary = Color.White,
                    secondary = Mango, onSecondary = Night,
                    background = Crema, onBackground = Ink,
                    surface = Color.White, onSurface = Ink,
                    error = Coral
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = Crema) { App(dao) }
            }
        }
    }
}

private fun fmtDate(ts: Long): String = SimpleDateFormat("dd/MM HH:mm", Locale("es")).format(Date(ts))

private fun paymentLabel(payment: String): String = if (payment == "EFECTIVO") "Efectivo" else "Transferencia"

private fun trimNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

/** Tasa en texto: "120" o "120.5" (CUP por 1 USD). */
private fun rateText(rateCents: Long): String = if (rateCents <= 0) "" else trimNum(rateCents / 100.0)

// ---------------------------------------------------------------------------
// Componentes compartidos
// ---------------------------------------------------------------------------

@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    borderColor: Color = Line,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val base = modifier.fillMaxWidth()
    val m = if (onClick != null) base.clickable { onClick() } else base
    Card(
        m,
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = tint),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Ink)
        if (subtitle != null) Text(subtitle, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Pill(text: String, fg: Color, bg: Color, icon: ImageVector? = null) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

@Composable
private fun IconBubble(icon: ImageVector, tint: Color, bg: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(bg), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

@Composable
private fun Avatar(name: String, selected: Boolean) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(if (selected) Night else Track),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.trim().take(1).uppercase(),
            color = if (selected) Color.White else Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp
        )
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = ButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (danger) Coral else Mango,
            contentColor = if (danger) Color.White else Night,
            disabledContainerColor = Track,
            disabledContentColor = Muted
        )
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

@Composable
private fun SecondaryButton(
    text: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Coral else Night),
        border = BorderStroke(1.dp, if (danger) Coral.copy(alpha = 0.5f) else Line)
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/** Selector tipo segmento (efectivo/transferencia, CUP/USD, etc.). */
@Composable
private fun <T> Segmented(
    options: List<Triple<T, String, ImageVector?>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Track).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label, icon) ->
            val on = value == selected
            Row(
                Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Night else Color.Transparent)
                    .clickable { onSelect(value) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = if (on) Color.White else Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, color = if (on) Color.White else Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    pin: Boolean = false,
    number: Boolean = false,
    leading: ImageVector? = null,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        shape = FieldShape,
        leadingIcon = if (leading != null) ({ Icon(leading, null, tint = Muted) }) else null,
        visualTransformation = if (pin) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (pin || number) KeyboardType.Number else KeyboardType.Text),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Night, focusedLabelColor = Night, cursorColor = Night),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}

@Composable
private fun MoneyField(label: String, value: String, onChange: (String) -> Unit) =
    Field(label, value, number = true, leading = Icons.Filled.AttachMoney, onChange = onChange)

@Composable
private fun BannerNote(text: String, icon: ImageVector, bg: Color, fg: Color) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(bg).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = fg, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun EmptyState(icon: ImageVector, title: String, body: String) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, Muted, Track)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = Ink)
                Text(body, color = Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun BrandHeader(subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(76.dp).clip(CircleShape).background(Night), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.Storefront, null, tint = Mango, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("El Cuadre", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
        if (subtitle != null) {
            Text(subtitle, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp, start = 12.dp, end = 12.dp))
        }
    }
}

@Composable
private fun KpiTile(title: String, value: String, icon: ImageVector, tint: Color, bg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Panel(modifier, onClick = onClick) {
        IconBubble(icon, tint, bg, 36.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(2.dp))
        Text(value, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, tint: Color, bg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Panel(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, tint, bg, 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink)
        }
    }
}

@Composable
private fun QtyStepper(qty: Double, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(14.dp)).background(Track), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, "Quitar uno", tint = Night) }
        Text(trimNum(qty), Modifier.padding(horizontal = 6.dp), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, "Añadir uno", tint = Night) }
    }
}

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
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        icon = {
            IconBubble(
                if (danger) Icons.Filled.Warning else Icons.Filled.Check,
                if (danger) Coral else Menta,
                if (danger) CoralSoft else MentaSoft
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (highlight != null) {
                    Text(
                        highlight, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = Night,
                        modifier = Modifier.fillMaxWidth().background(MangoSoft, RoundedCornerShape(14.dp)).padding(14.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Text(body, color = Ink, fontSize = 14.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (danger) Coral else Night, contentColor = Color.White)
            ) { Text(confirmLabel, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Muted) } }
    )
}

/** Anulación: exige motivo escrito antes de confirmar. */
@Composable
private fun VoidDialog(title: String, body: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        icon = { IconBubble(Icons.Filled.Warning, Coral, CoralSoft) },
        title = { Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink) },
        text = {
            Column {
                Text(body, color = Ink, fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Field("Motivo (obligatorio)", reason, leading = Icons.Filled.Edit) { reason = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.isNotBlank()) onConfirm(reason.trim()) },
                enabled = reason.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color.White)
            ) { Text("Sí, anular", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Muted) } }
    )
}

// ---------------------------------------------------------------------------
// Notificaciones flotantes: toast abajo, se va solo a los 7 s o al deslizar.
// ---------------------------------------------------------------------------

private data class FlashMsg(val id: Long, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.FlashToast(text: String, onDismiss: () -> Unit) {
    val swipe = rememberSwipeToDismissBoxState()
    LaunchedEffect(swipe.currentValue) {
        if (swipe.currentValue != SwipeToDismissBoxValue.Settled) onDismiss()
    }
    LaunchedEffect(Unit) {
        delay(7_000)
        onDismiss()
    }
    SwipeToDismissBox(
        state = swipe,
        backgroundContent = {},
        modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Night,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, null, tint = Mango, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Navegación
// ---------------------------------------------------------------------------

@Composable
private fun AppTopBar(title: String, shiftText: String, shiftOpen: Boolean, onLogout: () -> Unit) {
    Surface(color = Night, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Mango), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Storefront, null, tint = Night, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (shiftOpen) Menta else Mango))
                    Spacer(Modifier.width(6.dp))
                    Text(shiftText, color = OnNightMuted, fontSize = 12.sp)
                }
            }
            IconButton(onClick = onLogout) { Icon(Icons.Filled.ExitToApp, "Cerrar sesión", tint = Color.White) }
        }
    }
}

@Composable
private fun RowScope.BarItem(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    NavigationBarItem(
        selected = selected,
        onClick = onClick,
        icon = { Icon(icon, contentDescription = label) },
        label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Night, selectedTextColor = Night, indicatorColor = Mango,
            unselectedIconColor = Muted, unselectedTextColor = Muted
        )
    )
}

@Composable
private fun AppBottomBar(tab: String, onSelect: (String) -> Unit, onMore: () -> Unit) {
    val inMore = tab == "Inventario" || tab == "Ajustes"
    NavigationBar(containerColor = Color.White, tonalElevation = 0.dp) {
        BarItem("Hoy", Icons.Filled.Dashboard, tab == "Hoy") { onSelect("Hoy") }
        BarItem("Vender", Icons.Filled.ShoppingCart, tab == "Vender") { onSelect("Vender") }
        BarItem("Caja", Icons.Filled.AccountBalanceWallet, tab == "Caja") { onSelect("Caja") }
        BarItem("Gastos", Icons.Filled.Receipt, tab == "Gastos") { onSelect("Gastos") }
        BarItem("Más", Icons.Filled.MoreHoriz, inMore) { onMore() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoreSheet(isOwner: Boolean, onPick: (String) -> Unit, onLogout: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Crema) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Más opciones", "Inventario y administración")
            Spacer(Modifier.height(4.dp))
            SheetRow("Inventario", "Productos, precios y stock", Icons.Filled.Inventory2, Sky, SkySoft) { onPick("Inventario") }
            if (isOwner) SheetRow("Ajustes", "Moneda, tasa y empleados", Icons.Filled.Settings, Night, Track) { onPick("Ajustes") }
            SheetRow("Cerrar sesión", "Sale de tu cuenta", Icons.Filled.ExitToApp, Coral, CoralSoft, onLogout)
        }
    }
}

@Composable
private fun SheetRow(title: String, subtitle: String, icon: ImageVector, tint: Color, bg: Color, onClick: () -> Unit) {
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, tint, bg, 44.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = Ink)
                Text(subtitle, color = Muted, fontSize = 12.sp)
            }
            Icon(Icons.Filled.ArrowForward, null, tint = Muted)
        }
    }
}

// ---------------------------------------------------------------------------
// App: estado global, navegación y acceso
// ---------------------------------------------------------------------------

@Composable
private fun App(dao: CuadreDao) {
    val employees by dao.employees().collectAsStateWithLifecycle(emptyList())
    val products by dao.products().collectAsStateWithLifecycle(emptyList())
    val shifts by dao.shifts().collectAsStateWithLifecycle(emptyList())
    val openShift by dao.openShift().collectAsStateWithLifecycle(null)
    val sales by dao.sales().collectAsStateWithLifecycle(emptyList())
    val expenses by dao.expenses().collectAsStateWithLifecycle(emptyList())
    val saleItems by dao.saleItems().collectAsStateWithLifecycle(emptyList())
    val stockMoves by dao.stockMoves().collectAsStateWithLifecycle(emptyList())
    val settings by dao.settings().collectAsStateWithLifecycle(emptyList())
    var user by remember { mutableStateOf<Employee?>(null) }
    var tab by remember { mutableStateOf("Hoy") }
    var flash by remember { mutableStateOf<FlashMsg?>(null) }
    var confirmLogout by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun say(text: String) { flash = FlashMsg(System.nanoTime(), text) }

    if (employees.isEmpty()) {
        CreateOwnerScreen { name, pin ->
            scope.launch {
                val id = dao.insertEmployee(Employee(name = name, pinHash = hashPin(pin), role = "DUENO"))
                user = Employee(id = id, name = name, pinHash = "", role = "DUENO")
                say("Dueño creado. Bienvenido, $name.")
            }
        }
        return
    }
    val current = user
    if (current == null) {
        LoginScreen(employees, dao) { user = it; say("Hola, ${it.name}") }
        return
    }

    val isOwner = current.role == "DUENO"
    val usd = usdEnabled(settings)
    val rate = rateCents(settings)
    // Solo cuentan en totales las ventas y gastos no anulados y con tasa válida si fueron en USD.
    val countedSales = sales.filter { it.counted() }
    val countedExpenses = expenses.filter { it.counted() }
    val countedSaleIds = countedSales.map { it.id }.toSet()
    val countedItems = saleItems.filter { it.saleId in countedSaleIds }
    val shiftSales = countedSales.filter { it.shiftId == openShift?.id }
    val shiftExpenses = countedExpenses.filter { it.shiftId == openShift?.id }

    Scaffold(
        containerColor = Crema,
        topBar = {
            AppTopBar(
                title = if (tab == "Hoy") "El Cuadre" else tab,
                shiftText = if (openShift == null) "Sin turno abierto · ${current.name}"
                            else "Turno de ${openShift!!.employeeName} desde ${fmtDate(openShift!!.openedAt)}",
                shiftOpen = openShift != null,
                onLogout = { confirmLogout = true }
            )
        },
        bottomBar = { AppBottomBar(tab = tab, onSelect = { tab = it }, onMore = { moreOpen = true }) }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        "Hoy" -> TodayScreen(openShift, shiftSales, shiftExpenses, products, countedSales, usd, isOwner) { tab = it }
                        "Vender" -> SellScreen(products, countedItems, openShift, current, dao, usd, rate, ::say)
                        "Inventario" -> InventoryScreen(products, current, dao, ::say)
                        "Gastos" -> ExpensesScreen(expenses, openShift, current, dao, usd, rate, ::say)
                        "Caja" -> CashScreen(openShift, shifts, sales, expenses, saleItems, products, stockMoves, current, dao, usd, ::say,
                            onClosed = { tab = "Hoy"; user = null }) { text ->
                            val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                            context.startActivity(Intent.createChooser(intent, "Compartir cierre"))
                        }
                        "Ajustes" -> if (isOwner) SettingsScreen(employees, settings, current, dao, ::say)
                                     else TodayScreen(openShift, shiftSales, shiftExpenses, products, countedSales, usd, false) { tab = it }
                        else -> TodayScreen(openShift, shiftSales, shiftExpenses, products, countedSales, usd, isOwner) { tab = it }
                    }
                }
            }
            // Toast flotante encima del contenido, justo sobre la barra inferior.
            flash?.let { f ->
                key(f.id) {
                    FlashToast(f.text) { if (flash?.id == f.id) flash = null }
                }
            }
        }
    }

    if (moreOpen) MoreSheet(
        isOwner = isOwner,
        onPick = { tab = it; moreOpen = false },
        onLogout = { moreOpen = false; confirmLogout = true },
        onDismiss = { moreOpen = false }
    )

    if (confirmLogout) ConfirmDialog(
        title = "¿Salir de tu sesión?",
        body = "Vas a salir como ${current.name}." + if (openShift != null) " Ojo: el turno de ${openShift!!.employeeName} sigue abierto; salir no lo cierra ni mueve dinero." else " No hay turno abierto.",
        confirmLabel = "Sí, salir",
        onDismiss = { confirmLogout = false },
        onConfirm = { confirmLogout = false; tab = "Hoy"; user = null }
    )
}

@Composable
private fun CreateOwnerScreen(onCreate: (String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        BrandHeader("Crea el dueño del negocio. Todo queda guardado en este teléfono, sin internet.")
        Panel {
            Field("Tu nombre", name, leading = Icons.Filled.Person) { name = it }
            Field("PIN de 4 a 6 números", pin, pin = true, leading = Icons.Filled.Lock) { pin = it.filter { c -> c.isDigit() }.take(6) }
            if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Crear negocio", Icons.Filled.Storefront) {
                if (name.isBlank() || pin.length < 4) error = "Escribe tu nombre y un PIN de al menos 4 números."
                else { error = ""; confirm = true }
            }
        }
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
private fun LoginScreen(employees: List<Employee>, dao: CuadreDao, onLogin: (Employee) -> Unit) {
    var selected by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        BrandHeader("Elige tu nombre y escribe tu PIN. Cada venta, gasto y cierre queda a tu nombre.")
        employees.forEach { employee ->
            val isSelected = selected?.id == employee.id
            Panel(
                modifier = Modifier.padding(vertical = 4.dp),
                tint = if (isSelected) MangoSoft else Color.White,
                borderColor = if (isSelected) Night else Line,
                onClick = { selected = employee; pin = ""; error = "" }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(employee.name, isSelected)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(employee.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = Ink)
                        Text(if (employee.role == "DUENO") "Dueño" else "Dependiente", color = Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Panel {
            Field("PIN", pin, pin = true, leading = Icons.Filled.Lock) { pin = it.filter { c -> c.isDigit() }.take(6) }
            if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Entrar", Icons.Filled.ArrowForward) {
                val employee = selected
                if (employee != null && verifyPin(employee, pin)) {
                    // Cuentas con PIN del formato anterior: se migran al nuevo formato al entrar.
                    if (needsPinUpgrade(employee)) scope.launch { dao.updatePinHash(employee.id, hashPin(pin)) }
                    onLogin(employee)
                } else error = "PIN incorrecto."
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Hoy
// ---------------------------------------------------------------------------

private data class QuickAction(val label: String, val icon: ImageVector, val tint: Color, val bg: Color, val route: String)

private data class Kpi(val title: String, val value: String, val icon: ImageVector, val tint: Color, val bg: Color, val route: String)

@Composable
private fun KpiRow(tiles: List<Kpi>, go: (String) -> Unit) {
    // Cada fila reparte el ancho entre sus tarjetas. Si solo hay una, ocupa todo el ancho.
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        tiles.forEach { k -> KpiTile(k.title, k.value, k.icon, k.tint, k.bg, Modifier.weight(1f)) { go(k.route) } }
    }
}

@Composable
private fun TodayScreen(
    shift: Shift?,
    shiftSales: List<Sale>,
    shiftExpenses: List<Expense>,
    products: List<Product>,
    recentSales: List<Sale>,
    usd: Boolean,
    isOwner: Boolean,
    go: (String) -> Unit
) {
    val low = products.filter { it.stock <= it.minStock }
    // Ganancia en CUP: todo se convierte a CUP con la tasa guardada en cada venta y gasto.
    val profitCup = shiftSales.sumOf { it.totalCupCents - it.costCents } - shiftExpenses.sumOf { it.amountCupCents }
    val quick = listOfNotNull(
        QuickAction("Vender", Icons.Filled.ShoppingCart, MangoText, MangoSoft, "Vender"),
        QuickAction("Gastos", Icons.Filled.Receipt, Coral, CoralSoft, "Gastos"),
        QuickAction("Caja", Icons.Filled.AccountBalanceWallet, Sky, SkySoft, "Caja"),
        QuickAction("Inventario", Icons.Filled.Inventory2, Menta, MentaSoft, "Inventario"),
        if (isOwner) QuickAction("Ajustes", Icons.Filled.Settings, Night, Track, "Ajustes") else null
    )
    // Primera fila: ventas (y ganancia si es dueño). Sin ganancia, la de ventas ocupa todo el ancho.
    val topTiles = buildList {
        add(Kpi("Ventas CUP", money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents }),
            Icons.Filled.ShoppingCart, Menta, MentaSoft, "Caja"))
        if (isOwner) add(Kpi("Ganancia (CUP)", money(profitCup), Icons.Filled.TrendingUp, Menta, MentaSoft, "Caja"))
    }
    val restTiles = buildList {
        add(Kpi("Efectivo CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "EFECTIVO" }.sumOf { it.totalCents }),
            Icons.Filled.Payments, Menta, MentaSoft, "Caja"))
        add(Kpi("Transferencia CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents }),
            Icons.Filled.AccountBalanceWallet, Sky, SkySoft, "Caja"))
        if (usd) add(
            if (isOwner) Kpi("Ventas USD", money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD"),
                Icons.Filled.AttachMoney, MangoText, MangoSoft, "Caja")
            else Kpi("Efectivo USD", money(shiftSales.filter { it.currency == "USD" && it.payment == "EFECTIVO" }.sumOf { it.totalCents }, "USD"),
                Icons.Filled.AttachMoney, MangoText, MangoSoft, "Caja")
        )
        add(Kpi("Gastos CUP", money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }),
            Icons.Filled.Receipt, Coral, CoralSoft, "Gastos"))
        add(Kpi("IPV actual", money(ipvOf(products)), Icons.Filled.Inventory2, Sky, SkySoft, "Inventario"))
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (shift == null) item {
            Panel(tint = MangoSoft, borderColor = Mango) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.AccountBalanceWallet, MangoText, Color.White)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Abre tu turno", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
                        Text("Así cada venta y cada peso queda a nombre del turno.", color = Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Abrir turno", Icons.Filled.AccountBalanceWallet) { go("Caja") }
            }
        }

        item { SectionHeader("Resumen del turno") }
        item { KpiRow(topTiles, go) }
        restTiles.chunked(2).forEach { pair -> item { KpiRow(pair, go) } }

        if (low.isNotEmpty()) item {
            Panel(tint = MangoSoft, borderColor = Mango, onClick = { go("Inventario") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.Warning, MangoText, Color.White, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Stock bajo: ${low.size} producto(s)", fontWeight = FontWeight.Bold, color = MangoText)
                        Text(low.joinToString(" · ") { "${it.name} (${trimNum(it.stock)} ${it.unit})" },
                            color = Muted, fontSize = 12.sp)
                    }
                    Icon(Icons.Filled.ArrowForward, null, tint = MangoText)
                }
            }
        }

        item { SectionHeader("Accesos rápidos") }
        quick.chunked(2).forEach { pair ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { action -> QuickTile(action.label, action.icon, action.tint, action.bg, Modifier.weight(1f)) { go(action.route) } }
                    if (pair.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }

        item { SectionHeader("Últimas ventas") }
        if (recentSales.isEmpty()) item {
            EmptyState(Icons.Filled.ShoppingCart, "Todavía no hay ventas", "Cuando cobres la primera venta aparecerá aquí.")
        }
        items(recentSales.sortedByDescending { it.createdAt }.take(3)) { sale ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.ShoppingCart, Menta, MentaSoft, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold, color = Ink)
                        Text("${sale.employeeName} · ${fmtDate(sale.createdAt)}", color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Pill(paymentLabel(sale.payment), fg = Menta, bg = MentaSoft)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Vender: buscador único arriba, cuadrícula de productos en el centro y
// una barra de carrito fija abajo. El carrito se revisa en una hoja de altura fija.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SellScreen(
    products: List<Product>,
    saleItems: List<SaleItem>,
    shift: Shift?,
    user: Employee,
    dao: CuadreDao,
    usd: Boolean,
    rate: Long,
    say: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Todos") }
    var cart by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currencyChoice by remember { mutableStateOf("CUP") }
    var cartOpen by remember { mutableStateOf(false) }
    var confirmSale by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // USD solo si el negocio lo usa Y hay tasa del día; si no, todo sale en CUP.
    val canUsd = usd && rate > 0
    val currency = if (canUsd) currencyChoice else "CUP"

    val byId = products.associateBy { it.id }
    val categories = products.map { it.category }.distinct().sorted()
    val soldQty = saleItems.groupBy { it.productId }.mapValues { entry -> entry.value.sumOf { it.quantity } }

    // Un solo buscador: texto busca por nombre o categoría; un número también busca por precio exacto en CUP.
    val q = query.trim()
    val priceCup = if (q.isNotEmpty()) parseMoney(q) else 0L
    val visible = products.filter { p ->
        (category == "Todos" || category == "Más vendidos" || p.category == category) &&
            (q.isEmpty() || p.name.contains(q, true) || p.category.contains(q, true) || (priceCup > 0 && p.priceCents == priceCup))
    }.let { list ->
        if (category == "Más vendidos") list.sortedByDescending { soldQty[it.id] ?: 0.0 }
        else list.sortedBy { it.name.lowercase() }
    }

    val totalCup = cart.entries.sumOf { (id, qty) -> Math.round((byId[id]?.priceCents ?: 0L) * qty) }
    val cost = cart.entries.sumOf { (id, qty) -> Math.round((byId[id]?.costCents ?: 0L) * qty) }
    val total = chargeFor(totalCup, currency, rate)
    val cartCount = cart.values.sum()

    fun setQty(id: Long, qty: Double) {
        cart = if (qty <= 0) cart - id else cart + (id to qty)
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (shift == null) {
                BannerNote("Abre un turno en Caja para poder cobrar. Puedes ver productos mientras tanto.", Icons.Filled.Warning, MangoSoft, MangoText)
            } else if (usd && rate <= 0) {
                BannerNote("Falta la tasa del día. Pide al dueño fijarla en Ajustes para cobrar en USD.", Icons.Filled.Warning, MangoSoft, MangoText)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Buscar por nombre o precio") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
                trailingIcon = if (query.isNotBlank()) ({
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Limpiar búsqueda", tint = Muted) }
                }) else null,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Night, cursorColor = Night),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Todos", "Más vendidos").plus(categories).forEach { name ->
                    FilterChip(
                        selected = category == name,
                        onClick = { category = name },
                        label = { Text(name) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Night, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                EmptyState(
                    Icons.Filled.Search, "No encuentro ese producto",
                    if (priceCup > 0) "Ningún producto cuesta ${money(priceCup)}. Prueba con el nombre." else "Prueba con otra palabra o añádelo en Inventario."
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visible, key = { it.id }) { product ->
                    val qty = cart[product.id] ?: 0.0
                    val inCart = qty > 0
                    val low = product.stock <= product.minStock
                    Card(
                        onClick = { setQty(product.id, qty + 1) },
                        shape = CardShape,
                        colors = CardDefaults.cardColors(containerColor = if (inCart) MentaSoft else Color.White),
                        border = BorderStroke(1.dp, if (inCart) Menta else Line),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Text(product.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
                                if (inCart) Box(
                                    Modifier.size(26.dp).clip(CircleShape).background(Night),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(trimNum(qty), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                if (low) "Quedan ${trimNum(product.stock)} ${product.unit}" else product.category,
                                color = if (low) MangoText else Muted, fontSize = 12.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Pill(money(chargeFor(product.priceCents, currency, rate), currency), fg = Night, bg = MangoSoft)
                        }
                    }
                }
            }
        }

        // Barra de carrito fija abajo: siempre visible, sin tapar productos.
        Surface(
            color = Color.White,
            shadowElevation = 12.dp,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (cart.isEmpty()) "Carrito vacío" else "${trimNum(cartCount)} producto(s) en el carrito",
                        color = Muted, fontSize = 12.sp
                    )
                    Text(
                        if (cart.isEmpty()) money(0, currency) else money(total, currency),
                        fontWeight = FontWeight.Bold, fontSize = 22.sp, color = Ink
                    )
                }
                Button(
                    onClick = { cartOpen = true },
                    enabled = cart.isNotEmpty(),
                    shape = ButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = Mango, contentColor = Night, disabledContainerColor = Track, disabledContentColor = Muted),
                    modifier = Modifier.height(50.dp)
                ) {
                    Icon(Icons.Filled.ShoppingCart, null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Revisar y cobrar", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (cartOpen) {
        // Hoja de altura fija: la lista del carrito se desplaza dentro; los botones de acción quedan anclados abajo.
        ModalBottomSheet(
            onDismissRequest = { cartOpen = false },
            containerColor = Crema,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                Modifier.fillMaxWidth().height(640.dp).padding(horizontal = 16.dp).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SectionHeader("Resumen de la venta", "Ajusta cantidades y revisa antes de cobrar")

                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cart.isEmpty()) item {
                        EmptyState(Icons.Filled.ShoppingCart, "Carrito vacío", "Cierra esta hoja y toca un producto para añadirlo.")
                    }
                    items(cart.entries.toList(), key = { it.key }) { (id, qty) ->
                        val product = byId[id]
                        if (product != null) Panel {
                            Text(product.name, fontWeight = FontWeight.Bold, color = Ink, fontSize = 15.sp)
                            Text("${money(chargeFor(product.priceCents, currency, rate), currency)} c/u", color = Muted, fontSize = 12.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Subtotal ${money(chargeFor(Math.round(product.priceCents * qty), currency, rate), currency)}",
                                    color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f)
                                )
                                QtyStepper(qty, onMinus = { setQty(id, qty - 1) }, onPlus = { setQty(id, qty + 1) })
                            }
                        }
                    }
                    if (cart.isNotEmpty()) item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Segmented(
                                listOf(
                                    Triple("EFECTIVO", "Efectivo", Icons.Filled.Payments),
                                    Triple("TRANSFERENCIA", "Transferencia", Icons.Filled.AccountBalanceWallet)
                                ),
                                selected = payment,
                                onSelect = { payment = it }
                            )
                            if (canUsd) Segmented(
                                listOf(Triple("CUP", "CUP", null), Triple("USD", "USD", null)),
                                selected = currency,
                                onSelect = { currencyChoice = it }
                            )
                            if (user.role == "DUENO") Text("Ganancia bruta: ${money(totalCup - cost)} CUP", color = Muted, fontSize = 12.sp)
                        }
                    }
                }

                // Pie fijo: total y acciones siempre visibles.
                if (cart.isNotEmpty()) {
                    Panel {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Total", color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Text(money(total, currency), fontWeight = FontWeight.Bold, fontSize = 24.sp, color = Ink)
                        }
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton("Cobrar · ${paymentLabel(payment)}", Icons.Filled.Check, enabled = shift != null) { confirmSale = true }
                        if (shift == null) Text("Abre un turno en Caja para cobrar.", color = MangoText, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(8.dp))
                        SecondaryButton("Vaciar carrito", Icons.Filled.Delete, danger = true) { confirmClear = true }
                    }
                }
            }
        }
    }

    if (confirmClear) ConfirmDialog(
        title = "¿Vaciar el carrito?",
        body = "Se quitarán ${trimNum(cartCount)} producto(s) por ${money(total, currency)}. No se ha cobrado nada todavía.",
        confirmLabel = "Sí, vaciar",
        danger = true,
        onDismiss = { confirmClear = false },
        onConfirm = { confirmClear = false; cart = emptyMap(); cartOpen = false }
    )
    if (confirmSale && shift != null) {
        val lines = cart.entries.mapNotNull { (id, qty) ->
            byId[id]?.let { prod ->
                "• ${prod.name} × ${trimNum(qty)}  —  ${money(chargeFor(prod.priceCents, currency, rate), currency)} c/u  =  ${money(chargeFor(Math.round(prod.priceCents * qty), currency, rate), currency)}"
            }
        }.joinToString("\n")
        ConfirmDialog(
            title = "¿Confirmar esta venta?",
            highlight = "${money(total, currency)}  ·  ${paymentLabel(payment)}",
            body = "$lines\n\nEmpleado: ${user.name}\n\nRevisa bien: el total de arriba es lo que vas a cobrar y el método es ${paymentLabel(payment).lowercase()} en $currency." +
                (if (currency == "USD") " Tasa usada: 1 USD = ${rateText(rate)} CUP." else "") +
                " Al confirmar se descuenta el inventario y la venta queda guardada en el turno.",
            confirmLabel = "Sí, cobrar ${money(total, currency)}",
            onDismiss = { confirmSale = false },
            onConfirm = {
                confirmSale = false
                val activeShift = shift
                val saleCurrency = currency
                val saleRate = if (saleCurrency == "USD") rate else 0L
                val saleCupTotal = if (saleCurrency == "USD") usdToCupCents(total, rate) else total
                scope.launch {
                    val sale = Sale(
                        shiftId = activeShift.id, employeeId = user.id, employeeName = user.name, payment = payment,
                        currency = saleCurrency, totalCents = total, costCents = cost,
                        exchangeRateCents = saleRate, totalCupCents = saleCupTotal
                    )
                    val items = cart.entries.mapNotNull { (id, qty) ->
                        byId[id]?.let { prod ->
                            SaleItem(saleId = 0, productId = prod.id, productName = prod.name, quantity = qty, priceCents = prod.priceCents, costCents = prod.costCents)
                        }
                    }
                    try {
                        dao.recordSale(sale, items, user.name, user.id, System.currentTimeMillis())
                        cart = emptyMap(); query = ""; cartOpen = false
                        say("Venta guardada por ${money(total, saleCurrency)} en ${paymentLabel(payment).lowercase()} a nombre de ${user.name}.")
                    } catch (e: IllegalStateException) {
                        // La transacción se revierte completa: no queda venta ni stock descontado a medias.
                        say(e.message ?: "No se pudo guardar la venta. Revisa el inventario.")
                    }
                }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Inventario
// ---------------------------------------------------------------------------

@Composable
private fun InventoryScreen(products: List<Product>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var editing by remember { mutableStateOf<Product?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pendingMove by remember { mutableStateOf<Pair<Product, Double>?>(null) }
    val scope = rememberCoroutineScope()
    val filtered = products.filter { it.name.contains(query, true) || it.category.contains(query, true) }
    val existingCategories = products.map { it.category }.distinct().sorted()
    val ipv = ipvOf(products)
    val cost = costOf(products)

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { SectionHeader("Inventario", "${products.size} producto(s) activos") }
            Button(
                onClick = { editing = null; showForm = true },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Mango, contentColor = Night)
            ) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Nuevo", fontWeight = FontWeight.Bold)
            }
        }

        // IPV: inventario valorado a precio de venta, y a costo solo para el dueño.
        Panel(tint = Night, borderColor = Night) {
            Text("IPV · inventario a precio de venta", color = OnNightMuted, fontSize = 12.sp)
            Spacer(Modifier.height(2.dp))
            Text(money(ipv), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            if (user.role == "DUENO") {
                Spacer(Modifier.height(10.dp))
                Row {
                    Column(Modifier.weight(1f)) {
                        Text("Costo del inventario", color = OnNightMuted, fontSize = 12.sp)
                        Text(money(cost), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Ganancia potencial", color = OnNightMuted, fontSize = 12.sp)
                        Text(money(ipv - cost), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Buscar producto o categoría") },
            singleLine = true,
            shape = FieldShape,
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Night, focusedLabelColor = Night, cursorColor = Night),
            modifier = Modifier.fillMaxWidth()
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 8.dp)) {
            if (filtered.isEmpty()) item {
                EmptyState(Icons.Filled.Inventory2, "Sin productos", "Crea el primero con el botón Nuevo o cambia la búsqueda.")
            }
            items(filtered) { product ->
                val low = product.stock <= product.minStock
                Panel(borderColor = if (low) Mango else Line) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
                            Text(product.category, color = Muted, fontSize = 12.sp)
                        }
                        IconButton(onClick = { editing = product; showForm = true }) {
                            Icon(Icons.Filled.Edit, "Editar ${product.name}", tint = Night)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill("Precio ${money(product.priceCents)}", fg = Night, bg = MangoSoft)
                        if (user.role == "DUENO") Pill("Costo ${money(product.costCents)}", fg = Muted, bg = Track)
                    }
                    Spacer(Modifier.height(8.dp))
                    if (low) Pill("Stock bajo · ${trimNum(product.stock)} ${product.unit}", fg = MangoText, bg = MangoSoft, icon = Icons.Filled.Warning)
                    else Pill("Stock ${trimNum(product.stock)} ${product.unit}", fg = Menta, bg = MentaSoft, icon = Icons.Filled.Check)
                    Spacer(Modifier.height(4.dp))
                    Text("IPV de este producto: ${money(Math.round(product.stock * product.priceCents))}", color = Muted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("+1 entrada", Icons.Filled.Add, Modifier.weight(1f)) { pendingMove = product to 1.0 }
                        SecondaryButton("−1 ajuste", Icons.Filled.Remove, Modifier.weight(1f), danger = true) { pendingMove = product to -1.0 }
                    }
                }
            }
        }
    }

    if (showForm) ProductDialog(editing, user, dao, existingCategories, { showForm = false }, say)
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
                    dao.applyStockMoves(listOf(StockMove(productId = product.id, productName = product.name, employeeId = user.id, employeeName = user.name,
                        delta = delta, reason = if (delta > 0) "Entrada rápida" else "Ajuste -1")), System.currentTimeMillis(), user.id)
                    say(if (delta > 0) "Entrada registrada en ${product.name}." else "Ajuste registrado en ${product.name}.")
                }
            }
        )
    }
}

@Composable
private fun ProductDialog(
    product: Product?,
    user: Employee,
    dao: CuadreDao,
    existingCategories: List<String>,
    close: () -> Unit,
    say: (String) -> Unit
) {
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

    val costCup = parseMoney(cost)
    val priceCup = parseMoney(price)
    val belowCost = user.role == "DUENO" && priceCup > 0 && costCup > 0 && priceCup < costCup

    AlertDialog(
        onDismissRequest = close,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        icon = { IconBubble(if (product == null) Icons.Filled.Add else Icons.Filled.Edit, Night, Track) },
        title = { Text(if (product == null) "Nuevo producto" else "Editar producto", fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("Nombre", name, leading = Icons.Filled.Inventory2) { name = it }
                Field("Categoría", category, leading = Icons.Filled.Category) { category = it }
                Field("Unidad (unidad, libra, paquete)", unit) { unit = it }
                if (user.role == "DUENO") MoneyField("Costo CUP", cost) { cost = it }
                MoneyField("Precio CUP", price) { price = it }
                if (belowCost) Text("Ojo: el precio es menor que el costo.", color = Coral, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Field("Stock actual", stock, number = true) { stock = it }
                Field("Avisar si baja de", minStock, number = true) { minStock = it }
                if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val stockValue = stock.toDoubleOrNull()
                    when {
                        name.isBlank() -> error = "Escribe el nombre del producto."
                        stockValue == null || stockValue < 0 -> error = "El stock debe ser un número igual o mayor que cero."
                        unit.trim().ifBlank { "unidad" }.equals("unidad", true) && stockValue % 1.0 != 0.0 ->
                            error = "Un producto por unidad no puede tener stock con decimales."
                        else -> { error = ""; confirmSave = true }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Night, contentColor = Color.White)
            ) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (product != null) TextButton(onClick = { confirmRetire = true }) { Text("Retirar", color = Coral) }
                TextButton(onClick = close) { Text("Cancelar", color = Muted) }
            }
        }
    )
    if (confirmSave) ConfirmDialog(
        title = if (product == null) "¿Crear este producto?" else "¿Guardar estos cambios?",
        body = "${name.trim()}\nCategoría: ${category.trim().ifBlank { "General" }} · Unidad: ${unit.ifBlank { "unidad" }}\n${if (user.role == "DUENO") "Costo: ${money(costCup)}\n" else ""}Precio: ${money(priceCup)}\nStock: ${stock.ifBlank { "0" }} · Avisar si baja de ${minStock.ifBlank { "5" }}" +
            (if (belowCost) "\n\n⚠ El precio es menor que el costo: vas a vender con pérdida." else "") +
            if (product != null) "\n\nAntes: ${if (user.role == "DUENO") "costo ${money(product.costCents)}, " else ""}precio ${money(product.priceCents)}, stock ${trimNum(product.stock)}. Los cambios afectan ventas futuras; las ya guardadas conservan su precio y costo." else "",
        confirmLabel = "Sí, guardar",
        onDismiss = { confirmSave = false },
        onConfirm = {
            confirmSave = false
            scope.launch {
                // Categoría con la misma escritura que ya existe ("comida" → "Comida") para no duplicar.
                val typed = category.trim().ifBlank { "General" }
                val canonical = existingCategories.firstOrNull { it.equals(typed, ignoreCase = true) } ?: typed
                val newStock = stock.toDoubleOrNull() ?: 0.0
                val value = Product(
                    id = product?.id ?: 0, name = name.trim(), category = canonical, unit = unit.trim().ifBlank { "unidad" },
                    costCents = costCup, priceCents = priceCup, stock = newStock,
                    minStock = minStock.toDoubleOrNull() ?: 5.0, updatedAt = System.currentTimeMillis(), updatedBy = user.id
                )
                if (product == null) {
                    dao.insertProduct(value)
                } else {
                    dao.updateProduct(value)
                    // Un cambio de stock desde la ficha también queda registrado.
                    if (newStock != product.stock) dao.insertStockMove(StockMove(
                        productId = product.id, productName = product.name, employeeId = user.id, employeeName = user.name,
                        delta = newStock - product.stock, reason = "Corrección desde la ficha"
                    ))
                }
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

// ---------------------------------------------------------------------------
// Gastos
// ---------------------------------------------------------------------------

@Composable
private fun ExpensesScreen(
    all: List<Expense>,
    shift: Shift?,
    user: Employee,
    dao: CuadreDao,
    usd: Boolean,
    rate: Long,
    say: (String) -> Unit
) {
    var concept by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("General") }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currencyChoice by remember { mutableStateOf("CUP") }
    var error by remember { mutableStateOf("") }
    var confirmExpense by remember { mutableStateOf(false) }
    var voidTarget by remember { mutableStateOf<Expense?>(null) }
    val scope = rememberCoroutineScope()
    val canUsd = usd && rate > 0
    val currency = if (canUsd) currencyChoice else "CUP"
    val shiftExpenses = all.filter { it.counted() && it.shiftId == shift?.id }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            SectionHeader("Registrar gasto", if (shift == null) "Abre un turno en Caja para registrar gastos." else "Se descuenta del cierre del turno")
        }
        item {
            Panel {
                Field("Concepto", concept, leading = Icons.Filled.Receipt) { concept = it }
                MoneyField(if (currency == "USD") "Monto en USD" else "Monto en CUP", amount) { amount = it }
                Spacer(Modifier.height(8.dp))
                Text("Categoría", color = Muted, fontSize = 12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    EXPENSE_CATEGORIES.forEach { name ->
                        FilterChip(
                            selected = category == name,
                            onClick = { category = name },
                            label = { Text(name) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Night, selectedLabelColor = Color.White)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Segmented(
                    listOf(
                        Triple("EFECTIVO", "Efectivo", Icons.Filled.Payments),
                        Triple("TRANSFERENCIA", "Transferencia", Icons.Filled.AccountBalanceWallet)
                    ),
                    selected = payment,
                    onSelect = { payment = it }
                )
                if (canUsd) {
                    Spacer(Modifier.height(8.dp))
                    Segmented(
                        listOf(Triple("CUP", "CUP", null), Triple("USD", "USD", null)),
                        selected = currency,
                        onSelect = { currencyChoice = it }
                    )
                }
                if (usd && rate <= 0) Text("Falta la tasa del día: solo puedes registrar gastos en CUP.", color = MangoText, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Guardar gasto", Icons.Filled.Check, enabled = shift != null) {
                    if (concept.isBlank() || parseMoney(amount) <= 0) error = "Escribe el concepto y un monto mayor que cero."
                    else { error = ""; confirmExpense = true }
                }
            }
        }
        item {
            Panel(tint = CoralSoft, borderColor = CoralSoft) {
                Text("Gastos de este turno (CUP)", color = Coral, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(money(shiftExpenses.sumOf { it.amountCupCents }), color = Coral, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            }
        }
        item { SectionHeader("Últimos gastos", if (user.role == "DUENO") "Como dueño puedes anular un gasto del turno abierto." else null) }
        if (all.isEmpty()) item {
            EmptyState(Icons.Filled.Receipt, "Sin gastos todavía", "Los gastos que registres aparecerán aquí.")
        }
        items(all.sortedByDescending { it.createdAt }.take(30)) { expense ->
            val canVoid = user.role == "DUENO" && expense.counted() && shift != null && expense.shiftId == shift.id
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.Receipt, if (expense.voided) Muted else Coral, if (expense.voided) Track else CoralSoft, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(expense.concept, fontWeight = FontWeight.SemiBold, color = if (expense.voided) Muted else Ink)
                        Text(
                            "${expense.employeeName} · ${fmtDate(expense.createdAt)} · ${paymentLabel(expense.payment)} · ${expense.category}",
                            color = Muted, fontSize = 12.sp
                        )
                        if (expense.voided) Text("Anulado: ${expense.voidReason}", color = Coral, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        money(expense.amountCents, expense.currency), fontWeight = FontWeight.Bold,
                        color = if (expense.voided) Muted else Coral
                    )
                }
                if (canVoid) {
                    Spacer(Modifier.height(8.dp))
                    SecondaryButton("Anular gasto", Icons.Filled.Delete, danger = true) { voidTarget = expense }
                }
            }
        }
    }

    if (confirmExpense && shift != null) {
        val amountCents = parseMoney(amount)
        ConfirmDialog(
            title = "¿Confirmar este gasto?",
            highlight = "${money(amountCents, currency)}  ·  ${paymentLabel(payment)}",
            body = "Concepto: ${concept.trim()}\nCategoría: $category\nEmpleado: ${user.name}" +
                (if (currency == "USD") "\nEquivale a ${money(usdToCupCents(amountCents, rate))} con la tasa de 1 USD = ${rateText(rate)} CUP." else "") +
                "\n\nEste gasto se descuenta del cierre del turno. Revisa el monto y el tipo de pago de arriba.",
            confirmLabel = "Sí, guardar gasto",
            onDismiss = { confirmExpense = false },
            onConfirm = {
                confirmExpense = false
                val active = shift
                scope.launch {
                    val expenseRate = if (currency == "USD") rate else 0L
                    val cupEquivalent = if (currency == "USD") usdToCupCents(amountCents, rate) else amountCents
                    dao.insertExpense(Expense(
                        shiftId = active.id, employeeId = user.id, employeeName = user.name, concept = concept.trim(),
                        category = category, payment = payment, currency = currency, amountCents = amountCents,
                        exchangeRateCents = expenseRate, amountCupCents = cupEquivalent
                    ))
                    say("Gasto guardado a nombre de ${user.name}.")
                    concept = ""; amount = ""
                }
            }
        )
    }

    voidTarget?.let { expense ->
        VoidDialog(
            title = "¿Anular este gasto?",
            body = "${expense.concept} por ${money(expense.amountCents, expense.currency)}. Sale del cierre del turno, pero queda en el historial con el motivo.",
            onDismiss = { voidTarget = null },
            onConfirm = { reason ->
                voidTarget = null
                scope.launch { dao.markExpenseVoided(expense.id, reason); say("Gasto anulado: ${expense.concept}.") }
            }
        )
    }
}

// ---------------------------------------------------------------------------
// Caja: apertura, IPV del turno, conteo, cierre, historial y anulaciones
// ---------------------------------------------------------------------------

private data class HistoryRequest(val title: String, val sales: List<Sale>)

@Composable
private fun SaleHistoryDialog(
    request: HistoryRequest,
    saleItems: List<SaleItem>,
    canVoid: (Sale) -> Boolean,
    onVoid: (Sale) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        title = { Text(request.title, fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            if (request.sales.isEmpty()) Text("No hay ventas en este apartado todavía.", color = Muted)
            else LazyColumn(Modifier.fillMaxWidth().heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(request.sales.sortedByDescending { it.createdAt }) { sale ->
                    val lines = saleItems.filter { it.saleId == sale.id }
                    Panel(tint = Crema) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold, fontSize = 18.sp,
                                    color = if (sale.voided) Muted else Ink)
                                Text("${fmtDate(sale.createdAt)} · ${sale.employeeName}", color = Muted, fontSize = 12.sp)
                            }
                            Spacer(Modifier.width(8.dp))
                            when {
                                sale.voided -> Pill("Anulada", fg = Coral, bg = CoralSoft)
                                sale.currency == "USD" && sale.exchangeRateCents == 0L -> Pill("Sin tasa · no cuenta", fg = Muted, bg = Track)
                                else -> Pill(paymentLabel(sale.payment), fg = if (sale.payment == "EFECTIVO") Menta else Sky, bg = if (sale.payment == "EFECTIVO") MentaSoft else SkySoft)
                            }
                        }
                        if (sale.currency == "USD" && sale.exchangeRateCents > 0) {
                            Text("Tasa: 1 USD = ${rateText(sale.exchangeRateCents)} CUP", color = Muted, fontSize = 12.sp)
                        }
                        if (sale.voided) Text("Motivo: ${sale.voidReason} · por ${sale.voidedBy}", color = Coral, fontSize = 12.sp)
                        Spacer(Modifier.height(8.dp))
                        if (lines.isEmpty()) Text("Sin detalle de productos guardado.", color = Muted, fontSize = 12.sp)
                        lines.forEach { item ->
                            Column(Modifier.padding(vertical = 3.dp)) {
                                Text("${item.productName} × ${trimNum(item.quantity)}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${money(chargeFor(item.priceCents, sale.currency, sale.exchangeRateCents), sale.currency)} c/u · total " +
                                        money(chargeFor(Math.round(item.priceCents * item.quantity), sale.currency, sale.exchangeRateCents), sale.currency),
                                    color = Muted, fontSize = 12.sp
                                )
                            }
                        }
                        if (!sale.voided && canVoid(sale)) {
                            Spacer(Modifier.height(8.dp))
                            SecondaryButton("Anular venta", Icons.Filled.Delete, danger = true) { onVoid(sale) }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Night, contentColor = Color.White)
            ) { Text("Cerrar", fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun CashTile(title: String, amount: String, summary: String, icon: ImageVector, tint: Color, bg: Color, modifier: Modifier = Modifier, onHistory: () -> Unit) {
    Panel(modifier) {
        IconBubble(icon, tint, bg, 34.dp)
        Spacer(Modifier.height(8.dp))
        Text(title, color = Muted, fontSize = 12.sp)
        Text(amount, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Ink)
        Text(summary, color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Ver historial", Icons.Filled.List, onClick = onHistory)
    }
}

@Composable
private fun IpvLine(label: String, value: String, strong: Boolean = false, valueColor: Color = Ink) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = if (strong) Ink else Muted, fontWeight = if (strong) FontWeight.Bold else FontWeight.Normal, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = valueColor, fontWeight = if (strong) FontWeight.Bold else FontWeight.SemiBold, fontSize = 14.sp)
    }
}

/** Tabla del IPV del turno: inicial + entradas − ventas = teórico; contado y diferencia. */
@Composable
private fun IpvPanel(opening: Long, entries: Long, sales: Long, counted: Long?) {
    val theoretical = opening + entries - sales
    Panel {
        Text("IPV del turno · a precio de venta", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
        Text("Inicial + entradas − ventas = lo que debería haber", color = Muted, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        IpvLine("IPV inicial", money(opening))
        IpvLine("+ Entradas de stock", money(entries))
        IpvLine("− Ventas del turno", money(sales))
        HorizontalDivider(Modifier.padding(vertical = 8.dp), color = Line)
        IpvLine("= IPV teórico", money(theoretical), strong = true)
        Spacer(Modifier.height(6.dp))
        if (counted == null) {
            Text("Cuenta el inventario antes de cerrar: ahí se compara con lo que realmente hay.", color = MangoText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        } else {
            IpvLine("IPV contado", money(counted), strong = true)
            val diff = counted - theoretical
            val (text, fg, bg) = when {
                diff == 0L -> Triple("Cuadra exacto", Menta, MentaSoft)
                diff < 0 -> Triple("Faltante de ${money(-diff)}", Coral, CoralSoft)
                else -> Triple("Sobrante de ${money(diff)}", Sky, SkySoft)
            }
            Spacer(Modifier.height(6.dp))
            Pill(text, fg = fg, bg = bg, icon = if (diff < 0) Icons.Filled.Warning else Icons.Filled.Check)
        }
    }
}

/** Conteo físico: el sistema propone el stock actual; el empleado corrige lo que hay en realidad. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CountSheet(
    products: List<Product>,
    previous: Map<Long, Double>?,
    onSave: (Map<Long, Double>) -> Unit,
    onDismiss: () -> Unit
) {
    val texts = remember(products) {
        mutableStateMapOf(*products.map { p ->
            p.id to (previous?.get(p.id)?.let { trimNum(it) } ?: trimNum(p.stock))
        }.toTypedArray())
    }
    val parsed = products.associate { p -> p.id to (texts[p.id]?.replace(',', '.')?.toDoubleOrNull() ?: p.stock) }
    val badUnit = products.firstOrNull { p -> p.unit.equals("unidad", true) && parsed[p.id]?.let { it < 0 || it % 1.0 != 0.0 } == true }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Crema,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.fillMaxWidth().height(640.dp).padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader("Conteo de inventario", "Cuenta lo que hay de verdad. Lo que no coincida queda registrado en el cierre.")
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(products, key = { it.id }) { p ->
                    Panel {
                        Text(p.name, fontWeight = FontWeight.Bold, color = Ink)
                        Text("Sistema: ${trimNum(p.stock)} ${p.unit}", color = Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = texts[p.id] ?: "",
                            onValueChange = { v -> texts[p.id] = v.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                            label = { Text("Lo que hay") },
                            singleLine = true,
                            shape = FieldShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Night, focusedLabelColor = Night, cursorColor = Night),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
            if (badUnit != null) Text("${badUnit.name} se cuenta por unidad: escribe un número entero.", color = Coral, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            PrimaryButton("Guardar conteo", Icons.Filled.Check, enabled = badUnit == null) { onSave(parsed) }
        }
    }
}

@Composable
private fun CashScreen(
    shift: Shift?,
    shifts: List<Shift>,
    allSales: List<Sale>,
    allExpenses: List<Expense>,
    saleItems: List<SaleItem>,
    products: List<Product>,
    stockMoves: List<StockMove>,
    user: Employee,
    dao: CuadreDao,
    usd: Boolean,
    say: (String) -> Unit,
    onClosed: () -> Unit,
    share: (String) -> Unit
) {
    var openingCup by remember { mutableStateOf("") }
    var openingUsd by remember { mutableStateOf("") }
    var countedCup by remember { mutableStateOf("") }
    var countedUsd by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var counts by remember { mutableStateOf<Map<Long, Double>?>(null) }
    var countOpen by remember { mutableStateOf(false) }
    var confirmOpen by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var confirmShare by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf<HistoryRequest?>(null) }
    var voidTarget by remember { mutableStateOf<Sale?>(null) }
    val scope = rememberCoroutineScope()
    // Totales solo con ventas y gastos no anulados del turno abierto.
    val sales = allSales.filter { it.shiftId == shift?.id && it.counted() }
    val expenses = allExpenses.filter { it.shiftId == shift?.id && it.counted() }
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

    val expCup = expected("CUP", shift?.openingCupCents ?: 0L)
    val expUsd = expected("USD", shift?.openingUsdCents ?: 0L)
    val diffCup = parseMoney(countedCup) - expCup
    val diffUsd = parseMoney(countedUsd) - expUsd

    // IPV del turno abierto: entradas de stock (a precio de venta) y ventas del turno.
    val priceById = products.associate { it.id to it.priceCents }
    val shiftSaleIds = sales.map { it.id }.toSet()
    val ipvEntries = if (shift == null) 0L else stockMoves
        .filter { it.createdAt >= shift.openedAt && it.delta > 0 && it.reason != "Conteo de cierre" }
        .sumOf { Math.round(it.delta * (priceById[it.productId] ?: 0L)) }
    val ipvSales = saleItems.filter { it.saleId in shiftSaleIds }.sumOf { Math.round(it.priceCents * it.quantity) }
    val ipvCounted = counts?.let { c -> products.sumOf { p -> Math.round((c[p.id] ?: p.stock) * p.priceCents) } }

    // El cierre exige contar el efectivo de cada moneda que se usa y el inventario.
    val countsReady = countedCup.isNotBlank() && (!usd || countedUsd.isNotBlank()) && counts != null

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (shift == null) {
            item { SectionHeader("Abrir turno", "Empleado: ${user.name}. El fondo es el efectivo con que empieza la caja.") }
            item {
                Panel {
                    MoneyField("Fondo inicial CUP", openingCup) { openingCup = it }
                    if (usd) MoneyField("Fondo inicial USD", openingUsd) { openingUsd = it }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Abrir mi turno", Icons.Filled.Check) { confirmOpen = true }
                }
            }
        } else {
            item {
                SectionHeader("Cerrar turno de ${shift.employeeName}", "Abierto ${fmtDate(shift.openedAt)} · fondo ${money(shift.openingCupCents)}" + if (usd) " / ${money(shift.openingUsdCents, "USD")}" else "")
            }
            item {
                IpvPanel(shift.ipvOpenCents, ipvEntries, ipvSales, ipvCounted)
            }
            item {
                Text("Cada apartado trae su resumen y su historial: ventas agrupadas por venta, con fecha, hora, productos, cantidad y precio.", color = Muted, fontSize = 12.sp)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    CashTile("Efectivo esperado CUP", money(expCup), tileSummary("CUP", "EFECTIVO"), Icons.Filled.Payments, Menta, MentaSoft, Modifier.weight(1f)) { openHistory(shift.id, "CUP", "EFECTIVO") }
                    CashTile("Transferencias CUP", money(transfers("CUP")), tileSummary("CUP", "TRANSFERENCIA"), Icons.Filled.AccountBalanceWallet, Sky, SkySoft, Modifier.weight(1f)) { openHistory(shift.id, "CUP", "TRANSFERENCIA") }
                }
            }
            if (usd) item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    CashTile("Efectivo esperado USD", money(expUsd, "USD"), tileSummary("USD", "EFECTIVO"), Icons.Filled.Payments, MangoText, MangoSoft, Modifier.weight(1f)) { openHistory(shift.id, "USD", "EFECTIVO") }
                    CashTile("Transferencias USD", money(transfers("USD"), "USD"), tileSummary("USD", "TRANSFERENCIA"), Icons.Filled.AccountBalanceWallet, Sky, SkySoft, Modifier.weight(1f)) { openHistory(shift.id, "USD", "TRANSFERENCIA") }
                }
            }
            item {
                SecondaryButton("Ver todas las ventas de este turno (${sales.size})", Icons.Filled.List) { openHistory(shift.id) }
            }
            item {
                Panel {
                    Text("Conteo de inventario", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
                    Text(
                        if (counts == null) "Cuenta lo que hay en las estanterías antes de cerrar."
                        else "Inventario contado: ${products.size} producto(s).",
                        color = Muted, fontSize = 12.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    SecondaryButton(if (counts == null) "Contar inventario" else "Volver a contar", Icons.Filled.Inventory2) { countOpen = true }
                }
            }
            item {
                Panel {
                    Text("Conteo de efectivo", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
                    Spacer(Modifier.height(4.dp))
                    MoneyField("Efectivo contado CUP", countedCup) { countedCup = it }
                    if (countedCup.isNotBlank()) {
                        val ok = diffCup == 0L
                        Pill(
                            when { ok -> "CUP cuadra exacto."; diffCup > 0 -> "Sobran ${money(diffCup)}."; else -> "Faltan ${money(-diffCup)}." },
                            fg = if (ok) Menta else Coral, bg = if (ok) MentaSoft else CoralSoft
                        )
                    }
                    if (usd) {
                        Spacer(Modifier.height(8.dp))
                        MoneyField("Efectivo contado USD", countedUsd) { countedUsd = it }
                        if (countedUsd.isNotBlank()) {
                            val ok = diffUsd == 0L
                            Pill(
                                when { ok -> "USD cuadra exacto."; diffUsd > 0 -> "Sobran ${money(diffUsd, "USD")}."; else -> "Faltan ${money(-diffUsd, "USD")}." },
                                fg = if (ok) Menta else Coral, bg = if (ok) MentaSoft else CoralSoft
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Field("Nota del cierre", note, leading = Icons.Filled.Edit) { note = it }
                }
            }
            item {
                if (!countsReady) Text(
                    "Antes de cerrar: cuenta el inventario y el efectivo.",
                    color = MangoText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )
                PrimaryButton("Cerrar turno y salir", Icons.Filled.Check, enabled = countsReady, danger = diffCup != 0L || diffUsd != 0L) { confirmClose = true }
            }
            item {
                SecondaryButton("Compartir resumen por WhatsApp", Icons.Filled.Share) { confirmShare = true }
            }
            item {
                Text("Al cerrar el turno tu sesión se cierra sola y vuelve la pantalla del PIN. Así el siguiente dependiente no puede abrir turno con tus credenciales.", color = Muted, fontSize = 12.sp)
            }
        }

        item {
            SectionHeader(if (isOwner) "Historial de turnos" else "Mis turnos anteriores", if (isOwner) "Como dueño puedes abrir el historial de ventas de cualquier turno." else "Solo ves tus turnos. El dueño ve todos.")
        }
        if (visibleShifts.isEmpty()) item { EmptyState(Icons.Filled.AccountBalanceWallet, "Todavía no hay turnos", "Cuando abras y cierres turnos aparecerán aquí.") }
        items(visibleShifts.take(50)) { itemShift ->
            val shiftSalesList = allSales.filter { it.shiftId == itemShift.id && it.counted() }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${itemShift.employeeName} · ${fmtDate(itemShift.openedAt)}", fontWeight = FontWeight.Bold, color = Ink)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (itemShift.closedAt == null) Pill("Abierto ahora", fg = Menta, bg = MentaSoft)
                    else Pill("Cerrado", fg = Muted, bg = Track)
                }
                Spacer(Modifier.height(8.dp))
                if (itemShift.closedAt != null) {
                    val diff = (itemShift.countedCupCents ?: 0L) - (itemShift.expectedCupCents ?: 0L)
                    Text(
                        "Cerrado ${fmtDate(itemShift.closedAt)}",
                        color = Muted, fontSize = 12.sp
                    )
                    Text(
                        "Efectivo esperado ${money(itemShift.expectedCupCents ?: 0L)} · contado ${money(itemShift.countedCupCents ?: 0L)} · diferencia ${money(diff)}",
                        color = if (diff == 0L) Menta else Coral, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                    )
                    Text("Transferencias CUP ${money(itemShift.transferCupCents ?: 0L)} · USD ${money(itemShift.transferUsdCents ?: 0L, "USD")}", color = Muted, fontSize = 12.sp)
                    val counted = itemShift.ipvCountedCents
                    if (counted != null) {
                        val theo = itemShift.ipvTheoreticalCents ?: 0L
                        val ipvDiff = counted - theo
                        Text(
                            "IPV: inicial ${money(itemShift.ipvOpenCents)} · teórico ${money(theo)} · contado ${money(counted)} · " +
                                when { ipvDiff == 0L -> "cuadra"; ipvDiff < 0 -> "faltante ${money(-ipvDiff)}"; else -> "sobrante ${money(ipvDiff)}" },
                            color = if (ipvDiff < 0) Coral else Muted, fontSize = 12.sp
                        )
                    }
                    if (itemShift.note.isNotBlank()) Text(itemShift.note, color = Muted, fontSize = 12.sp)
                }
                Text(
                    "${shiftSalesList.size} venta(s) · CUP ${money(shiftSalesList.filter { it.currency == "CUP" }.sumOf { it.totalCents })} · USD ${money(shiftSalesList.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD")}",
                    color = Muted, fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                SecondaryButton("Ver historial de ventas", Icons.Filled.List) { openHistory(itemShift.id) }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton("Efectivo CUP", null, Modifier.weight(1f)) { openHistory(itemShift.id, "CUP", "EFECTIVO") }
                    SecondaryButton("Transf. CUP", null, Modifier.weight(1f)) { openHistory(itemShift.id, "CUP", "TRANSFERENCIA") }
                }
            }
        }
    }

    if (countOpen) CountSheet(
        products = products,
        previous = counts,
        onSave = { result -> counts = result; countOpen = false; say("Inventario contado. Ahora puedes cerrar el turno.") },
        onDismiss = { countOpen = false }
    )

    history?.let { req ->
        SaleHistoryDialog(
            request = req,
            saleItems = saleItems,
            canVoid = { sale -> isOwner && shift != null && sale.shiftId == shift.id && sale.counted() },
            onVoid = { sale -> voidTarget = sale },
            onDismiss = { history = null }
        )
    }

    voidTarget?.let { sale ->
        VoidDialog(
            title = "¿Anular esta venta?",
            body = "Venta de ${money(sale.totalCents, sale.currency)} (${paymentLabel(sale.payment)}). Se devuelve el stock de sus productos y la venta sale de los totales, pero queda en el historial con el motivo.",
            onDismiss = { voidTarget = null },
            onConfirm = { reason ->
                voidTarget = null
                history = null
                scope.launch {
                    dao.voidSale(sale.id, reason, user.name, user.id, System.currentTimeMillis())
                    say("Venta anulada: ${money(sale.totalCents, sale.currency)}. Stock devuelto.")
                }
            }
        )
    }

    if (shift != null && confirmClose) ConfirmDialog(
        title = "¿Cerrar el turno?",
        body = "Empleado del turno: ${shift.employeeName}\nCierra: ${user.name}\n\n" +
            "CUP esperado: ${money(expCup)} · contado: ${money(parseMoney(countedCup))} · diferencia: ${money(diffCup)}" +
            (if (usd) "\nUSD esperado: ${money(expUsd, "USD")} · contado: ${money(parseMoney(countedUsd), "USD")} · diferencia: ${money(diffUsd, "USD")}" else "") +
            "\nIPV teórico: ${money(shift.ipvOpenCents + ipvEntries - ipvSales)} · contado: ${money(ipvCounted ?: 0L)}" +
            "\nTransferencias CUP: ${money(transfers("CUP"))}" + (if (usd) " · USD: ${money(transfers("USD"), "USD")}" else "") +
            (if (note.isNotBlank()) "\nNota: ${note.trim()}" else "") +
            "\n\nAl confirmar: el inventario se ajusta al conteo (las diferencias quedan registradas), el turno queda en el historial y tu sesión se cierra automáticamente.",
        confirmLabel = "Sí, cerrar y salir",
        danger = diffCup != 0L || diffUsd != 0L,
        onDismiss = { confirmClose = false },
        onConfirm = {
            confirmClose = false
            scope.launch {
                val now = System.currentTimeMillis()
                // Ajustes al conteo: cada diferencia queda como movimiento de stock, con el nombre de quien cerró.
                val adjustments = products.mapNotNull { p ->
                    val target = counts?.get(p.id) ?: p.stock
                    val d = target - p.stock
                    if (abs(d) < 1e-9) null
                    else StockMove(productId = p.id, productName = p.name, employeeId = user.id, employeeName = user.name,
                        createdAt = now, delta = d, reason = "Conteo de cierre")
                }
                dao.applyStockMoves(adjustments, now, user.id)
                val closed = shift.copy(
                    closedAt = now, countedCupCents = parseMoney(countedCup), countedUsdCents = parseMoney(countedUsd),
                    expectedCupCents = expCup, expectedUsdCents = expUsd, transferCupCents = transfers("CUP"), transferUsdCents = transfers("USD"),
                    note = note.trim(), closedBy = user.id,
                    ipvEntriesCents = ipvEntries, ipvSalesCents = ipvSales,
                    ipvTheoreticalCents = shift.ipvOpenCents + ipvEntries - ipvSales,
                    ipvCountedCents = ipvCounted ?: 0L
                )
                dao.updateShift(closed)
                say("Turno cerrado. Diferencia CUP: ${money(diffCup)}.")
                onClosed()
            }
        }
    )
    if (shift != null && confirmShare) ConfirmDialog(
        title = "¿Compartir el resumen?",
        body = "Se abrirá WhatsApp u otra app para enviar el cierre de ${shift.employeeName}: ventas, esperado, contado, diferencia, IPV y transferencias. Revisa que los montos contados sean los correctos antes de enviarlo.",
        confirmLabel = "Sí, compartir",
        onDismiss = { confirmShare = false },
        onConfirm = {
            confirmShare = false
            share(
                "CIERRE DE TURNO — El Cuadre\nEmpleado: ${shift.employeeName}\nApertura: ${fmtDate(shift.openedAt)}\n" +
                    "Ventas CUP: ${money(sales.filter { it.currency == "CUP" }.sumOf { it.totalCents })}\n" +
                    "Efectivo esperado CUP: ${money(expCup)}\nEfectivo contado CUP: ${money(parseMoney(countedCup))}\nDiferencia CUP: ${money(diffCup)}\n" +
                    "Transferencias CUP: ${money(transfers("CUP"))}\n" +
                    (if (usd) "Efectivo esperado USD: ${money(expUsd, "USD")}\nEfectivo contado USD: ${money(parseMoney(countedUsd), "USD")}\nDiferencia USD: ${money(diffUsd, "USD")}\n" else "") +
                    "IPV inicial: ${money(shift.ipvOpenCents)} · teórico: ${money(shift.ipvOpenCents + ipvEntries - ipvSales)} · contado: ${money(ipvCounted ?: 0L)}\n" +
                    if (note.isNotBlank()) "Nota: $note" else ""
            )
        }
    )
    if (shift == null && confirmOpen) ConfirmDialog(
        title = "¿Abrir tu turno?",
        body = "Empleado: ${user.name}\nFondo inicial CUP: ${money(parseMoney(openingCup))}" +
            (if (usd) "\nFondo inicial USD: ${money(parseMoney(openingUsd), "USD")}" else "") +
            "\n\nEse fondo es el efectivo con que empieza la caja y contra él se calculará el cierre. Cuenta bien antes de confirmar.",
        confirmLabel = "Sí, abrir turno",
        onDismiss = { confirmOpen = false },
        onConfirm = {
            confirmOpen = false
            scope.launch {
                val opened = dao.openShiftIfNone(Shift(
                    employeeId = user.id, employeeName = user.name,
                    openingCupCents = parseMoney(openingCup), openingUsdCents = if (usd) parseMoney(openingUsd) else 0L,
                    // IPV inicial: stock actual × precio de venta, al abrir.
                    ipvOpenCents = ipvOf(products)
                ))
                say(if (opened) "Turno abierto para ${user.name}." else "Ya hay un turno abierto. Ciérralo antes de abrir otro.")
            }
        }
    )
}

// ---------------------------------------------------------------------------
// Ajustes (solo dueños): moneda, tasa y empleados
// ---------------------------------------------------------------------------

@Composable
private fun SettingsScreen(employees: List<Employee>, settings: List<AppSetting>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    // Defensa extra: aunque algo navegara hasta aquí, un dependiente no ve Ajustes.
    if (user.role != "DUENO") {
        EmptyState(Icons.Filled.Lock, "Ajustes solo para dueños", "Tu cuenta es de dependiente. Pide a un dueño que haga este cambio con su PIN.")
        return
    }
    var name by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("DEPENDIENTE") }
    var error by remember { mutableStateOf("") }
    var confirmCreate by remember { mutableStateOf(false) }
    var pendingRetire by remember { mutableStateOf<Employee?>(null) }
    var pendingRole by remember { mutableStateOf<Pair<Employee, String>?>(null) }
    val usd = usdEnabled(settings)
    val rate = rateCents(settings)
    var rateInput by remember(rate) { mutableStateOf(rateText(rate)) }
    var pendingUsdToggle by remember { mutableStateOf<Boolean?>(null) }
    var pendingRate by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val owners = employees.count { it.role == "DUENO" }
    val updatedAt = settingValue(settings, KEY_RATE_UPDATED_AT)?.toLongOrNull()
    val updatedBy = settingValue(settings, KEY_RATE_UPDATED_BY)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { SectionHeader("Moneda y tasa", "El precio de cada producto siempre es en CUP. El USD es opcional.") }
        item {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.AttachMoney, MangoText, MangoSoft, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Vendo en dólares (USD)", fontWeight = FontWeight.Bold, color = Ink)
                        Text(if (usd) "Los cobros pueden hacerse en CUP o USD." else "Solo se cobra en CUP.", color = Muted, fontSize = 12.sp)
                    }
                    Switch(checked = usd, onCheckedChange = { pendingUsdToggle = it })
                }
                if (usd) {
                    Spacer(Modifier.height(14.dp))
                    if (rate > 0) Pill("Tasa actual: 1 USD = ${rateText(rate)} CUP", fg = Menta, bg = MentaSoft, icon = Icons.Filled.Check)
                    else Pill("Sin tasa: fíjala para poder cobrar en USD", fg = MangoText, bg = MangoSoft, icon = Icons.Filled.Warning)
                    Spacer(Modifier.height(10.dp))
                    MoneyField("Tasa: CUP por 1 USD", rateInput) { rateInput = it }
                    val newRate = parseMoney(rateInput)
                    PrimaryButton("Guardar tasa", Icons.Filled.Check, enabled = newRate > 0 && newRate != rate) { pendingRate = newRate }
                    if (updatedAt != null && updatedBy != null) {
                        Spacer(Modifier.height(6.dp))
                        Text("Última actualización: ${fmtDate(updatedAt)} por $updatedBy", color = Muted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Cada venta guarda la tasa del momento: cambiar la tasa no altera las ventas ya cobradas.", color = Muted, fontSize = 12.sp)
                }
            }
        }

        item { SectionHeader("Empleados", "Cada empleado entra con su PIN y todo queda guardado a su nombre. Puede haber más de un dueño; todos los dueños ven Ajustes y pueden crear otros dueños.") }
        items(employees) { employee ->
            val isOwnerRow = employee.role == "DUENO"
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(employee.name, selected = employee.id == user.id)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(employee.name + if (employee.id == user.id) " (tú)" else "", fontWeight = FontWeight.Bold, color = Ink)
                        Spacer(Modifier.height(4.dp))
                        if (isOwnerRow) Pill("Dueño · acceso total", fg = Night, bg = MangoSoft, icon = Icons.Filled.Star)
                        else Pill("Dependiente", fg = Muted, bg = Track, icon = Icons.Filled.Person)
                    }
                }
                if (employee.id != user.id) {
                    val canPromote = !isOwnerRow
                    val canDemote = isOwnerRow && owners > 1
                    val canRetire = !(isOwnerRow && owners <= 1)
                    if (canPromote || canDemote || canRetire) {
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canPromote) SecondaryButton("Hacer dueño", Icons.Filled.Star, Modifier.weight(1f)) { pendingRole = employee to "DUENO" }
                            if (canDemote) SecondaryButton("Pasar a dependiente", Icons.Filled.Person, Modifier.weight(1f)) { pendingRole = employee to "DEPENDIENTE" }
                            if (canRetire) SecondaryButton("Retirar", Icons.Filled.Delete, Modifier.weight(1f), danger = true) { pendingRetire = employee }
                        }
                    }
                }
            }
        }
        item {
            Panel {
                SectionHeader("Añadir empleado", "Elige el rol: un dueño tiene acceso total, incluidos Ajustes y crear otros dueños.")
                Spacer(Modifier.height(8.dp))
                Field("Nombre", name, leading = Icons.Filled.Person) { name = it }
                Field("PIN de 4 a 6 números", pin, pin = true, leading = Icons.Filled.Lock) { pin = it.filter { c -> c.isDigit() }.take(6) }
                Spacer(Modifier.height(8.dp))
                Segmented(
                    listOf(
                        Triple("DEPENDIENTE", "Dependiente", Icons.Filled.Person),
                        Triple("DUENO", "Dueño", Icons.Filled.Star)
                    ),
                    selected = role,
                    onSelect = { role = it }
                )
                if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                PrimaryButton(if (role == "DUENO") "Crear dueño" else "Crear dependiente", Icons.Filled.Add) {
                    val clean = name.trim()
                    when {
                        clean.isBlank() || pin.length < 4 -> error = "Escribe el nombre y un PIN de al menos 4 números."
                        employees.any { it.name.equals(clean, ignoreCase = true) } -> error = "Ya existe un empleado con ese nombre. Usa otro para que cada PIN quede claro."
                        else -> { error = ""; confirmCreate = true }
                    }
                }
            }
        }
        item {
            Panel(tint = SkySoft, borderColor = SkySoft) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Info, null, tint = Sky, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Sin internet", fontWeight = FontWeight.Bold, color = Ink)
                        Text("Productos, turnos, ventas, gastos y cierres viven en este teléfono. Mientras tanto no borres los datos de la app.", color = Ink, fontSize = 13.sp)
                    }
                }
            }
        }
    }

    pendingUsdToggle?.let { turnOn ->
        ConfirmDialog(
            title = if (turnOn) "¿Activar cobros en USD?" else "¿Desactivar cobros en USD?",
            body = if (turnOn) "Los dependientes podrán cobrar y registrar gastos en USD. Necesitarás fijar la tasa del día."
                   else "Ya no se podrá cobrar ni gastar en USD. Las ventas y gastos en USD que ya existen se conservan en el historial.",
            confirmLabel = if (turnOn) "Sí, activar" else "Sí, desactivar",
            onDismiss = { pendingUsdToggle = null },
            onConfirm = {
                val value = turnOn
                pendingUsdToggle = null
                scope.launch {
                    dao.putSetting(AppSetting(KEY_USD_ENABLED, if (value) "1" else "0"))
                    say(if (value) "Cobros en USD activados." else "Cobros en USD desactivados.")
                }
            }
        )
    }
    pendingRate?.let { newRate ->
        ConfirmDialog(
            title = "¿Cambiar la tasa?",
            highlight = "1 USD = ${rateText(newRate)} CUP",
            body = (if (rate > 0) "Tasa anterior: 1 USD = ${rateText(rate)} CUP.\n\n" else "") +
                "Cambia el precio en USD que verán los dependientes desde ahora. Las ventas ya cobradas conservan la tasa con que se hicieron. Confirma que es la tasa del día.",
            confirmLabel = "Sí, guardar tasa",
            onDismiss = { pendingRate = null },
            onConfirm = {
                pendingRate = null
                scope.launch {
                    val now = System.currentTimeMillis()
                    dao.putSetting(AppSetting(KEY_RATE_CENTS, newRate.toString()))
                    dao.putSetting(AppSetting(KEY_RATE_UPDATED_AT, now.toString()))
                    dao.putSetting(AppSetting(KEY_RATE_UPDATED_BY, user.name))
                    say("Tasa actualizada: 1 USD = ${rateText(newRate)} CUP.")
                }
            }
        )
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
            val clean = name.trim(); val chosenRole = role; val chosenPin = pin
            scope.launch {
                dao.insertEmployee(Employee(name = clean, pinHash = hashPin(chosenPin), role = chosenRole))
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
