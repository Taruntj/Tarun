package com.busyledger.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CompanyDao {
    @Query("SELECT * FROM companies ORDER BY id ASC")
    fun observeAll(): Flow<List<CompanyEntity>>

    @Query("SELECT * FROM companies WHERE id = :id")
    suspend fun getById(id: Long): CompanyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(company: CompanyEntity): Long

    @Update
    suspend fun update(company: CompanyEntity)

    @Query("SELECT * FROM financial_years WHERE companyId = :companyId ORDER BY startEpoch DESC")
    fun observeFinancialYears(companyId: Long): Flow<List<FinancialYearEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFinancialYear(fy: FinancialYearEntity): Long
}

@Dao
interface PartyDao {
    @Query("SELECT * FROM parties WHERE companyId = :companyId ORDER BY name ASC")
    fun observeByCompany(companyId: Long): Flow<List<PartyEntity>>

    @Query("SELECT * FROM parties WHERE id = :partyId AND companyId = :companyId")
    suspend fun getById(partyId: Long, companyId: Long): PartyEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(party: PartyEntity): Long
}

@Dao
interface ItemDao {
    @Query("SELECT * FROM items WHERE companyId = :companyId ORDER BY name ASC")
    fun observeByCompany(companyId: Long): Flow<List<ItemEntity>>

    @Query("SELECT * FROM items WHERE companyId = :companyId AND currentStock <= reorderLevel")
    fun observeLowStock(companyId: Long): Flow<List<ItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ItemEntity): Long
}

@Dao
interface VoucherDao {
    @Query("SELECT * FROM vouchers WHERE companyId = :companyId AND fyId = :fyId ORDER BY dateEpoch DESC")
    fun observeByCompanyAndFy(companyId: Long, fyId: Long): Flow<List<VoucherEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVoucher(voucher: VoucherEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLines(lines: List<VoucherLineEntity>)

    @Transaction
    suspend fun saveVoucherWithLines(voucher: VoucherEntity, lines: List<VoucherLineEntity>): Long {
        val voucherId = insertVoucher(voucher)
        insertLines(lines.map { it.copy(voucherId = voucherId) })
        return voucherId
    }
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs WHERE companyId = :companyId ORDER BY timestampEpoch DESC LIMIT 200")
    fun observeByCompany(companyId: Long): Flow<List<AuditLogEntity>>

    @Insert
    suspend fun insert(log: AuditLogEntity)
}
