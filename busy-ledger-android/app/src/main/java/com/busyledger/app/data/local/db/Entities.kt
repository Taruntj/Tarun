package com.busyledger.app.data.local.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "companies")
data class CompanyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val tagline: String = "",
    val address: String = "",
    val stateCode: String = "27",
    val stateName: String = "Maharashtra",
    val phone: String = "",
    val email: String = "",
    val gstin: String = "",
    val pan: String = "",
    val bankName: String = "",
    val bankAccountNo: String = "",
    val ifscCode: String = "",
    val upiId: String = "",
    val termsAndConditions: String = "1. Goods once sold will not be taken back.\n2. Subject to local jurisdiction.",
    val logoPath: String = "",
    val signaturePath: String = "",
    val logoWhitePadding: Boolean = true
)

@Entity(
    tableName = "financial_years",
    foreignKeys = [ForeignKey(entity = CompanyEntity::class, parentColumns = ["id"], childColumns = ["companyId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("companyId")]
)
data class FinancialYearEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val label: String, // e.g., "2026-27"
    val startEpoch: Long,
    val endEpoch: Long,
    val isClosed: Boolean = false,
    val isActive: Boolean = true
)

@Entity(tableName = "audit_logs", indices = [Index("companyId")])
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val userId: String,
    val userName: String,
    val action: String, // CREATE, EDIT, DELETE
    val entityType: String, // VOUCHER, PARTY, ITEM, COMPANY
    val entityId: Long,
    val summary: String,
    val timestampEpoch: Long = System.currentTimeMillis()
)

/**
 * Simple BUSY PC-Style Party Entity:
 * NO KYC workflow, NO verification status, NO Aadhaar/PAN document photo fields.
 * GSTIN, PAN, and Aadhaar are all optional and stored in the SQLCipher-encrypted DB.
 */
@Entity(
    tableName = "parties",
    foreignKeys = [ForeignKey(entity = CompanyEntity::class, parentColumns = ["id"], childColumns = ["companyId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("companyId"), Index("name")]
)
data class PartyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val partyType: String = "CUSTOMER", // CUSTOMER, SUPPLIER, BOTH
    val name: String,
    val alias: String = "",
    val phone: String = "",
    val email: String = "",
    val billingAddress: String = "",
    val shippingAddress: String = "",
    val stateCode: String = "27",
    val stateName: String = "Maharashtra",
    val gstin: String = "",    // Optional (15-char)
    val pan: String = "",      // Optional (10-char)
    val aadhaar: String = "",  // Optional (12-digit)
    val openingBalance: Double = 0.0,
    val openingType: String = "DR", // DR or CR
    val creditLimit: Double = 0.0,
    val creditDays: Int = 30
)

@Entity(
    tableName = "items",
    foreignKeys = [ForeignKey(entity = CompanyEntity::class, parentColumns = ["id"], childColumns = ["companyId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("companyId"), Index("barcode")]
)
data class ItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val name: String,
    val hsnSac: String = "",
    val sku: String = "",
    val barcode: String = "",
    val category: String = "General",
    val baseUnit: String = "PCS",
    val altUnit: String = "BOX",
    val conversionFactor: Double = 1.0,
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val mrp: Double = 0.0,
    val gstRate: Double = 18.0, // 0, 5, 12, 18, 28
    val currentStock: Double = 0.0,
    val reorderLevel: Double = 5.0
)

@Entity(
    tableName = "vouchers",
    foreignKeys = [
        ForeignKey(entity = CompanyEntity::class, parentColumns = ["id"], childColumns = ["companyId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = FinancialYearEntity::class, parentColumns = ["id"], childColumns = ["fyId"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("companyId"), Index("fyId"), Index("partyId")]
)
data class VoucherEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val companyId: Long,
    val fyId: Long,
    val voucherType: String, // SALES, PURCHASE, RECEIPT, PAYMENT, JOURNAL, CONTRA, CREDIT_NOTE, DEBIT_NOTE
    val voucherNo: String,
    val dateEpoch: Long,
    val partyId: Long,
    val partyNameSnapshot: String,
    val taxMode: String = "EXCLUSIVE", // EXCLUSIVE, INCLUSIVE, MRP
    val isInterState: Boolean = false,
    val subtotal: Double = 0.0,
    val discountTotal: Double = 0.0,
    val freightCharges: Double = 0.0,
    val roundOff: Double = 0.0,
    val cgstTotal: Double = 0.0,
    val sgstTotal: Double = 0.0,
    val igstTotal: Double = 0.0,
    val grandTotal: Double = 0.0,
    val receivedAmount: Double = 0.0,
    val salesmanName: String = "",
    val approvalStatus: String = "APPROVED", // APPROVED, PENDING
    val isPdc: Boolean = false,
    val pdcDateEpoch: Long? = null
)

@Entity(
    tableName = "voucher_lines",
    foreignKeys = [ForeignKey(entity = VoucherEntity::class, parentColumns = ["id"], childColumns = ["voucherId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("voucherId")]
)
data class VoucherLineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val voucherId: Long,
    val itemId: Long,
    val itemName: String,
    val hsnSac: String,
    val qty: Double,
    val unit: String,
    val rate: Double,
    val discountPct: Double = 0.0,
    val gstRate: Double = 18.0,
    val taxableValue: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val lineTotal: Double = 0.0
)

@Entity(tableName = "invoice_template_configs")
data class InvoiceTemplateConfigEntity(
    @PrimaryKey val companyId: Long,
    val templateType: String = "CLASSIC", // CLASSIC, MODERN_ZOHO, BOLD_VYAPAR, COMPACT
    val accentHex: String = "#1E3A8A",
    val fontFamily: String = "SANS",
    val showLogo: Boolean = true,
    val showBankDetails: Boolean = true,
    val showUpiQr: Boolean = true,
    val showSignature: Boolean = true,
    val showTerms: Boolean = true,
    val showPartyIdentifiers: Boolean = true
)
