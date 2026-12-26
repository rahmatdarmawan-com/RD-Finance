package com.example.core.network

/**
 * Interface-only contracts prepared for future optional integrations (M2 Google Drive & M5 Gemini Worker).
 * M0/M1 contains ZERO network requests, ZERO Google/AI SDK calls, and ZERO embedded secrets.
 */
sealed class GatewayResult<out T> {
    data class Available<T>(val data: T) : GatewayResult<T>()
    data class NotAvailable(val milestone: String, val reason: String) : GatewayResult<Nothing>()
}

/** Future M2: Optional private appDataFolder backup via Credential Manager + AuthorizationClient. */
interface DriveBackupGateway {
    val isEnabled: Boolean
    suspend fun uploadEncryptedBackup(fileName: String, encryptedBytes: ByteArray): GatewayResult<String>
    suspend fun listBackups(): GatewayResult<List<String>>
    suspend fun downloadBackup(fileId: String): GatewayResult<ByteArray>
}

class DisabledDriveBackupGateway : DriveBackupGateway {
    override val isEnabled: Boolean = false

    override suspend fun uploadEncryptedBackup(fileName: String, encryptedBytes: ByteArray): GatewayResult<String> =
        GatewayResult.NotAvailable("cloud_backup", "Backup otomatis Google Drive belum tersedia. Gunakan backup manual terlebih dahulu.")

    override suspend fun listBackups(): GatewayResult<List<String>> =
        GatewayResult.NotAvailable("cloud_backup", "Backup otomatis Google Drive belum tersedia. Gunakan backup manual terlebih dahulu.")

    override suspend fun downloadBackup(fileId: String): GatewayResult<ByteArray> =
        GatewayResult.NotAvailable("cloud_backup", "Backup otomatis Google Drive belum tersedia. Gunakan backup manual terlebih dahulu.")
}

/** Contract DTOs matching RD Finance Master Blueprint V1.0 Section 07 (Cloudflare Worker proxy). */
data class AiGatewayRequest(
    val requestId: String,
    val schemaVersion: String = "1.0",
    val locale: String = "id-ID",
    val purpose: String,
    val minimalRedactedPayloadJson: String
)

data class AiTransactionDraftDto(
    val type: String,
    val amountMinor: Long?,
    val currency: String = "IDR",
    val occurredAtIso: String?,
    val merchant: String?,
    val categoryHint: String?,
    val accountHint: String?
)

data class AiGatewayResponse(
    val requestId: String,
    val schemaVersion: String,
    val status: String,
    val resultSummary: String?,
    val drafts: List<AiTransactionDraftDto> = emptyList(),
    val warnings: List<String> = emptyList(),
    val missingFields: List<String> = emptyList()
)

/** Future M5: Optional Gemini API proxy through authenticated Worker (never direct secret in APK). */
interface GeminiAssistantGateway {
    val isEnabled: Boolean
    suspend fun requestInsight(request: AiGatewayRequest): GatewayResult<AiGatewayResponse>
    suspend fun parseTransactions(request: AiGatewayRequest): GatewayResult<AiGatewayResponse>
}

class DisabledGeminiAssistantGateway : GeminiAssistantGateway {
    override val isEnabled: Boolean = false

    override suspend fun requestInsight(request: AiGatewayRequest): GatewayResult<AiGatewayResponse> =
        GatewayResult.NotAvailable("assistant", "Layanan asisten belum tersedia saat ini.")

    override suspend fun parseTransactions(request: AiGatewayRequest): GatewayResult<AiGatewayResponse> =
        GatewayResult.NotAvailable("assistant", "Layanan pencatatan cepat belum tersedia saat ini.")
}
