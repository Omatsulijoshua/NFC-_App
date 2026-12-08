package com.nfctagworkbench.diagnostic

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import org.junit.jupiter.params.provider.ValueSource
import java.io.File

class DiagnosticSchemaContractTest {

    private fun resolveFixturesDir(): File {
        var dir: File? = File(System.getProperty("user.dir")).absoluteFile
        while (dir != null) {
            val candidate = File(dir, "shared-contracts/diagnostic-schema/fixtures")
            if (candidate.isDirectory) return candidate
            dir = dir.parentFile
        }
        error("Could not locate shared-contracts/diagnostic-schema/fixtures.")
    }

    private fun readFixture(name: String): String = File(resolveFixturesDir(), name).readText(Charsets.UTF_8)

    @ParameterizedTest
    @ValueSource(
        strings = [
            "android_iso14443a_readonly_tag.json",
            "windows_acr1552u_mock_pcsc_readonly.json",
            "android_blank_test_tag_ndef_readable.json"
        ]
    )
    fun validFixturesDeserializeValidateAndRoundTrip(fixtureName: String) {
        val rawJson = readFixture(fixtureName)
        val (report, validation) = DiagnosticReportSerializer.deserializeAndValidate(rawJson)

        assertTrue(validation.isValid) {
            validation.issues.joinToString("; ") { "${it.field}:${it.code}" }
        }
        assertEquals(DiagnosticSchemaConstants.CURRENT_SCHEMA_VERSION, report.schemaVersion)
        assertEquals(DiagnosticSchemaConstants.REPORT_TYPE, report.reportType)
        assertFalse(report.card.rawUidIncluded)
        assertNull(report.card.rawUid)

        val reserialized = DiagnosticReportSerializer.serialize(report)
        assertEquals(Json.parseToJsonElement(rawJson), Json.parseToJsonElement(reserialized))
    }

    @Test
    fun androidIso14443AFixturePreservesObservedPublicMetadata() {
        val report = DiagnosticReportSerializer.deserialize(readFixture("android_iso14443a_readonly_tag.json"))

        assertEquals("android", report.platform)
        assertEquals("SM-G950F", report.host.deviceModel)
        assertEquals(28, report.host.apiLevel)
        assertEquals("C2:A6:••:••", report.card.uidMasked)
        assertEquals(4, report.card.uidByteLength)
        assertEquals("0x0400", report.card.publicMetadata.atqaHex)
        assertEquals("0x08", report.card.publicMetadata.sakHex)
        assertEquals(1024, report.card.publicMetadata.reportedMemoryBytes)
        assertEquals(16, report.card.publicMetadata.reportedSectorCount)
        assertEquals("ndef_formatable_no_public_ndef", report.ndef.status)
        assertFalse(report.compatibilityAssessment.writeEligibleInTestLab)
        assertFalse(report.compatibilityAssessment.protectedContentAccessible)
        assertEquals("Reference ISO 14443-A Tag", report.card.userCardLabel)
    }

    @Test
    fun invalidRawUidFixtureFailsPrivacyValidation() {
        val (_, validation) = DiagnosticReportSerializer.deserializeAndValidate(
            readFixture("invalid_raw_uid_privacy_violation.json")
        )
        assertFalse(validation.isValid)
        assertTrue(validation.issues.any { it.code == "PRIVACY_RAW_UID_LEAK" })
        assertTrue(validation.issues.any { it.code == "PRIVACY_DEFAULT_VIOLATION" })
    }

    @Test
    fun invalidSchemaVersionFixtureFailsValidation() {
        val (_, validation) = DiagnosticReportSerializer.deserializeAndValidate(
            readFixture("invalid_unsupported_schema_version.json")
        )
        assertFalse(validation.isValid)
        assertTrue(validation.issues.any { it.code == "UNSUPPORTED_SCHEMA_VERSION" })
    }

    @Test
    fun invalidForbiddenMetadataFixtureRejectsBalanceKeysAndPii() {
        val (_, validation) = DiagnosticReportSerializer.deserializeAndValidate(
            readFixture("invalid_forbidden_metadata_keys.json")
        )
        assertFalse(validation.isValid)
        assertEquals(3, validation.issues.count { it.code == "FORBIDDEN_METADATA_KEY" })
    }

    @Test
    fun serializerRefusesToSerializeRawUidUnderDefaultPrivacy() {
        val base = DiagnosticReportSerializer.deserialize(readFixture("android_iso14443a_readonly_tag.json"))
        val leaky = base.copy(card = base.card.copy(rawUidIncluded = true, rawUid = "C2:A6:1F:8B"))
        assertThrows(IllegalStateException::class.java) {
            DiagnosticReportSerializer.serialize(leaky)
        }
    }

    @Test
    fun validatorRejectsProtectedAccessOrWriteInReadOnlyMode() {
        val base = DiagnosticReportSerializer.deserialize(readFixture("android_iso14443a_readonly_tag.json"))
        val unsafe = base.copy(
            readOperationsPerformed = listOf(
                DocumentedReadOperation(
                    operationId = "forbidden_op",
                    description = "Unauthorized test",
                    standardOrApi = "test",
                    succeeded = false,
                    protectedAccessAttempted = true,
                    writeAttempted = true
                )
            )
        )
        val validation = DiagnosticReportValidator.validate(unsafe)
        assertFalse(validation.isValid)
        assertTrue(validation.issues.any { it.code == "SECURITY_PROTECTED_ACCESS_FORBIDDEN" })
        assertTrue(validation.issues.any { it.code == "SECURITY_WRITE_FORBIDDEN" })
    }

    @Test
    fun deserializerRejectsUnknownProperties() {
        val raw = readFixture("android_iso14443a_readonly_tag.json")
        val mutated = JsonObject(
            (Json.parseToJsonElement(raw) as JsonObject) + ("unexpectedField" to JsonPrimitive("drift"))
        ).toString()
        assertThrows(SerializationException::class.java) {
            DiagnosticReportSerializer.deserialize(mutated)
        }
    }

    @ParameterizedTest
    @CsvSource(
        "C2A61F8B, C2:A6:••:••",
        "04:A1:B2:C3:D4:E5:F6, 04:A1:••:••:••:••:••",
        "AA:BB, AA:••",
        "AA, ••"
    )
    fun uidMaskerMasksTrailingBytesConsistently(inputHex: String, expectedMasked: String) {
        val masked = UidMasker.maskHex(inputHex)
        assertEquals(expectedMasked, masked)
        assertTrue(UidMasker.isProperlyMasked(masked))
    }

    @Test
    fun uidMaskerRejectsUnmaskedUid() {
        assertFalse(UidMasker.isProperlyMasked("C2:A6:1F:8B", 4))
        assertTrue(UidMasker.isProperlyMasked("C2:A6:••:••", 4))
    }

    @Test
    fun textFormatterProducesReadableSummaryWithoutRawUid() {
        val report = DiagnosticReportSerializer.deserialize(readFixture("android_blank_test_tag_ndef_readable.json"))
        val text = DiagnosticTextFormatter.formatReadableText(report)
        assertTrue(text.contains("NFC TAG WORKBENCH"))
        assertTrue(text.contains("04:A1:••:••:••:••:••"))
        assertTrue(text.contains("Workbench NDEF Test Tag"))
    }
}
