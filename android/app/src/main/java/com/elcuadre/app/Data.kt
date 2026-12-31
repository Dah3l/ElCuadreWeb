package com.elcuadre.app

import android.content.Context
import android.util.Base64
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

// ---------------------------------------------------------------------------
// Entidades
// ---------------------------------------------------------------------------

@Entity(tableName = "employees")
data class Employee(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val pinHash: String,
    val role: String, // DUENO, DEPENDIENTE
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String = "General",
    val unit: String = "unidad",
    val costCents: Long = 0,      // siempre en CUP
    val priceCents: Long = 0,     // siempre en CUP: moneda base del sistema
    val stock: Double = 0.0,
    val minStock: Double = 5.0,
    val active: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis(),
    val updatedBy: Long = 0
)

@Entity(tableName = "shifts")
data class Shift(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val employeeId: Long,
    val employeeName: String,
    val openedAt: Long = System.currentTimeMillis(),
    val closedAt: Long? = null,
    val openingCupCents: Long = 0,
    val openingUsdCents: Long = 0,
    val countedCupCents: Long? = null,
    val countedUsdCents: Long? = null,
    val expectedCupCents: Long? = null,
    val expectedUsdCents: Long? = null,
    val transferCupCents: Long? = null,
    val transferUsdCents: Long? = null,
    val note: String = "",
    val closedBy: Long? = null,
    // IPV (inventario a precio de venta) del turno. Ver ipvOf() y CashScreen.
    @ColumnInfo(defaultValue = "0") val ipvOpenCents: Long = 0,
    val ipvEntriesCents: Long? = null,      // entradas de stock valoradas a precio de venta
    val ipvSalesCents: Long? = null,        // ventas del turno valoradas a precio de venta
    val ipvTheoreticalCents: Long? = null,  // teórico = inicial + entradas − ventas
    val ipvCountedCents: Long? = null       // conteo físico al cerrar, a precio de venta
)

/**
 * Venta. `totalCents` está en la moneda con que se cobró (CUP o USD).
 * `totalCupCents` es el equivalente en CUP, para ganancias y reportes.
 * `exchangeRateCents` es la tasa (CUP por 1 USD × 100) del momento de la venta; 0 si fue en CUP.
 */
@Entity(tableName = "sales")
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long,
    val employeeId: Long,
    val employeeName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val payment: String, // EFECTIVO, TRANSFERENCIA
    val currency: String, // CUP, USD
    val totalCents: Long,
    val costCents: Long,
    val note: String = "",
    @ColumnInfo(defaultValue = "0") val exchangeRateCents: Long = 0,
    @ColumnInfo(defaultValue = "0") val totalCupCents: Long = 0,
    @ColumnInfo(defaultValue = "0") val voided: Boolean = false,
    @ColumnInfo(defaultValue = "''") val voidReason: String = "",
    @ColumnInfo(defaultValue = "''") val voidedBy: String = "",
    @ColumnInfo(defaultValue = "0") val voidedAt: Long = 0
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Double,
    val priceCents: Long, // CUP
    val costCents: Long   // CUP
)

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val shiftId: Long,
    val employeeId: Long,
    val employeeName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val concept: String,
    val category: String = "General",
    val payment: String,
    val currency: String,
    val amountCents: Long,                                          // en la moneda del gasto
    @ColumnInfo(defaultValue = "0") val exchangeRateCents: Long = 0,
    @ColumnInfo(defaultValue = "0") val amountCupCents: Long = 0,   // equivalente en CUP
    @ColumnInfo(defaultValue = "0") val voided: Boolean = false,
    @ColumnInfo(defaultValue = "''") val voidReason: String = ""
)

@Entity(tableName = "stock_moves")
data class StockMove(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val productName: String,
    val employeeId: Long,
    val employeeName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val delta: Double,
    val reason: String
)

/** Ajustes del negocio: moneda USD activa, tasa del día, quién la cambió. */
@Entity(tableName = "settings")
data class AppSetting(
    @PrimaryKey val settingKey: String,
    val settingValue: String
)

// ---------------------------------------------------------------------------
// Reglas de negocio puras (sin Android): moneda, tasa y PIN
// ---------------------------------------------------------------------------

const val KEY_USD_ENABLED = "usd_enabled"
const val KEY_RATE_CENTS = "rate_cents"
const val KEY_RATE_UPDATED_AT = "rate_updated_at"
const val KEY_RATE_UPDATED_BY = "rate_updated_by"

/** Redondeo de precios en USD: al 0,05 más cercano. */
private const val USD_STEP_CENTS = 5L

val EXPENSE_CATEGORIES = listOf("General", "Mercancía", "Servicios", "Transporte", "Personal", "Otros")

/** Precio en USD (centavos) a partir de un precio en CUP (centavos) y la tasa (CUP por USD ×100). */
fun cupToUsdCents(cupCents: Long, rateCents: Long): Long {
    if (rateCents <= 0) return 0
    val raw = Math.round(cupCents * 100.0 / rateCents)
    return Math.round(raw / USD_STEP_CENTS.toDouble()) * USD_STEP_CENTS
}

/** Equivalente en CUP (centavos) de un monto en USD (centavos). */
fun usdToCupCents(usdCents: Long, rateCents: Long): Long = Math.round(usdCents * rateCents / 100.0)

/** Monto a cobrar en la moneda elegida, a partir del total en CUP. */
fun chargeFor(cupCents: Long, currency: String, rateCents: Long): Long =
    if (currency == "USD") cupToUsdCents(cupCents, rateCents) else cupCents

fun settingValue(settings: List<AppSetting>, key: String): String? =
    settings.firstOrNull { it.settingKey == key }?.settingValue

fun usdEnabled(settings: List<AppSetting>): Boolean = settingValue(settings, KEY_USD_ENABLED) == "1"

fun rateCents(settings: List<AppSetting>): Long = settingValue(settings, KEY_RATE_CENTS)?.toLongOrNull() ?: 0L

/** Una venta o gasto cuenta en totales si no está anulado y, en el caso de ventas, tiene tasa si fue en USD. */
fun Sale.counted(): Boolean = !voided && !(currency == "USD" && exchangeRateCents == 0L)

fun Expense.counted(): Boolean = !voided

/** IPV: inventario a precio de venta = Σ (stock × precio de venta), en CUP (centavos). */
fun ipvOf(products: List<Product>): Long = products.sumOf { Math.round(it.stock * it.priceCents) }

/** Costo del inventario = Σ (stock × costo), en CUP (centavos). Solo para el dueño. */
fun costOf(products: List<Product>): Long = products.sumOf { Math.round(it.stock * it.costCents) }

private const val PIN_PREFIX = "pbkdf2\$"
private const val PBKDF2_ITERATIONS = 120_000

/** Hash de PIN nuevo: PBKDF2 con sal aleatoria. */
fun hashPin(pin: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val hash = pbkdf2(pin, salt)
    return PIN_PREFIX + Base64.encodeToString(salt, Base64.NO_WRAP) + "\$" + Base64.encodeToString(hash, Base64.NO_WRAP)
}

/** Formato anterior (SHA-256 con el nombre como sal). Solo se usa para verificar y migrar. */
fun legacyPinHash(name: String, pin: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(("elcuadre:" + name.trim().lowercase() + ":" + pin).toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}

fun verifyPin(employee: Employee, pin: String): Boolean {
    val stored = employee.pinHash
    if (stored.startsWith(PIN_PREFIX)) {
        val parts = stored.split("\$")
        if (parts.size != 3) return false
        val salt = Base64.decode(parts[1], Base64.NO_WRAP)
        val expected = Base64.decode(parts[2], Base64.NO_WRAP)
        return MessageDigest.isEqual(pbkdf2(pin, salt), expected)
    }
    return stored == legacyPinHash(employee.name, pin)
}

fun needsPinUpgrade(employee: Employee): Boolean = !employee.pinHash.startsWith(PIN_PREFIX)

private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
    return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
}

fun parseMoney(text: String): Long {
    val clean = text.trim().replace(",", ".")
    if (clean.isEmpty()) return 0
    val value = clean.toDoubleOrNull() ?: return 0
    return Math.round(value * 100)
}

fun money(cents: Long, currency: String = "CUP"): String {
    val sign = if (cents < 0) "-" else ""
    val abs = kotlin.math.abs(cents)
    return "$sign${abs / 100}.${(abs % 100).toString().padStart(2, '0')} $currency"
}

// ---------------------------------------------------------------------------
// DAO: operaciones que deben ser atómicas van en @Transaction
// ---------------------------------------------------------------------------

@Dao
abstract class CuadreDao {
    @Query("SELECT * FROM employees WHERE active=1 ORDER BY name") abstract fun employees(): Flow<List<Employee>>
    @Insert abstract suspend fun insertEmployee(e: Employee): Long
    @Query("UPDATE employees SET active=0 WHERE id=:id") abstract suspend fun deactivateEmployee(id: Long)
    @Query("UPDATE employees SET role=:role WHERE id=:id") abstract suspend fun updateEmployeeRole(id: Long, role: String)
    @Query("UPDATE employees SET pinHash=:hash WHERE id=:id") abstract suspend fun updatePinHash(id: Long, hash: String)

    @Query("SELECT * FROM products WHERE active=1 ORDER BY category, name") abstract fun products(): Flow<List<Product>>
    @Insert abstract suspend fun insertProduct(p: Product): Long
    @Update abstract suspend fun updateProduct(p: Product)
    @Query("UPDATE products SET active=0, updatedAt=:now, updatedBy=:by WHERE id=:id") abstract suspend fun deactivateProduct(id: Long, now: Long, by: Long)
    @Query("UPDATE products SET stock=stock+:delta, updatedAt=:now, updatedBy=:by WHERE id=:id") abstract suspend fun addStock(id: Long, delta: Double, now: Long, by: Long)
    @Query("SELECT stock FROM products WHERE id=:id") abstract suspend fun stockOf(id: Long): Double
    @Insert abstract suspend fun insertStockMove(m: StockMove)

    @Query("SELECT * FROM shifts ORDER BY openedAt DESC") abstract fun shifts(): Flow<List<Shift>>
    @Query("SELECT * FROM shifts WHERE closedAt IS NULL ORDER BY openedAt DESC LIMIT 1") abstract fun openShift(): Flow<Shift?>
    @Query("SELECT COUNT(*) FROM shifts WHERE closedAt IS NULL") abstract suspend fun openShiftCount(): Int
    @Insert abstract suspend fun insertShift(s: Shift): Long
    @Update abstract suspend fun updateShift(s: Shift)

    @Query("SELECT * FROM sales ORDER BY createdAt DESC") abstract fun sales(): Flow<List<Sale>>
    @Query("SELECT * FROM sale_items ORDER BY saleId, id") abstract fun saleItems(): Flow<List<SaleItem>>
    @Insert abstract suspend fun insertSale(s: Sale): Long
    @Insert abstract suspend fun insertSaleItems(items: List<SaleItem>)
    @Query("SELECT * FROM sales WHERE id=:id") abstract suspend fun saleById(id: Long): Sale?
    @Query("SELECT * FROM sale_items WHERE saleId=:saleId") abstract suspend fun itemsOf(saleId: Long): List<SaleItem>
    @Query("UPDATE sales SET voided=1, voidReason=:reason, voidedBy=:by, voidedAt=:at WHERE id=:id")
    abstract suspend fun markSaleVoided(id: Long, reason: String, by: String, at: Long)

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC") abstract fun expenses(): Flow<List<Expense>>
    @Insert abstract suspend fun insertExpense(e: Expense): Long
    @Query("SELECT * FROM expenses WHERE id=:id") abstract suspend fun expenseById(id: Long): Expense?
    @Query("UPDATE expenses SET voided=1, voidReason=:reason WHERE id=:id") abstract suspend fun markExpenseVoided(id: Long, reason: String)

    @Query("SELECT * FROM settings") abstract fun settings(): Flow<List<AppSetting>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun putSetting(s: AppSetting)

    @Query("SELECT * FROM stock_moves ORDER BY createdAt") abstract fun stockMoves(): Flow<List<StockMove>>

    /** Aplica movimientos de stock (p. ej. conteo de cierre) y los registra, todo o nada. */
    @Transaction
    open suspend fun applyStockMoves(moves: List<StockMove>, now: Long, byId: Long) {
        moves.forEach { m ->
            addStock(m.productId, m.delta, now, byId)
            insertStockMove(m)
        }
    }

    /** Venta completa o nada: valida stock, guarda venta y líneas, descuenta inventario y deja registro. */
    @Transaction
    open suspend fun recordSale(sale: Sale, items: List<SaleItem>, employeeName: String, employeeId: Long, now: Long): Long {
        items.forEach { item ->
            val stock = stockOf(item.productId)
            if (stock + 1e-9 < item.quantity) {
                throw IllegalStateException("Sin stock suficiente de ${item.productName}: quedan ${if (stock % 1.0 == 0.0) stock.toLong().toString() else stock.toString()}.")
            }
        }
        val saleId = insertSale(sale)
        insertSaleItems(items.map { it.copy(saleId = saleId) })
        items.forEach { item ->
            addStock(item.productId, -item.quantity, now, employeeId)
            insertStockMove(StockMove(productId = item.productId, productName = item.productName, employeeId = employeeId, employeeName = employeeName, delta = -item.quantity, reason = "Venta #$saleId"))
        }
        return saleId
    }

    /** Anula una venta: devuelve el stock y la marca. Queda en el historial, fuera de los totales. */
    @Transaction
    open suspend fun voidSale(saleId: Long, reason: String, byName: String, byId: Long, now: Long) {
        val sale = saleById(saleId) ?: return
        if (sale.voided) return
        itemsOf(saleId).forEach { item ->
            addStock(item.productId, item.quantity, now, byId)
            insertStockMove(StockMove(productId = item.productId, productName = item.productName, employeeId = byId, employeeName = byName, delta = item.quantity, reason = "Anulación venta #$saleId"))
        }
        markSaleVoided(saleId, reason, byName, now)
    }

    /** Abre turno solo si no hay otro abierto. Devuelve false si ya hay uno. */
    @Transaction
    open suspend fun openShiftIfNone(shift: Shift): Boolean {
        if (openShiftCount() > 0) return false
        insertShift(shift)
        return true
    }
}

// ---------------------------------------------------------------------------
// Base de datos y migraciones
// ---------------------------------------------------------------------------

/** 1 → 2: moneda USD con tasa por venta, anulaciones, categorías de gasto y ajustes del negocio. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sales ADD COLUMN exchangeRateCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE sales ADD COLUMN totalCupCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE sales ADD COLUMN voided INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE sales ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE sales ADD COLUMN voidedBy TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE sales ADD COLUMN voidedAt INTEGER NOT NULL DEFAULT 0")
        // Ventas en CUP existentes: su equivalente en CUP es su propio total.
        db.execSQL("UPDATE sales SET totalCupCents = totalCents WHERE currency = 'CUP'")

        db.execSQL("ALTER TABLE expenses ADD COLUMN exchangeRateCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE expenses ADD COLUMN amountCupCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE expenses ADD COLUMN voided INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE expenses ADD COLUMN voidReason TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE expenses SET amountCupCents = amountCents WHERE currency = 'CUP'")

        db.execSQL("CREATE TABLE IF NOT EXISTS settings (settingKey TEXT NOT NULL, settingValue TEXT NOT NULL, PRIMARY KEY(settingKey))")
    }
}

/** 2 → 3: campos del IPV en cada turno (inicial, entradas, ventas, teórico y conteo). */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE shifts ADD COLUMN ipvOpenCents INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE shifts ADD COLUMN ipvEntriesCents INTEGER")
        db.execSQL("ALTER TABLE shifts ADD COLUMN ipvSalesCents INTEGER")
        db.execSQL("ALTER TABLE shifts ADD COLUMN ipvTheoreticalCents INTEGER")
        db.execSQL("ALTER TABLE shifts ADD COLUMN ipvCountedCents INTEGER")
    }
}

@Database(
    entities = [Employee::class, Product::class, Shift::class, Sale::class, SaleItem::class, Expense::class, StockMove::class, AppSetting::class],
    version = 3, exportSchema = false
)
abstract class CuadreDb : RoomDatabase() {
    abstract fun dao(): CuadreDao
    companion object {
        @Volatile private var instance: CuadreDb? = null
        fun get(context: Context): CuadreDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CuadreDb::class.java, "elcuadre.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
                .also { instance = it }
        }
    }
}
