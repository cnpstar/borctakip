package com.example.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class VaultCategory(
    val titleTr: String,
    val shortTitleTr: String,
    val primaryLabelTr: String,
    val secondaryLabelTr: String,
    val primaryPlaceholderTr: String,
    val secondaryPlaceholderTr: String,
) {
    IBAN_BANK(
        titleTr = "IBAN & Banka Hesabı",
        shortTitleTr = "IBAN",
        primaryLabelTr = "IBAN Numarası",
        secondaryLabelTr = "Hesap Sahibi / Şube / Para Birimi",
        primaryPlaceholderTr = "TR00 0000 0000 0000 0000 0000 00",
        secondaryPlaceholderTr = "Örn: Ad Soyad · Kadıköy Şb. · TRY",
    ),
    CUSTOMER_NUMBER(
        titleTr = "Banka Müşteri Numarası",
        shortTitleTr = "Müşteri No",
        primaryLabelTr = "Müşteri / Hesap Numarası",
        secondaryLabelTr = "Şube / Ek Hesap Bilgisi",
        primaryPlaceholderTr = "Örn: 12345678",
        secondaryPlaceholderTr = "Örn: Merkez Şubesi · Vadesiz",
    ),
    INSURANCE_POLICY(
        titleTr = "Sigorta Poliçesi",
        shortTitleTr = "Poliçe",
        primaryLabelTr = "Poliçe Numarası",
        secondaryLabelTr = "Acente / Plaka / Adres Kodu",
        primaryPlaceholderTr = "Örn: 2026-987654321",
        secondaryPlaceholderTr = "Örn: 34 ABC 123 · DASK UAVT Kodu",
    ),
    UTILITY_SUBSCRIBER(
        titleTr = "Tesisat & Abone Numarası",
        shortTitleTr = "Abone No",
        primaryLabelTr = "Tesisat / Sözleşme / Abone No",
        secondaryLabelTr = "Hizmet Türü & Adres Notu",
        primaryPlaceholderTr = "Örn: 4001234567",
        secondaryPlaceholderTr = "Örn: Elektrik · Ev Sayacı",
    ),
    VEHICLE_TAX_OFFICIAL(
        titleTr = "Araç / Vergi / Resmi Referans",
        shortTitleTr = "Resmi Ref.",
        primaryLabelTr = "Sicil / Vergi / Plaka / Referans No",
        secondaryLabelTr = "Kurum / Daire / Ek Bilgi",
        primaryPlaceholderTr = "Örn: Vergi No veya Belediye Sicil No",
        secondaryPlaceholderTr = "Örn: Vergi Dairesi / Tapu Parsel",
    ),
    OTHER(
        titleTr = "Diğer Finansal Referans",
        shortTitleTr = "Diğer",
        primaryLabelTr = "Referans / Numara",
        secondaryLabelTr = "Ek Bilgi",
        primaryPlaceholderTr = "Örn: Referans numarası",
        secondaryPlaceholderTr = "Opsiyonel detay",
    );

    companion object {
        fun fromNameSafe(name: String): VaultCategory =
            entries.firstOrNull { it.name == name } ?: OTHER
    }
}

@Entity(
    tableName = "vault_items",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedDebtId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = AnnualExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedAnnualExpenseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["linkedDebtId"]),
        Index(value = ["linkedAnnualExpenseId"]),
        Index(value = ["category"]),
    ],
)
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val category: VaultCategory = VaultCategory.IBAN_BANK,
    val institution: String = "",
    val encryptedPrimaryValue: String,
    val encryptedSecondaryValue: String = "",
    val maskedPreview: String = "",
    val encryptedNotes: String = "",
    val linkedDebtId: Long? = null,
    val linkedAnnualExpenseId: Long? = null,
    val isFavorite: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)

/**
 * Transient, in-memory decrypted representation of a VaultItemEntity.
 * Never persisted in plaintext to Room, logs, or Gemini AI payloads.
 */
data class DecryptedVaultItem(
    val id: Long,
    val title: String,
    val category: VaultCategory,
    val institution: String,
    val primaryValue: String,
    val secondaryValue: String,
    val maskedPreview: String,
    val notes: String,
    val linkedDebtId: Long?,
    val linkedAnnualExpenseId: Long?,
    val isFavorite: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)

/**
 * Portable backup DTO used EXCLUSIVELY inside password-protected .vpbackup archives.
 * Uses list indices (debtIndex / annualExpenseIndex) instead of raw database row IDs so
 * foreign links are faithfully remapped on restore to any new device.
 */
data class BackupVaultItem(
    val title: String,
    val category: VaultCategory,
    val institution: String,
    val primaryValue: String,
    val secondaryValue: String,
    val maskedPreview: String,
    val notes: String,
    val linkedDebtIndex: Int? = null,
    val linkedAnnualExpenseIndex: Int? = null,
    val isFavorite: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis(),
)
