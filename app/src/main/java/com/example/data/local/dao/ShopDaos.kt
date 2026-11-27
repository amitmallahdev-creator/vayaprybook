package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.ShopBillEntity
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import com.example.data.local.entity.ShopLedgerEntryEntity
import com.example.data.local.entity.ShopStockMovementEntity
import com.example.data.local.entity.ShopSupplierEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ShopItemDao {
    @Query("SELECT * FROM shop_items WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeForBusiness(businessId: String): Flow<List<ShopItemEntity>>

    @Query("SELECT * FROM shop_items WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    suspend fun getAllForBusinessOnce(businessId: String): List<ShopItemEntity>

    @Query("SELECT * FROM shop_items WHERE id = :id AND deleted = 0 LIMIT 1")
    suspend fun getById(id: String): ShopItemEntity?

    @Query("SELECT * FROM shop_items")
    suspend fun getAllRaw(): List<ShopItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ShopItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ShopItemEntity>)

    @Query("UPDATE shop_items SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE shop_items SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_items WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_items")
    suspend fun hardDeleteAll()
}

@Dao
interface ShopStockMovementDao {
    @Query("SELECT * FROM shop_stock_movements WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeForBusiness(businessId: String): Flow<List<ShopStockMovementEntity>>

    @Query("SELECT * FROM shop_stock_movements")
    suspend fun getAllRaw(): List<ShopStockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ShopStockMovementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ShopStockMovementEntity>)

    @Query("UPDATE shop_stock_movements SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_stock_movements WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_stock_movements")
    suspend fun hardDeleteAll()
}

@Dao
interface ShopCustomerDao {
    @Query("SELECT * FROM shop_customers WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeForBusiness(businessId: String): Flow<List<ShopCustomerEntity>>

    @Query("SELECT * FROM shop_customers WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    suspend fun getAllForBusinessOnce(businessId: String): List<ShopCustomerEntity>

    @Query("SELECT * FROM shop_customers WHERE id = :id AND deleted = 0 LIMIT 1")
    suspend fun getById(id: String): ShopCustomerEntity?

    @Query("SELECT * FROM shop_customers")
    suspend fun getAllRaw(): List<ShopCustomerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(customer: ShopCustomerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(customers: List<ShopCustomerEntity>)

    @Query("UPDATE shop_customers SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE shop_customers SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_customers WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_customers")
    suspend fun hardDeleteAll()
}

@Dao
interface ShopBillDao {
    @Query("SELECT * FROM shop_bills WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeForBusiness(businessId: String): Flow<List<ShopBillEntity>>

    @Query("SELECT * FROM shop_bills")
    suspend fun getAllRaw(): List<ShopBillEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bill: ShopBillEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(bills: List<ShopBillEntity>)

    @Query("UPDATE shop_bills SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_bills WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_bills")
    suspend fun hardDeleteAll()
}

@Dao
interface ShopLedgerDao {
    @Query("SELECT * FROM shop_ledger_entries WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeForBusiness(businessId: String): Flow<List<ShopLedgerEntryEntity>>

    @Query("SELECT * FROM shop_ledger_entries WHERE businessId = :businessId AND customerId = :customerId AND deleted = 0 ORDER BY date DESC")
    fun observeForCustomer(businessId: String, customerId: String): Flow<List<ShopLedgerEntryEntity>>

    @Query("SELECT * FROM shop_ledger_entries")
    suspend fun getAllRaw(): List<ShopLedgerEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ShopLedgerEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<ShopLedgerEntryEntity>)

    @Query("UPDATE shop_ledger_entries SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_ledger_entries WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_ledger_entries")
    suspend fun hardDeleteAll()
}

@Dao
interface ShopSupplierDao {
    @Query("SELECT * FROM shop_suppliers WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeForBusiness(businessId: String): Flow<List<ShopSupplierEntity>>

    @Query("SELECT * FROM shop_suppliers")
    suspend fun getAllRaw(): List<ShopSupplierEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(supplier: ShopSupplierEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(suppliers: List<ShopSupplierEntity>)

    @Query("UPDATE shop_suppliers SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM shop_suppliers WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM shop_suppliers")
    suspend fun hardDeleteAll()
}
