package com.busyledger.app.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.busyledger.app.core.security.SqlCipherKeyProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Database(
    entities = [
        CompanyEntity::class,
        FinancialYearEntity::class,
        AuditLogEntity::class,
        PartyEntity::class,
        ItemEntity::class,
        VoucherEntity::class,
        VoucherLineEntity::class,
        InvoiceTemplateConfigEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun companyDao(): CompanyDao
    abstract fun partyDao(): PartyDao
    abstract fun itemDao(): ItemDao
    abstract fun voucherDao(): VoucherDao
    abstract fun auditLogDao(): AuditLogDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    const val DB_NAME = "busy_ledger_encrypted.db"

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: SqlCipherKeyProvider
    ): AppDatabase {
        System.loadLibrary("sqlcipher")
        val passphrase = keyProvider.getOrCreateDbPassphrase()
        val factory = SupportOpenHelperFactory(passphrase)
        return Room.databaseBuilder(context, AppDatabase::class.java, DB_NAME)
            .openHelperFactory(factory)
            .build()
    }

    @Provides fun provideCompanyDao(db: AppDatabase): CompanyDao = db.companyDao()
    @Provides fun providePartyDao(db: AppDatabase): PartyDao = db.partyDao()
    @Provides fun provideItemDao(db: AppDatabase): ItemDao = db.itemDao()
    @Provides fun provideVoucherDao(db: AppDatabase): VoucherDao = db.voucherDao()
    @Provides fun provideAuditLogDao(db: AppDatabase): AuditLogDao = db.auditLogDao()
}
