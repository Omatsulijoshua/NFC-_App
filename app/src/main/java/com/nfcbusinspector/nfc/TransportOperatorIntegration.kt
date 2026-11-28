package com.nfcbusinspector.nfc

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Represents the configuration & authorization status of a transport-operator integration.
 */
sealed class OperatorIntegrationStatus {
    data class NotConfigured(
        val reason: String =
            "No transport operator has supplied written authorization, official card specification/SDK, " +
                "or sandbox API credentials. Live operator commands and top-up workflows remain disabled."
    ) : OperatorIntegrationStatus()

    data class SandboxConfigured(
        val operatorName: String,
        val authorizationReferenceId: String,
        val isServerAuthoritative: Boolean
    ) : OperatorIntegrationStatus()
}

/**
 * Request model for an authorized server-backed top-up or balance inquiry.
 * Requires an idempotency key and server-issued authorization token.
 */
data class AuthorizedOperatorRequest(
    val idempotencyKey: String,
    val serverAuthorizationToken: String,
    val maskedCardReference: String
)

/**
 * Audit trail entry for an authorized operator operation (never logs raw UIDs, APDUs, or keys).
 */
data class OperatorAuditLogEntry(
    val timestampMillis: Long,
    val idempotencyKey: String,
    val action: String,
    val outcome: String
)

sealed class OperatorIntegrationResult {
    data class BlockedMissingOperatorAuthorization(
        val reason: String
    ) : OperatorIntegrationResult()

    data class Failure(
        val idempotencyKey: String,
        val safeMessage: String
    ) : OperatorIntegrationResult()
}

/**
 * Phase 6 boundary interface for future authorized transport-operator integration.
 *
 * Security & compliance contract:
 * - Must NEVER be implemented with guessed keys, reverse-engineered APDUs, or replayed transactions.
 * - Must only execute documented operator SDK/API flows after written operator authorization is provided.
 * - All issuer secrets must remain server-side or inside hardware-backed Android Keystore (never in source code).
 */
interface TransportOperatorIntegration {
    fun getIntegrationStatus(): OperatorIntegrationStatus
    suspend fun requestAuthorizedBalanceInquiry(request: AuthorizedOperatorRequest): OperatorIntegrationResult
    suspend fun requestAuthorizedSandboxTopUp(request: AuthorizedOperatorRequest): OperatorIntegrationResult
    fun getAuditTrail(): List<OperatorAuditLogEntry>
}

/**
 * Default safe implementation when no written transport-operator authorization or SDK is present.
 * Explicitly blocks all operator commands and documents why Phase 6 live operations are disabled.
 */
@Singleton
class UnconfiguredTransportOperatorIntegration @Inject constructor() : TransportOperatorIntegration {

    private val auditLog = mutableListOf<OperatorAuditLogEntry>()

    override fun getIntegrationStatus(): OperatorIntegrationStatus {
        return OperatorIntegrationStatus.NotConfigured()
    }

    override suspend fun requestAuthorizedBalanceInquiry(
        request: AuthorizedOperatorRequest
    ): OperatorIntegrationResult {
        val status = OperatorIntegrationStatus.NotConfigured()
        recordAudit(
            idempotencyKey = request.idempotencyKey,
            action = "BALANCE_INQUIRY",
            outcome = "BLOCKED_NO_OPERATOR_AUTHORIZATION"
        )
        return OperatorIntegrationResult.BlockedMissingOperatorAuthorization(status.reason)
    }

    override suspend fun requestAuthorizedSandboxTopUp(
        request: AuthorizedOperatorRequest
    ): OperatorIntegrationResult {
        val status = OperatorIntegrationStatus.NotConfigured()
        recordAudit(
            idempotencyKey = request.idempotencyKey,
            action = "SANDBOX_TOP_UP",
            outcome = "BLOCKED_NO_OPERATOR_AUTHORIZATION"
        )
        return OperatorIntegrationResult.BlockedMissingOperatorAuthorization(status.reason)
    }

    override fun getAuditTrail(): List<OperatorAuditLogEntry> = auditLog.toList()

    private fun recordAudit(idempotencyKey: String, action: String, outcome: String) {
        auditLog.add(
            OperatorAuditLogEntry(
                timestampMillis = System.currentTimeMillis(),
                idempotencyKey = idempotencyKey,
                action = action,
                outcome = outcome
            )
        )
    }
}
