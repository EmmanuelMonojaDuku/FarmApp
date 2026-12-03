package com.example.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CustomerAccountEntity
import com.example.data.model.FinancialBudgetEntity
import com.example.data.model.FinancialInvoiceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceAdvancedDao {
    @Query("SELECT * FROM financial_budgets WHERE farmId = :farmId ORDER BY createdAt DESC")
    fun getBudgetsForFarm(farmId: String): Flow<List<FinancialBudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: FinancialBudgetEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBudgets(budgets: List<FinancialBudgetEntity>)

    @Update
    suspend fun updateBudget(budget: FinancialBudgetEntity)

    @Query("DELETE FROM financial_budgets WHERE id = :budgetId")
    suspend fun deleteBudget(budgetId: String)

    @Query("SELECT * FROM financial_invoices WHERE farmId = :farmId ORDER BY dueDate ASC")
    fun getInvoicesForFarm(farmId: String): Flow<List<FinancialInvoiceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertInvoice(invoice: FinancialInvoiceEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInvoices(invoices: List<FinancialInvoiceEntity>)

    @Update
    suspend fun updateInvoice(invoice: FinancialInvoiceEntity)

    @Query("SELECT * FROM customer_accounts WHERE farmId = :farmId ORDER BY name ASC")
    fun getAccountsForFarm(farmId: String): Flow<List<CustomerAccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: CustomerAccountEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccounts(accounts: List<CustomerAccountEntity>)

    @Update
    suspend fun updateAccount(account: CustomerAccountEntity)

    @Query("DELETE FROM customer_accounts WHERE id = :accountId")
    suspend fun deleteAccount(accountId: String)
}
