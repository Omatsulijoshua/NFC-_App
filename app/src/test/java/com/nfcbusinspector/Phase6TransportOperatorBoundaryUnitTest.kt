package com.nfcbusinspector

import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.nfc.AuthorizedOperatorRequest
import com.nfcbusinspector.nfc.OperatorIntegrationResult
import com.nfcbusinspector.nfc.OperatorIntegrationStatus
import com.nfcbusinspector.nfc.UnconfiguredTransportOperatorIntegration
import kotlinx.coroutines.test.runTest
import org.junit.Test

class Phase6TransportOperatorBoundaryUnitTest {

    @Test
    fun `UnconfiguredTransportOperatorIntegration reports NotConfigured and blocks unauthorized operations`() = runTest {
        val integration = UnconfiguredTransportOperatorIntegration()

        val status = integration.getIntegrationStatus()
        assertThat(status).isInstanceOf(OperatorIntegrationStatus.NotConfigured::class.java)
        assertThat((status as OperatorIntegrationStatus.NotConfigured).reason)
            .contains("No transport operator has supplied written authorization")

        val request = AuthorizedOperatorRequest(
            idempotencyKey = "idem-001",
            serverAuthorizationToken = "sandbox-token",
            maskedCardReference = "04:A2:••:••"
        )

        val balanceResult = integration.requestAuthorizedBalanceInquiry(request)
        assertThat(balanceResult)
            .isInstanceOf(OperatorIntegrationResult.BlockedMissingOperatorAuthorization::class.java)

        val topUpResult = integration.requestAuthorizedSandboxTopUp(request)
        assertThat(topUpResult)
            .isInstanceOf(OperatorIntegrationResult.BlockedMissingOperatorAuthorization::class.java)

        val auditTrail = integration.getAuditTrail()
        assertThat(auditTrail).hasSize(2)
        assertThat(auditTrail[0].action).isEqualTo("BALANCE_INQUIRY")
        assertThat(auditTrail[0].outcome).isEqualTo("BLOCKED_NO_OPERATOR_AUTHORIZATION")
        assertThat(auditTrail[1].action).isEqualTo("SANDBOX_TOP_UP")
        assertThat(auditTrail[1].outcome).isEqualTo("BLOCKED_NO_OPERATOR_AUTHORIZATION")
    }
}
