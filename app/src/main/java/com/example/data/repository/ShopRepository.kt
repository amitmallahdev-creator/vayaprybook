package com.example.data.repository

import com.example.data.datastore.GymPreferencesDataStore
import com.example.data.local.GymBookDatabase
import com.example.data.local.SyncOutboxHelper
import com.example.data.local.entity.ShopCustomerEntity
import com.example.data.local.entity.ShopItemEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class ShopRepository(
    private val db: GymBookDatabase,
    private val prefs: GymPreferencesDataStore,
    private val currentUserEmailProvider: () -> String = { "" },
    private val onLocalMutation: () -> Unit = {}
) {
    private val itemDao = db.shopItemDao()
    private val customerDao = db.shopCustomerDao()

    fun observeItems(businessId: String): Flow<List<ShopItemEntity>> =
        itemDao.observeForBusiness(businessId)

    fun observeCustomers(businessId: String): Flow<List<ShopCustomerEntity>> =
        customerDao.observeForBusiness(businessId)

    suspend fun upsertItem(item: ShopItemEntity) {
        val activeBizId = item.businessId.ifBlank { prefs.getActiveBusinessId() }
        val now = System.currentTimeMillis()
        val finalItem = item.copy(
            id = item.id.ifBlank { UUID.randomUUID().toString() },
            businessId = activeBizId,
            updatedAt = now,
            updatedBy = currentUserEmailProvider(),
            deleted = false
        )
        itemDao.upsert(finalItem)
        SyncOutboxHelper.enqueueShopItem(db, finalItem)
        prefs.markDataSaved()
        onLocalMutation()
    }

    suspend fun deleteItem(id: String) {
        val existing = itemDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val deleted = existing.copy(
            deleted = true,
            updatedAt = now,
            updatedBy = currentUserEmailProvider()
        )
        itemDao.upsert(deleted)
        SyncOutboxHelper.enqueueShopItem(db, deleted)
        prefs.markDataSaved()
        onLocalMutation()
    }

    suspend fun upsertCustomer(customer: ShopCustomerEntity) {
        val activeBizId = customer.businessId.ifBlank { prefs.getActiveBusinessId() }
        val now = System.currentTimeMillis()
        val isNew = customer.id.isBlank()
        val finalCustomer = customer.copy(
            id = customer.id.ifBlank { UUID.randomUUID().toString() },
            businessId = activeBizId,
            currentBalance = if (isNew) customer.openingBalance else customer.currentBalance,
            updatedAt = now,
            updatedBy = currentUserEmailProvider(),
            deleted = false
        )
        customerDao.upsert(finalCustomer)
        SyncOutboxHelper.enqueueShopCustomer(db, finalCustomer)
        prefs.markDataSaved()
        onLocalMutation()
    }

    suspend fun deleteCustomer(id: String) {
        val existing = customerDao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val deleted = existing.copy(
            deleted = true,
            updatedAt = now,
            updatedBy = currentUserEmailProvider()
        )
        customerDao.upsert(deleted)
        SyncOutboxHelper.enqueueShopCustomer(db, deleted)
        prefs.markDataSaved()
        onLocalMutation()
    }
}
