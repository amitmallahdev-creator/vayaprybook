package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.AttendanceEntity
import com.example.data.local.entity.BatchEntity
import com.example.data.local.entity.EnquiryEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ExtraChargeEntity
import com.example.data.local.entity.MeasurementEntity
import com.example.data.local.entity.MemberFreezeEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.ProductSaleEntity
import com.example.data.local.entity.RenewalHistoryEntity
import com.example.data.local.entity.TrainerEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE deleted = 0 ORDER BY checkedInAt DESC")
    fun observeAll(): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE businessId = :businessId AND deleted = 0 ORDER BY checkedInAt DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE memberId = :memberId AND deleted = 0 ORDER BY dateDayMillis DESC")
    fun observeForMember(memberId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance WHERE memberId = :memberId AND dateDayMillis = :dayMillis AND deleted = 0 LIMIT 1")
    suspend fun getForMemberOnDay(memberId: String, dayMillis: Long): AttendanceEntity?

    @Query("SELECT * FROM attendance")
    suspend fun getAllRaw(): List<AttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: AttendanceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<AttendanceEntity>)

    @Query("UPDATE attendance SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM attendance WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM attendance")
    suspend fun hardDeleteAll()
}

@Dao
interface FreezeDao {
    @Query("SELECT * FROM member_freezes WHERE deleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<MemberFreezeEntity>>

    @Query("SELECT * FROM member_freezes WHERE businessId = :businessId AND deleted = 0 ORDER BY createdAt DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<MemberFreezeEntity>>

    @Query("SELECT * FROM member_freezes WHERE memberId = :memberId AND deleted = 0 ORDER BY createdAt DESC")
    fun observeForMember(memberId: String): Flow<List<MemberFreezeEntity>>

    @Query("SELECT * FROM member_freezes")
    suspend fun getAllRaw(): List<MemberFreezeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MemberFreezeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MemberFreezeEntity>)

    @Query("UPDATE member_freezes SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM member_freezes WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM member_freezes")
    suspend fun hardDeleteAll()
}

@Dao
interface RenewalDao {
    @Query("SELECT * FROM renewal_history WHERE deleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RenewalHistoryEntity>>

    @Query("SELECT * FROM renewal_history WHERE businessId = :businessId AND deleted = 0 ORDER BY createdAt DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<RenewalHistoryEntity>>

    @Query("SELECT * FROM renewal_history")
    suspend fun getAllRaw(): List<RenewalHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RenewalHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RenewalHistoryEntity>)

    @Query("UPDATE renewal_history SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM renewal_history WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM renewal_history")
    suspend fun hardDeleteAll()
}

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deleted = 0 ORDER BY date DESC")
    fun observeAll(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllRaw(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExpenseEntity>)

    @Query("UPDATE expenses SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE expenses SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM expenses WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM expenses")
    suspend fun hardDeleteAll()
}

@Dao
interface TrainerDao {
    @Query("SELECT * FROM trainers WHERE deleted = 0 ORDER BY name ASC")
    fun observeAll(): Flow<List<TrainerEntity>>

    @Query("SELECT * FROM trainers WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeAllForBusiness(businessId: String): Flow<List<TrainerEntity>>

    @Query("SELECT * FROM trainers")
    suspend fun getAllRaw(): List<TrainerEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TrainerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TrainerEntity>)

    @Query("UPDATE trainers SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE trainers SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM trainers WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM trainers")
    suspend fun hardDeleteAll()
}

@Dao
interface BatchDao {
    @Query("SELECT * FROM batches WHERE deleted = 0 ORDER BY name ASC")
    fun observeAll(): Flow<List<BatchEntity>>

    @Query("SELECT * FROM batches WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeAllForBusiness(businessId: String): Flow<List<BatchEntity>>

    @Query("SELECT * FROM batches WHERE businessId = :businessId AND deleted = 0")
    suspend fun getAllOnceForBusiness(businessId: String): List<BatchEntity>

    @Query("SELECT * FROM batches")
    suspend fun getAllRaw(): List<BatchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BatchEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<BatchEntity>)

    @Query("UPDATE batches SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE batches SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM batches WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM batches")
    suspend fun hardDeleteAll()
}

@Dao
interface EnquiryDao {
    @Query("SELECT * FROM enquiries WHERE deleted = 0 ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<EnquiryEntity>>

    @Query("SELECT * FROM enquiries WHERE businessId = :businessId AND deleted = 0 ORDER BY createdAt DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<EnquiryEntity>>

    @Query("SELECT * FROM enquiries")
    suspend fun getAllRaw(): List<EnquiryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: EnquiryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<EnquiryEntity>)

    @Query("UPDATE enquiries SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE enquiries SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM enquiries WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM enquiries")
    suspend fun hardDeleteAll()
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurements WHERE memberId = :memberId AND deleted = 0 ORDER BY date ASC")
    fun observeForMember(memberId: String): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements")
    suspend fun getAllRaw(): List<MeasurementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: MeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<MeasurementEntity>)

    @Query("UPDATE measurements SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM measurements WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM measurements")
    suspend fun hardDeleteAll()
}

@Dao
interface ProductDao {
    @Query("SELECT * FROM products WHERE deleted = 0 ORDER BY name ASC")
    fun observeProducts(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products WHERE businessId = :businessId AND deleted = 0 ORDER BY name ASC")
    fun observeProductsForBusiness(businessId: String): Flow<List<ProductEntity>>

    @Query("SELECT * FROM product_sales WHERE deleted = 0 ORDER BY date DESC")
    fun observeSales(): Flow<List<ProductSaleEntity>>

    @Query("SELECT * FROM product_sales WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeSalesForBusiness(businessId: String): Flow<List<ProductSaleEntity>>

    @Query("SELECT * FROM products")
    suspend fun getAllProductsRaw(): List<ProductEntity>

    @Query("SELECT * FROM product_sales")
    suspend fun getAllSalesRaw(): List<ProductSaleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProduct(item: ProductEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(items: List<ProductEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(item: ProductSaleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSales(items: List<ProductSaleEntity>)

    @Query("UPDATE products SET deleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteProduct(id: String, now: Long = System.currentTimeMillis())

    @Query("UPDATE products SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyProductsBusinessId(businessId: String)

    @Query("UPDATE product_sales SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacySalesBusinessId(businessId: String)

    @Query("DELETE FROM products WHERE businessId = :businessId")
    suspend fun hardDeleteProductsForBusiness(businessId: String)

    @Query("DELETE FROM product_sales WHERE businessId = :businessId")
    suspend fun hardDeleteSalesForBusiness(businessId: String)

    @Query("DELETE FROM products")
    suspend fun hardDeleteAllProducts()

    @Query("DELETE FROM product_sales")
    suspend fun hardDeleteAllSales()
}

@Dao
interface ExtraChargeDao {
    @Query("SELECT * FROM extra_charges WHERE deleted = 0 ORDER BY date DESC")
    fun observeAll(): Flow<List<ExtraChargeEntity>>

    @Query("SELECT * FROM extra_charges WHERE businessId = :businessId AND deleted = 0 ORDER BY date DESC")
    fun observeAllForBusiness(businessId: String): Flow<List<ExtraChargeEntity>>

    @Query("SELECT * FROM extra_charges WHERE memberId = :memberId AND settled = 0 AND deleted = 0")
    suspend fun getUnsettledForMember(memberId: String): List<ExtraChargeEntity>

    @Query("UPDATE extra_charges SET settled = 1, updatedAt = :now WHERE memberId = :memberId AND settled = 0")
    suspend fun settleForMember(memberId: String, now: Long = System.currentTimeMillis())

    @Query("SELECT * FROM extra_charges")
    suspend fun getAllRaw(): List<ExtraChargeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ExtraChargeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExtraChargeEntity>)

    @Query("UPDATE extra_charges SET businessId = :businessId WHERE businessId = ''")
    suspend fun retagLegacyBusinessId(businessId: String)

    @Query("DELETE FROM extra_charges WHERE businessId = :businessId")
    suspend fun hardDeleteForBusiness(businessId: String)

    @Query("DELETE FROM extra_charges")
    suspend fun hardDeleteAll()
}
