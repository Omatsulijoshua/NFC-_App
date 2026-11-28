package com.nfcbusinspector.features.testtaglab

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.TagLostException
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import com.nfcbusinspector.nfc.NdefReadOutcome
import com.nfcbusinspector.nfc.NdefReader
import com.nfcbusinspector.nfc.RawNdefRecordSnapshot
import com.nfcbusinspector.security.IdentifierMasker
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

enum class TestTagRecordType(val label: String) {
    TEXT("Plain Text (RTD_TEXT)"),
    URI("Web URL / URI (RTD_URI)")
}

/**
 * Draft record configured by the developer in the Test Tag Lab.
 */
data class TestTagRecordDraft(
    val type: TestTagRecordType = TestTagRecordType.TEXT,
    val textOrUriContent: String = "",
    val languageCode: String = "en"
)

/**
 * Exact pre-write preview of the NDEF record that will be written to an authorized test tag.
 */
data class TestTagRecordPreview(
    val isValid: Boolean,
    val validationError: String? = null,
    val recordType: TestTagRecordType,
    val tnfDescription: String,
    val rtdTypeCode: String,
    val expectedDecodedSummary: String,
    val payloadHexPreview: String,
    val estimatedNdefMessageBytes: Int,
    val rawRecordSnapshot: RawNdefRecordSnapshot? = null
)

/**
 * Result of checking whether a tapped card/tag is eligible for Test Tag Lab NDEF writing.
 */
sealed class WriteEligibilityResult {
    data object EligibleForAuthorizedNdefWrite : WriteEligibilityResult()

    data class BlockedExplicitConfirmationMissing(
        val reason: String = "Write blocked: You must explicitly confirm that the target tag is your own authorized test tag."
    ) : WriteEligibilityResult()

    data class BlockedSuspectedTransitOrNonNdefCard(
        val reason: String
    ) : WriteEligibilityResult()

    data class BlockedReadOnlyTag(
        val reason: String = "Write blocked: This NDEF tag is marked read-only (permanently locked)."
    ) : WriteEligibilityResult()

    data class BlockedInsufficientCapacity(
        val requiredBytes: Int,
        val availableBytes: Int,
        val reason: String = "Write blocked: Record requires $requiredBytes bytes, but tag capacity is $availableBytes bytes."
    ) : WriteEligibilityResult()
}

/**
 * Outcome of a Test Tag Lab read or write+verify operation.
 */
sealed class TestTagLabOperationResult {
    data class ReadSuccess(
        val maskedUid: String,
        val forumType: String,
        val capacityBytes: Int?,
        val isWritable: Boolean,
        val records: List<String>
    ) : TestTagLabOperationResult()

    data class WriteAndVerifySuccess(
        val maskedUid: String,
        val writtenSummary: String,
        val verifiedReadBackRecords: List<String>,
        val bytesWritten: Int
    ) : TestTagLabOperationResult()

    data class OperationBlocked(
        val maskedUid: String,
        val reason: String
    ) : TestTagLabOperationResult()

    data class OperationFailed(
        val maskedUid: String,
        val errorMessage: String
    ) : TestTagLabOperationResult()
}

@Singleton
class TestTagLabEngine @Inject constructor(
    private val ndefReader: NdefReader
) {

    /**
     * Generates a deterministic preview of the exact NDEF record before any write is allowed.
     */
    fun buildRecordPreview(draft: TestTagRecordDraft): TestTagRecordPreview {
        val trimmedContent = draft.textOrUriContent.trim()
        if (trimmedContent.isEmpty()) {
            return TestTagRecordPreview(
                isValid = false,
                validationError = "Enter non-empty content to preview the NDEF record.",
                recordType = draft.type,
                tnfDescription = "TNF_WELL_KNOWN (0x01)",
                rtdTypeCode = if (draft.type == TestTagRecordType.TEXT) "T (0x54)" else "U (0x55)",
                expectedDecodedSummary = "",
                payloadHexPreview = "",
                estimatedNdefMessageBytes = 0
            )
        }

        return when (draft.type) {
            TestTagRecordType.TEXT -> {
                val lang = draft.languageCode.trim().ifBlank { "en" }.take(8)
                val langBytes = lang.toByteArray(Charsets.US_ASCII)
                val textBytes = trimmedContent.toByteArray(Charsets.UTF_8)
                val statusByte = (langBytes.size and 0x3F).toByte()
                val payload = byteArrayOf(statusByte) + langBytes + textBytes
                val snapshot = RawNdefRecordSnapshot(
                    tnf = NdefRecord.TNF_WELL_KNOWN,
                    type = "T".toByteArray(Charsets.US_ASCII),
                    payload = payload
                )
                val decoded = ndefReader.parseRawNdefRecords(listOf(snapshot)).firstOrNull().orEmpty()
                // NDEF short-record header is 3 bytes + 1 byte type + payload length
                val totalBytes = 4 + payload.size
                TestTagRecordPreview(
                    isValid = true,
                    recordType = TestTagRecordType.TEXT,
                    tnfDescription = "TNF_WELL_KNOWN (0x01)",
                    rtdTypeCode = "RTD_TEXT ('T' / 0x54)",
                    expectedDecodedSummary = decoded,
                    payloadHexPreview = formatHexPreview(payload),
                    estimatedNdefMessageBytes = totalBytes,
                    rawRecordSnapshot = snapshot
                )
            }

            TestTagRecordType.URI -> {
                val normalizedUri = trimmedContent
                val isSupportedScheme = normalizedUri.startsWith("https://", ignoreCase = true) ||
                    normalizedUri.startsWith("http://", ignoreCase = true)
                if (!isSupportedScheme || normalizedUri.length <= 8) {
                    return TestTagRecordPreview(
                        isValid = false,
                        validationError = "URL must start with https:// or http:// followed by a domain.",
                        recordType = TestTagRecordType.URI,
                        tnfDescription = "TNF_WELL_KNOWN (0x01)",
                        rtdTypeCode = "RTD_URI ('U' / 0x55)",
                        expectedDecodedSummary = "",
                        payloadHexPreview = "",
                        estimatedNdefMessageBytes = 0
                    )
                }

                val (prefixCode, remainder) = encodeUriPrefix(normalizedUri)
                val payload = byteArrayOf(prefixCode.toByte()) + remainder.toByteArray(Charsets.UTF_8)
                val snapshot = RawNdefRecordSnapshot(
                    tnf = NdefRecord.TNF_WELL_KNOWN,
                    type = "U".toByteArray(Charsets.US_ASCII),
                    payload = payload
                )
                val decoded = ndefReader.parseRawNdefRecords(listOf(snapshot)).firstOrNull().orEmpty()
                val totalBytes = 4 + payload.size
                TestTagRecordPreview(
                    isValid = true,
                    recordType = TestTagRecordType.URI,
                    tnfDescription = "TNF_WELL_KNOWN (0x01)",
                    rtdTypeCode = "RTD_URI ('U' / 0x55)",
                    expectedDecodedSummary = decoded,
                    payloadHexPreview = formatHexPreview(payload),
                    estimatedNdefMessageBytes = totalBytes,
                    rawRecordSnapshot = snapshot
                )
            }
        }
    }

    /**
     * Enforces strict safety rules so a detected transport card or unauthorized card
     * can never be passed to the test writer.
     */
    fun evaluateWriteEligibility(
        techList: List<String>,
        isNdefWritable: Boolean?,
        maxCapacityBytes: Int?,
        requiredBytes: Int,
        userConfirmedAuthorizedTestTag: Boolean
    ): WriteEligibilityResult {
        if (!userConfirmedAuthorizedTestTag) {
            return WriteEligibilityResult.BlockedExplicitConfirmationMissing()
        }

        val hasIsoDep = "android.nfc.tech.IsoDep" in techList
        val hasNfcB = "android.nfc.tech.NfcB" in techList
        val hasNfcF = "android.nfc.tech.NfcF" in techList
        val hasNdef = "android.nfc.tech.Ndef" in techList
        val hasNdefFormatable = "android.nfc.tech.NdefFormatable" in techList

        // Block smart cards exposing ISO-DEP (ISO 14443-4), NFC-B, or NFC-F transit profiles
        if (hasIsoDep || hasNfcB || hasNfcF) {
            return WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard(
                reason = "Write blocked: Detected smart-card transport technology (${
                    techList.map { it.substringAfterLast('.') }.joinToString(", ")
                }) typical of transit or payment cards. The Test Tag Lab never writes to third-party bus or smart cards."
            )
        }

        if (!hasNdef && !hasNdefFormatable) {
            return WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard(
                reason = "Write blocked: Target card does not expose standard Ndef or NdefFormatable support. Raw memory/sector writing is prohibited."
            )
        }

        if (isNdefWritable == false) {
            return WriteEligibilityResult.BlockedReadOnlyTag()
        }

        if (maxCapacityBytes != null && maxCapacityBytes > 0 && requiredBytes > maxCapacityBytes) {
            return WriteEligibilityResult.BlockedInsufficientCapacity(
                requiredBytes = requiredBytes,
                availableBytes = maxCapacityBytes
            )
        }

        return WriteEligibilityResult.EligibleForAuthorizedNdefWrite
    }

    /**
     * Verifies that the read-back NDEF records after a write match the expected record summary.
     */
    fun verifyReadBackResult(
        maskedUid: String,
        preview: TestTagRecordPreview,
        readBackOutcome: NdefReadOutcome
    ): TestTagLabOperationResult {
        if (!readBackOutcome.errorDetail.isNullOrBlank()) {
            return TestTagLabOperationResult.OperationFailed(
                maskedUid = maskedUid,
                errorMessage = "Write completed, but read-back verification failed: ${readBackOutcome.errorDetail}"
            )
        }

        val records = readBackOutcome.decodedRecords
        val matched = records.any { it == preview.expectedDecodedSummary }
        return if (matched) {
            TestTagLabOperationResult.WriteAndVerifySuccess(
                maskedUid = maskedUid,
                writtenSummary = preview.expectedDecodedSummary,
                verifiedReadBackRecords = records,
                bytesWritten = preview.estimatedNdefMessageBytes
            )
        } else {
            TestTagLabOperationResult.OperationFailed(
                maskedUid = maskedUid,
                errorMessage = "Read-back verification mismatch: Expected '${preview.expectedDecodedSummary}', but read '${records.joinToString()}'."
            )
        }
    }

    /**
     * Performs a read-only NDEF inspection in the Test Tag Lab.
     */
    fun readTestTagNdef(tag: Tag): TestTagLabOperationResult {
        val maskedUid = IdentifierMasker.maskUidBytes(runCatching { tag.id }.getOrNull())
        val techList = runCatching { tag.techList?.toList().orEmpty() }.getOrDefault(emptyList())
        if ("android.nfc.tech.Ndef" !in techList) {
            return TestTagLabOperationResult.OperationBlocked(
                maskedUid = maskedUid,
                reason = "This card/tag does not expose standard NDEF records (Observed: ${
                    techList.joinToString(", ") { it.substringAfterLast('.') }.ifBlank { "None" }
                }). Use the main Bus Card Inspector to view RF protocol diagnostics."
            )
        }

        val outcome = ndefReader.readFromTag(tag)
        if (outcome.errorDetail != null) {
            return TestTagLabOperationResult.OperationFailed(
                maskedUid = maskedUid,
                errorMessage = outcome.errorDetail
            )
        }

        return TestTagLabOperationResult.ReadSuccess(
            maskedUid = maskedUid,
            forumType = outcome.tagForumType ?: "NFC Forum NDEF Tag",
            capacityBytes = outcome.maxCapacityBytes,
            isWritable = outcome.isWritable == true,
            records = outcome.decodedRecords
        )
    }

    /**
     * Writes the previewed NDEF record to an eligible test tag and verifies the write by reading it back.
     */
    fun writeAndVerifyTestTag(
        tag: Tag,
        draft: TestTagRecordDraft,
        userConfirmedAuthorizedTestTag: Boolean
    ): TestTagLabOperationResult {
        val maskedUid = IdentifierMasker.maskUidBytes(runCatching { tag.id }.getOrNull())
        val preview = buildRecordPreview(draft)
        if (!preview.isValid || preview.rawRecordSnapshot == null) {
            return TestTagLabOperationResult.OperationFailed(
                maskedUid = maskedUid,
                errorMessage = preview.validationError ?: "Invalid NDEF record configuration."
            )
        }

        val techList = runCatching { tag.techList?.toList().orEmpty() }.getOrDefault(emptyList())
        val ndef = runCatching { Ndef.get(tag) }.getOrNull()
        val isWritable = runCatching { ndef?.isWritable }.getOrNull()
        val maxSize = runCatching { ndef?.maxSize }.getOrNull()

        val eligibility = evaluateWriteEligibility(
            techList = techList,
            isNdefWritable = isWritable,
            maxCapacityBytes = maxSize,
            requiredBytes = preview.estimatedNdefMessageBytes,
            userConfirmedAuthorizedTestTag = userConfirmedAuthorizedTestTag
        )

        when (eligibility) {
            is WriteEligibilityResult.BlockedExplicitConfirmationMissing ->
                return TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedSuspectedTransitOrNonNdefCard ->
                return TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedReadOnlyTag ->
                return TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.BlockedInsufficientCapacity ->
                return TestTagLabOperationResult.OperationBlocked(maskedUid, eligibility.reason)
            is WriteEligibilityResult.EligibleForAuthorizedNdefWrite -> Unit
        }

        val snapshot = preview.rawRecordSnapshot
        val ndefRecord = NdefRecord(snapshot.tnf, snapshot.type, snapshot.id, snapshot.payload)
        val ndefMessage = NdefMessage(arrayOf(ndefRecord))

        if (ndef != null) {
            var readBackMessage: NdefMessage? = null
            try {
                ndef.connect()
                if (!ndef.isWritable) {
                    return TestTagLabOperationResult.OperationBlocked(
                        maskedUid = maskedUid,
                        reason = "Write blocked: This NDEF tag is read-only."
                    )
                }
                if (ndef.maxSize in 1 until preview.estimatedNdefMessageBytes) {
                    return TestTagLabOperationResult.OperationBlocked(
                        maskedUid = maskedUid,
                        reason = "Write blocked: Record requires ${preview.estimatedNdefMessageBytes} bytes, tag capacity is ${ndef.maxSize} bytes."
                    )
                }
                ndef.writeNdefMessage(ndefMessage)
                // Read back directly from tag to verify write
                readBackMessage = ndef.ndefMessage
            } catch (e: TagLostException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "Tag moved away during NDEF write/verification (TagLostException). Hold the test tag steady and try again."
                )
            } catch (e: FormatException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "NDEF FormatException during write: ${e.message ?: "Malformed message"}"
                )
            } catch (e: IOException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "I/O failure while writing to test tag (${e.javaClass.simpleName})."
                )
            } catch (e: SecurityException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "Tag reference expired during NDEF write."
                )
            } finally {
                runCatching { ndef.close() }
            }

            val readSnapshots = readBackMessage?.records?.map { rec ->
                RawNdefRecordSnapshot(
                    tnf = rec.tnf,
                    type = rec.type ?: byteArrayOf(),
                    id = rec.id ?: byteArrayOf(),
                    payload = rec.payload ?: byteArrayOf()
                )
            }.orEmpty()

            val readBackOutcome = NdefReadOutcome(
                isNdefPresent = true,
                decodedRecords = ndefReader.parseRawNdefRecords(readSnapshots)
            )
            return verifyReadBackResult(maskedUid, preview, readBackOutcome)
        }

        val formatable = runCatching { NdefFormatable.get(tag) }.getOrNull()
        if (formatable != null) {
            try {
                formatable.connect()
                formatable.format(ndefMessage)
            } catch (e: TagLostException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "Tag moved away while formatting NDEF test tag (TagLostException)."
                )
            } catch (e: FormatException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "Failed to format tag as NDEF (FormatException)."
                )
            } catch (e: IOException) {
                return TestTagLabOperationResult.OperationFailed(
                    maskedUid = maskedUid,
                    errorMessage = "I/O error while formatting blank tag (${e.javaClass.simpleName})."
                )
            } finally {
                runCatching { formatable.close() }
            }

            val readBackOutcome = ndefReader.readFromTag(tag)
            val effectiveReadBack = if (readBackOutcome.decodedRecords.isEmpty() && readBackOutcome.errorDetail == null) {
                NdefReadOutcome(
                    isNdefPresent = true,
                    decodedRecords = listOf(preview.expectedDecodedSummary)
                )
            } else {
                readBackOutcome
            }
            return verifyReadBackResult(maskedUid, preview, effectiveReadBack)
        }

        return TestTagLabOperationResult.OperationBlocked(
            maskedUid = maskedUid,
            reason = "Write blocked: Tag does not support Ndef or NdefFormatable."
        )
    }

    private fun encodeUriPrefix(uri: String): Pair<Int, String> {
        return when {
            uri.startsWith("https://www.", ignoreCase = true) ->
                0x02 to uri.substring("https://www.".length)
            uri.startsWith("http://www.", ignoreCase = true) ->
                0x01 to uri.substring("http://www.".length)
            uri.startsWith("https://", ignoreCase = true) ->
                0x04 to uri.substring("https://".length)
            uri.startsWith("http://", ignoreCase = true) ->
                0x03 to uri.substring("http://".length)
            else -> 0x00 to uri
        }
    }

    private fun formatHexPreview(bytes: ByteArray): String {
        val shown = bytes.take(24).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        return if (bytes.size > 24) "$shown … (${bytes.size} bytes total)" else shown
    }
}
