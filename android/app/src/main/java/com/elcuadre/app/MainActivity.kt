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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// Identidad visual "Cuadre": azul noche + mango, con verde para ingresos y coral para salidas.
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

// ---------------------------------------------------------------------------
// Componentes compartidos
// ---------------------------------------------------------------------------

/** Tarjeta base: fondo, borde suave y padding uniforme. */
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
    Column(Modifier.padding(top = 4.dp)) {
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
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun IconBubble(icon: ImageVector, tint: Color, bg: Color, size: Dp = 40.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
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
        Text(text, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        modifier = modifier.fillMaxWidth().height(46.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) Coral else Night),
        border = BorderStroke(1.dp, if (danger) Coral.copy(alpha = 0.5f) else Line)
    ) {
        if (icon != null) {
            Icon(icon, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Selector de opciones tipo segmento (efectivo/transferencia, CUP/USD, etc.). */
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
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Night else Color.Transparent)
                    .clickable { onSelect(value) },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (icon != null) {
                    Icon(icon, null, tint = if (on) Color.White else Muted, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(label, color = if (on) Color.White else Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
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

/** Aviso destacado (sin superponerse con nada: ocupa su propio espacio en la columna). */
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
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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

/** Tarjeta de indicador (ventas, gastos, etc.) con ícono propio. */
@Composable
private fun KpiTile(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Panel(modifier, onClick = onClick) {
        IconBubble(icon, tint, bg, 36.dp)
        Spacer(Modifier.height(12.dp))
        Text(title, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Botón de acceso rápido con ícono y color propio. */
@Composable
private fun QuickTile(label: String, icon: ImageVector, tint: Color, bg: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Panel(modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, tint, bg, 40.dp)
            Spacer(Modifier.width(12.dp))
            Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Control de cantidad: − cantidad + */
@Composable
private fun QtyStepper(qty: Double, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Track),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, "Quitar uno", tint = Night) }
        Text(trimNum(qty), Modifier.padding(horizontal = 6.dp), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink)
        IconButton(onClick = onPlus) { Icon(Icons.Filled.Add, "Añadir uno", tint = Night) }
    }
}

private fun trimNum(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString()
    else String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')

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
            Column {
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

// ---------------------------------------------------------------------------
// Navegación
// ---------------------------------------------------------------------------

@Composable
private fun AppTopBar(title: String, shiftText: String, shiftOpen: Boolean, onLogout: () -> Unit) {
    Surface(color = Night, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(42.dp).clip(CircleShape).background(Mango), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Storefront, null, tint = Night, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(if (shiftOpen) Menta else Mango))
                    Spacer(Modifier.width(6.dp))
                    Text(shiftText, color = OnNightMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal, maxLines = 1) },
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
            if (isOwner) SheetRow("Ajustes", "Empleados y dueños", Icons.Filled.Settings, Night, Track) { onPick("Ajustes") }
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
// App: estado global, navegación y pantallas de acceso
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
    var user by remember { mutableStateOf<Employee?>(null) }
    var tab by remember { mutableStateOf("Hoy") }
    var message by remember { mutableStateOf("") }
    var confirmLogout by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    fun say(text: String) { message = text }

    if (employees.isEmpty()) {
        CreateOwnerScreen { name, pin ->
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
        LoginScreen(employees) { user = it; say("Hola, ${it.name}") }
        return
    }

    val isOwner = current.role == "DUENO"
    val shiftSales = sales.filter { it.shiftId == openShift?.id }
    val shiftExpenses = expenses.filter { it.shiftId == openShift?.id }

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
        bottomBar = {
            AppBottomBar(tab = tab, onSelect = { tab = it }, onMore = { moreOpen = true })
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (message.isNotBlank()) {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    BannerNote(message, Icons.Filled.Check, MentaSoft, Menta)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    "Hoy" -> TodayScreen(openShift, shiftSales, shiftExpenses, products, sales, expenses, isOwner) { tab = it }
                    "Vender" -> SellScreen(products, saleItems, openShift, current, dao, ::say)
                    "Inventario" -> InventoryScreen(products, current, dao, ::say)
                    "Gastos" -> ExpensesScreen(shiftExpenses, expenses, openShift, current, dao, ::say)
                    "Caja" -> CashScreen(openShift, shifts, sales, expenses, saleItems, current, dao, ::say,
                        onClosed = { tab = "Hoy"; user = null }) { text ->
                        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
                        context.startActivity(Intent.createChooser(intent, "Compartir cierre"))
                    }
                    "Ajustes" -> if (isOwner) SettingsScreen(employees, current, dao, ::say)
                                 else TodayScreen(openShift, shiftSales, shiftExpenses, products, sales, expenses, false) { tab = it }
                    else -> TodayScreen(openShift, shiftSales, shiftExpenses, products, sales, expenses, isOwner) { tab = it }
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
private fun LoginScreen(employees: List<Employee>, onLogin: (Employee) -> Unit) {
    var selected by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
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
                if (employee != null && employee.pinHash == pinHash(employee.name, pin)) onLogin(employee)
                else error = "PIN incorrecto."
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Hoy
// ---------------------------------------------------------------------------

private data class QuickAction(val label: String, val icon: ImageVector, val tint: Color, val bg: Color, val route: String)

@Composable
private fun TodayScreen(shift: Shift?, shiftSales: List<Sale>, shiftExpenses: List<Expense>, products: List<Product>, sales: List<Sale>, expenses: List<Expense>, isOwner: Boolean, go: (String) -> Unit) {
    val low = products.filter { it.stock <= it.minStock }
    val profitCup = shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents - it.costCents } - shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }
    val quick = listOfNotNull(
        QuickAction("Vender", Icons.Filled.ShoppingCart, MangoText, MangoSoft, "Vender"),
        QuickAction("Gastos", Icons.Filled.Receipt, Coral, CoralSoft, "Gastos"),
        QuickAction("Caja", Icons.Filled.AccountBalanceWallet, Sky, SkySoft, "Caja"),
        QuickAction("Inventario", Icons.Filled.Inventory2, Menta, MentaSoft, "Inventario"),
        if (isOwner) QuickAction("Ajustes", Icons.Filled.Settings, Night, Track, "Ajustes") else null
    )
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            if (shift == null) {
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
            } else {
                Panel(tint = Night, borderColor = Night) {
                    Text("Turno de ${shift.employeeName}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Desde ${fmtDate(shift.openedAt)}", color = OnNightMuted, fontSize = 13.sp)
                }
            }
        }

        item { SectionHeader("Resumen del turno") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiTile(
                    "Ventas del turno CUP", money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents }),
                    Icons.Filled.ShoppingCart, Menta, MentaSoft, Modifier.weight(1f)
                ) { go("Caja") }
                if (isOwner) KpiTile("Ganancia CUP", money(profitCup), Icons.Filled.TrendingUp, Menta, MentaSoft, Modifier.weight(1f)) { go("Caja") }
                else KpiTile("Ventas del turno USD", money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD"), Icons.Filled.AttachMoney, MangoText, MangoSoft, Modifier.weight(1f)) { go("Caja") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiTile("Efectivo CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "EFECTIVO" }.sumOf { it.totalCents }),
                    Icons.Filled.Payments, Menta, MentaSoft, Modifier.weight(1f)) { go("Caja") }
                KpiTile("Transferencia CUP", money(shiftSales.filter { it.currency == "CUP" && it.payment == "TRANSFERENCIA" }.sumOf { it.totalCents }),
                    Icons.Filled.AccountBalanceWallet, Sky, SkySoft, Modifier.weight(1f)) { go("Caja") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                KpiTile(if (isOwner) "Ventas USD" else "Ventas en efectivo USD",
                    money(shiftSales.filter { it.currency == "USD" && (isOwner || it.payment == "EFECTIVO") }.sumOf { it.totalCents }, "USD"),
                    Icons.Filled.AttachMoney, MangoText, MangoSoft, Modifier.weight(1f)) { go("Caja") }
                KpiTile("Gastos del turno CUP", money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }),
                    Icons.Filled.Receipt, Coral, CoralSoft, Modifier.weight(1f)) { go("Gastos") }
            }
        }

        if (low.isNotEmpty()) item {
            Panel(tint = MangoSoft, borderColor = Mango, onClick = { go("Inventario") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.Warning, MangoText, Color.White, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Stock bajo: ${low.size} producto(s)", fontWeight = FontWeight.Bold, color = MangoText)
                        Text(low.take(3).joinToString(" · ") { "${it.name} (${trimNum(it.stock)} ${it.unit})" },
                            color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Filled.ArrowForward, null, tint = MangoText)
                }
            }
        }

        item { SectionHeader("Accesos rápidos") }
        quick.chunked(2).forEach { pair ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { action ->
                        QuickTile(action.label, action.icon, action.tint, action.bg, Modifier.weight(1f)) { go(action.route) }
                    }
                    if (pair.size < 2) Spacer(Modifier.weight(1f))
                }
            }
        }

        item { SectionHeader("Últimas ventas") }
        if (sales.isEmpty()) item {
            EmptyState(Icons.Filled.ShoppingCart, "Todavía no hay ventas", "Cuando cobres la primera venta aparecerá aquí.")
        }
        items(sales.take(3)) { sale ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.ShoppingCart, Menta, MentaSoft, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold, color = Ink)
                        Text("${sale.employeeName} · ${fmtDate(sale.createdAt)}", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Pill(paymentLabel(sale.payment), fg = Menta, bg = MentaSoft)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Vender
// ---------------------------------------------------------------------------

@Composable
private fun SellScreen(products: List<Product>, saleItems: List<SaleItem>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var searchByPrice by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("Todos") }
    var cart by remember { mutableStateOf<Map<Long, Double>>(emptyMap()) }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    var cartOpen by remember { mutableStateOf(false) }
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

    Column(Modifier.fillMaxSize()) {
        // Filtros y búsqueda (arriba, fijos)
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (shift == null) {
                BannerNote(
                    "Abre un turno en Caja antes de vender. Puedes mirar productos, pero no cobrar.",
                    Icons.Filled.Warning, MangoSoft, MangoText
                )
            }
            Segmented(
                listOf(
                    Triple(false, "Por nombre", Icons.Filled.Search),
                    Triple(true, "Por precio", Icons.Filled.AttachMoney)
                ),
                selected = searchByPrice,
                onSelect = { searchByPrice = it; query = "" }
            )
            OutlinedTextField(
                value = query,
                onValueChange = { value -> query = if (searchByPrice) value.filter { it.isDigit() || it == '.' || it == ',' }.take(9) else value },
                label = { Text(if (searchByPrice) "Precio exacto, ej. 250" else "Nombre o categoría") },
                placeholder = { Text(if (searchByPrice) "Escribe el precio" else "Ej. pan, jugo, comida") },
                singleLine = true,
                shape = FieldShape,
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = Muted) },
                trailingIcon = if (query.isNotBlank()) ({
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Clear, "Limpiar", tint = Muted) }
                }) else null,
                keyboardOptions = KeyboardOptions(keyboardType = if (searchByPrice) KeyboardType.Decimal else KeyboardType.Text),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Night, focusedLabelColor = Night, cursorColor = Night),
                modifier = Modifier.fillMaxWidth()
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Todos", "Más vendidos").plus(categories).forEach { name ->
                    FilterChip(
                        selected = filter == name,
                        onClick = { filter = name },
                        label = { Text(name) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Night, selectedLabelColor = Color.White)
                    )
                }
            }
        }

        // Lista de productos (ocupa el espacio disponible; nunca se superpone al carrito)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text("${visible.size} producto(s) · toca uno para añadirlo", color = Muted, fontSize = 12.sp)
            }
            if (visible.isEmpty()) item {
                EmptyState(
                    Icons.Filled.Search, "No aparece ningún producto",
                    if (searchByPrice && query.isNotBlank()) "Ningún producto cuesta ${money(parseMoney(query))}. Revisa el precio o busca por nombre."
                    else "Prueba con otro nombre, otra categoría o añade el producto en Inventario."
                )
            }
            items(visible) { product ->
                val qty = cart[product.id] ?: 0.0
                val low = product.stock <= product.minStock
                Panel(
                    tint = if (qty > 0) MentaSoft else Color.White,
                    borderColor = if (qty > 0) Menta else Line,
                    onClick = { cart = cart + (product.id to qty + 1) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${product.category} · quedan ${trimNum(product.stock)} ${product.unit}" +
                                    if (filter == "Más vendidos" && (soldQty[product.id] ?: 0.0) > 0) " · vendidos ${trimNum(soldQty[product.id] ?: 0.0)}" else "",
                                color = if (low) MangoText else Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Pill(money(product.priceCents), fg = Night, bg = MangoSoft)
                        }
                        Spacer(Modifier.width(8.dp))
                        if (qty > 0) {
                            QtyStepper(
                                qty,
                                onMinus = { cart = cart.toMutableMap().apply { val next = qty - 1; if (next <= 0) remove(product.id) else put(product.id, next) } },
                                onPlus = { cart = cart + (product.id to qty + 1) }
                            )
                        } else {
                            Button(
                                onClick = { cart = cart + (product.id to 1.0) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Night, contentColor = Color.White)
                            ) {
                                Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Añadir", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // Cobro (fijo abajo, con sombra; no tapa la lista porque la lista ocupa el resto)
        Surface(
            color = Color.White,
            shadowElevation = 12.dp,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Carrito: resumen plegable
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.weight(1f).clickable(enabled = cart.isNotEmpty()) { cartOpen = !cartOpen },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.ShoppingCart, null, tint = Night, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (cart.isEmpty()) "Carrito vacío" else "Carrito · ${trimNum(cartCount)} producto(s)",
                            fontWeight = FontWeight.Bold, color = Ink
                        )
                        if (cart.isNotEmpty()) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                if (cartOpen) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                                null, tint = Muted
                            )
                        }
                    }
                    if (cart.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Vaciar", color = Coral) }
                }

                if (cartOpen && cart.isNotEmpty()) {
                    Column(
                        Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cart.entries.forEach { (id, qty) ->
                            val product = products.firstOrNull { it.id == id }
                            if (product != null) Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${product.name} × ${trimNum(qty)}", fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${money(product.priceCents, currency)} c/u", color = Muted, fontSize = 12.sp)
                                }
                                QtyStepper(
                                    qty,
                                    onMinus = { cart = cart.toMutableMap().apply { val next = qty - 1; if (next <= 0) remove(id) else put(id, next) } },
                                    onPlus = { cart = cart + (id to qty + 1) }
                                )
                                Text(money(Math.round(product.priceCents * qty), currency), fontWeight = FontWeight.Bold, color = Ink)
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Segmented(
                        listOf(
                            Triple("EFECTIVO", "Efectivo", Icons.Filled.Payments),
                            Triple("TRANSFERENCIA", "Transferencia", Icons.Filled.AccountBalanceWallet)
                        ),
                        selected = payment,
                        onSelect = { payment = it },
                        modifier = Modifier.weight(2f)
                    )
                    Segmented(
                        listOf(Triple("CUP", "CUP", null), Triple("USD", "USD", null)),
                        selected = currency,
                        onSelect = { currency = it },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Total a cobrar", color = Muted, fontSize = 12.sp)
                        Text(money(total, currency), fontWeight = FontWeight.Bold, fontSize = 26.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (user.role == "DUENO") Text("Ganancia bruta: ${money(total - cost, currency)}", color = Muted, fontSize = 12.sp)
                    }
                }
                PrimaryButton(
                    "Cobrar · ${paymentLabel(payment)}",
                    Icons.Filled.Check,
                    enabled = shift != null && cart.isNotEmpty()
                ) { confirmSale = true }
            }
        }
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
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${product.category} · " + (if (user.role == "DUENO") "costo ${money(product.costCents)} · " else "") + "precio ${money(product.priceCents)}",
                                color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { editing = product; showForm = true }) {
                            Icon(Icons.Filled.Edit, "Editar ${product.name}", tint = Night)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    if (low) Pill("Stock bajo · ${trimNum(product.stock)} ${product.unit}", fg = MangoText, bg = MangoSoft, icon = Icons.Filled.Warning)
                    else Pill("Stock ${trimNum(product.stock)} ${product.unit}", fg = Menta, bg = MentaSoft, icon = Icons.Filled.Check)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SecondaryButton("+1 entrada", Icons.Filled.Add, Modifier.weight(1f)) { pendingMove = product to 1.0 }
                        SecondaryButton("−1 ajuste", Icons.Filled.Remove, Modifier.weight(1f), danger = true) { pendingMove = product to -1.0 }
                    }
                }
            }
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
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        icon = { IconBubble(if (product == null) Icons.Filled.Add else Icons.Filled.Edit, Night, Track) },
        title = { Text(if (product == null) "Nuevo producto" else "Editar producto", fontWeight = FontWeight.Bold, color = Ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Field("Nombre", name, leading = Icons.Filled.Inventory2) { name = it }
                Field("Categoría", category) { category = it }
                Field("Unidad (unidad, libra, paquete)", unit) { unit = it }
                if (user.role == "DUENO") MoneyField("Costo CUP", cost) { cost = it }
                MoneyField("Precio CUP", price) { price = it }
                Field("Stock actual", stock, number = true) { stock = it }
                Field("Avisar si baja de", minStock, number = true) { minStock = it }
                if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) { error = "Escribe el nombre del producto."; return@Button }
                    error = ""; confirmSave = true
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

// ---------------------------------------------------------------------------
// Gastos
// ---------------------------------------------------------------------------

@Composable
private fun ExpensesScreen(shiftExpenses: List<Expense>, all: List<Expense>, shift: Shift?, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
    var concept by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("EFECTIVO") }
    var currency by remember { mutableStateOf("CUP") }
    var error by remember { mutableStateOf("") }
    var confirmExpense by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Registrar gasto", if (shift == null) "Abre un turno en Caja para registrar gastos." else "Se descuenta del cierre del turno")
        }
        item {
            Panel {
                Field("Concepto", concept, leading = Icons.Filled.Receipt) { concept = it }
                MoneyField("Monto", amount) { amount = it }
                Spacer(Modifier.height(8.dp))
                Segmented(
                    listOf(
                        Triple("EFECTIVO", "Efectivo", Icons.Filled.Payments),
                        Triple("TRANSFERENCIA", "Transferencia", Icons.Filled.AccountBalanceWallet)
                    ),
                    selected = payment,
                    onSelect = { payment = it }
                )
                Spacer(Modifier.height(8.dp))
                Segmented(
                    listOf(Triple("CUP", "CUP", null), Triple("USD", "USD", null)),
                    selected = currency,
                    onSelect = { currency = it }
                )
                if (error.isNotBlank()) Text(error, color = Coral, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Guardar gasto", Icons.Filled.Check, enabled = shift != null) {
                    if (concept.isBlank() || parseMoney(amount) <= 0) { error = "Escribe el concepto y un monto mayor que cero."; return@PrimaryButton }
                    error = ""; confirmExpense = true
                }
            }
        }
        item {
            Panel(tint = CoralSoft, borderColor = CoralSoft) {
                Text("Gastos de este turno (CUP)", color = Coral, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(money(shiftExpenses.filter { it.currency == "CUP" }.sumOf { it.amountCents }), color = Coral, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            }
        }
        item { SectionHeader("Últimos gastos") }
        if (all.isEmpty()) item {
            EmptyState(Icons.Filled.Receipt, "Sin gastos todavía", "Los gastos que registres aparecerán aquí.")
        }
        items(all.take(30)) { expense ->
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBubble(Icons.Filled.Receipt, Coral, CoralSoft, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(expense.concept, fontWeight = FontWeight.SemiBold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${expense.employeeName} · ${fmtDate(expense.createdAt)} · ${paymentLabel(expense.payment)}", color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(money(expense.amountCents, expense.currency), fontWeight = FontWeight.Bold, color = Coral)
                }
            }
        }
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

// ---------------------------------------------------------------------------
// Caja: apertura, cierre e historial de turnos
// ---------------------------------------------------------------------------

private data class HistoryRequest(val title: String, val sales: List<Sale>)

@Composable
private fun SaleHistoryDialog(request: HistoryRequest, saleItems: List<SaleItem>, onDismiss: () -> Unit) {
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
                                Text(money(sale.totalCents, sale.currency), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink)
                                Text("${fmtDate(sale.createdAt)} · ${sale.employeeName}", color = Muted, fontSize = 12.sp)
                            }
                            Pill(paymentLabel(sale.payment), fg = if (sale.payment == "EFECTIVO") Menta else Sky, bg = if (sale.payment == "EFECTIVO") MentaSoft else SkySoft)
                        }
                        Spacer(Modifier.height(8.dp))
                        if (lines.isEmpty()) Text("Sin detalle de productos guardado.", color = Muted, fontSize = 12.sp)
                        lines.forEach { item ->
                            Row(Modifier.padding(vertical = 2.dp)) {
                                Text("${item.productName} × ${trimNum(item.quantity)}", Modifier.weight(1f), color = Ink, fontSize = 13.sp)
                                Text("${money(item.priceCents, sale.currency)} c/u = ${money(Math.round(item.priceCents * item.quantity), sale.currency)}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Ink)
                            }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBubble(icon, tint, bg, 34.dp)
            Spacer(Modifier.width(8.dp))
            Text(title, color = Muted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Text(amount, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(summary, color = Muted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(10.dp))
        SecondaryButton("Ver historial", Icons.Filled.List, onClick = onHistory)
    }
}

@Composable
private fun CashScreen(shift: Shift?, shifts: List<Shift>, allSales: List<Sale>, allExpenses: List<Expense>, saleItems: List<SaleItem>, user: Employee, dao: CuadreDao, say: (String) -> Unit, onClosed: () -> Unit, share: (String) -> Unit) {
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

    val expCup = expected("CUP", shift?.openingCupCents ?: 0L)
    val expUsd = expected("USD", shift?.openingUsdCents ?: 0L)
    val diffCup = parseMoney(countedCup) - expCup
    val diffUsd = parseMoney(countedUsd) - expUsd

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (shift == null) {
            item { SectionHeader("Abrir turno", "Empleado: ${user.name}. El fondo es el efectivo con que empieza la caja.") }
            item {
                Panel {
                    MoneyField("Fondo inicial CUP", openingCup) { openingCup = it }
                    MoneyField("Fondo inicial USD", openingUsd) { openingUsd = it }
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton("Abrir mi turno", Icons.Filled.Check) { confirmOpen = true }
                }
            }
        } else {
            item {
                SectionHeader("Cerrar turno de ${shift.employeeName}", "Abierto ${fmtDate(shift.openedAt)} · fondo ${money(shift.openingCupCents)} / ${money(shift.openingUsdCents, "USD")}")
            }
            item {
                Text("Cada apartado trae su resumen y su historial: ventas agrupadas por venta, con fecha, hora, productos, cantidad y precio.", color = Muted, fontSize = 12.sp)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CashTile("Efectivo esperado CUP", money(expCup), tileSummary("CUP", "EFECTIVO"), Icons.Filled.Payments, Menta, MentaSoft, Modifier.weight(1f)) { openHistory(shift.id, "CUP", "EFECTIVO") }
                    CashTile("Transferencias CUP", money(transfers("CUP")), tileSummary("CUP", "TRANSFERENCIA"), Icons.Filled.AccountBalanceWallet, Sky, SkySoft, Modifier.weight(1f)) { openHistory(shift.id, "CUP", "TRANSFERENCIA") }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CashTile("Efectivo esperado USD", money(expUsd, "USD"), tileSummary("USD", "EFECTIVO"), Icons.Filled.Payments, MangoText, MangoSoft, Modifier.weight(1f)) { openHistory(shift.id, "USD", "EFECTIVO") }
                    CashTile("Transferencias USD", money(transfers("USD"), "USD"), tileSummary("USD", "TRANSFERENCIA"), Icons.Filled.AccountBalanceWallet, Sky, SkySoft, Modifier.weight(1f)) { openHistory(shift.id, "USD", "TRANSFERENCIA") }
                }
            }
            item {
                SecondaryButton("Ver todas las ventas de este turno (${sales.size})", Icons.Filled.List) { openHistory(shift.id) }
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
                    Spacer(Modifier.height(8.dp))
                    MoneyField("Efectivo contado USD", countedUsd) { countedUsd = it }
                    if (countedUsd.isNotBlank()) {
                        val ok = diffUsd == 0L
                        Pill(
                            when { ok -> "USD cuadra exacto."; diffUsd > 0 -> "Sobran ${money(diffUsd, "USD")}."; else -> "Faltan ${money(-diffUsd, "USD")}." },
                            fg = if (ok) Menta else Coral, bg = if (ok) MentaSoft else CoralSoft
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Field("Nota del cierre", note, leading = Icons.Filled.Edit) { note = it }
                }
            }
            item {
                PrimaryButton("Cerrar turno y salir", Icons.Filled.Check, danger = diffCup != 0L || diffUsd != 0L) { confirmClose = true }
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
            val shiftSales = allSales.filter { it.shiftId == itemShift.id }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${itemShift.employeeName} · ${fmtDate(itemShift.openedAt)}", fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (itemShift.closedAt == null) Pill("Abierto ahora", fg = Menta, bg = MentaSoft)
                    else Pill("Cerrado", fg = Muted, bg = Track)
                }
                Spacer(Modifier.height(8.dp))
                if (itemShift.closedAt != null) {
                    val diff = (itemShift.countedCupCents ?: 0) - (itemShift.expectedCupCents ?: 0)
                    Text(
                        "Cerrado ${fmtDate(itemShift.closedAt)} · esperado ${money(itemShift.expectedCupCents ?: 0)} · contado ${money(itemShift.countedCupCents ?: 0)} · diferencia ${money(diff)}",
                        color = if (diff == 0L) Menta else Coral, fontSize = 12.sp
                    )
                    Text("Transferencias CUP ${money(itemShift.transferCupCents ?: 0)} · USD ${money(itemShift.transferUsdCents ?: 0, "USD")}", color = Muted, fontSize = 12.sp)
                    if (itemShift.note.isNotBlank()) Text(itemShift.note, color = Muted, fontSize = 12.sp)
                }
                Text(
                    "${shiftSales.size} venta(s) · CUP ${money(shiftSales.filter { it.currency == "CUP" }.sumOf { it.totalCents })} · USD ${money(shiftSales.filter { it.currency == "USD" }.sumOf { it.totalCents }, "USD")}",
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

    history?.let { SaleHistoryDialog(it, saleItems) { history = null } }

    if (shift != null && confirmClose) ConfirmDialog(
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
    if (shift != null && confirmShare) ConfirmDialog(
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
    if (shift == null && confirmOpen) ConfirmDialog(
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

// ---------------------------------------------------------------------------
// Ajustes (solo dueños)
// ---------------------------------------------------------------------------

@Composable
private fun SettingsScreen(employees: List<Employee>, user: Employee, dao: CuadreDao, say: (String) -> Unit) {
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
    val scope = rememberCoroutineScope()
    val owners = employees.count { it.role == "DUENO" }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader("Empleados", "Cada empleado entra con su PIN y todo queda guardado a su nombre. Puede haber más de un dueño; todos los dueños ven Ajustes y pueden crear otros dueños.")
        }
        items(employees) { employee ->
            val isOwnerRow = employee.role == "DUENO"
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(employee.name, selected = employee.id == user.id)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(employee.name + if (employee.id == user.id) " (tú)" else "", fontWeight = FontWeight.Bold, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        Text("Productos, turnos, ventas, gastos y cierres viven en este teléfono. El respaldo exportable llega en el bloque de reportes; mientras tanto no borres los datos de la app.", color = Ink, fontSize = 13.sp)
                    }
                }
            }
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
