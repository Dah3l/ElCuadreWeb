package com.elcuadre.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest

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
    val costCents: Long = 0,
    val priceCents: Long = 0,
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
    val closedBy: Long? = null
)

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
    val note: String = ""
)

@Entity(tableName = "sale_items")
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Double,
    val priceCents: Long,
    val costCents: Long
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
    val amountCents: Long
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

@Dao
interface CuadreDao {
    @Query("SELECT * FROM employees WHERE active=1 ORDER BY name") fun employees(): Flow<List<Employee>>
    @Insert suspend fun insertEmployee(e: Employee): Long
    @Query("UPDATE employees SET active=0 WHERE id=:id") suspend fun deactivateEmployee(id: Long)
    @Query("UPDATE employees SET role=:role WHERE id=:id") suspend fun updateEmployeeRole(id: Long, role: String)

    @Query("SELECT * FROM products WHERE active=1 ORDER BY category, name") fun products(): Flow<List<Product>>
    @Insert suspend fun insertProduct(p: Product): Long
    @Update suspend fun updateProduct(p: Product)
    @Query("UPDATE products SET active=0, updatedAt=:now, updatedBy=:by WHERE id=:id") suspend fun deactivateProduct(id: Long, now: Long, by: Long)
    @Query("UPDATE products SET stock=stock+:delta, updatedAt=:now, updatedBy=:by WHERE id=:id") suspend fun addStock(id: Long, delta: Double, now: Long, by: Long)
    @Insert suspend fun insertStockMove(m: StockMove)

    @Query("SELECT * FROM shifts ORDER BY openedAt DESC") fun shifts(): Flow<List<Shift>>
    @Query("SELECT * FROM shifts WHERE closedAt IS NULL ORDER BY openedAt DESC LIMIT 1") fun openShift(): Flow<Shift?>
    @Insert suspend fun insertShift(s: Shift): Long
    @Update suspend fun updateShift(s: Shift)

    @Query("SELECT * FROM sales ORDER BY createdAt DESC") fun sales(): Flow<List<Sale>>
    @Query("SELECT * FROM sale_items ORDER BY saleId, id") fun saleItems(): Flow<List<SaleItem>>
    @Insert suspend fun insertSale(s: Sale): Long
    @Insert suspend fun insertSaleItems(items: List<SaleItem>)

    @Query("SELECT * FROM expenses ORDER BY createdAt DESC") fun expenses(): Flow<List<Expense>>
    @Insert suspend fun insertExpense(e: Expense): Long
}

@Database(
    entities = [Employee::class, Product::class, Shift::class, Sale::class, SaleItem::class, Expense::class, StockMove::class],
    version = 1, exportSchema = false
)
abstract class CuadreDb : RoomDatabase() {
    abstract fun dao(): CuadreDao
    companion object {
        @Volatile private var instance: CuadreDb? = null
        fun get(context: Context): CuadreDb = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CuadreDb::class.java, "elcuadre.db").build().also { instance = it }
        }
    }
}

fun pinHash(name: String, pin: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(("elcuadre:" + name.trim().lowercase() + ":" + pin).toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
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
