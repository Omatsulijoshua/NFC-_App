package com.nfctagworkbench.app.nfc

import android.nfc.FormatException
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.Tag
import android.nfc.tech.IsoDep
import android.nfc.tech.MifareClassic
import android.nfc.tech.MifareUltralight
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.nfc.tech.NfcA
import android.nfc.tech.NfcB
import android.nfc.tech.NfcF
import android.nfc.tech.NfcV
import android.os.Build
import com.nfctagworkbench.app.BuildConfig
import com.nfctagworkbench.diagnostic.AuthorizationContext
import com.nfctagworkbench.diagnostic.CompatibilityAssessment
import com.nfctagworkbench.diagnostic.DecodedNdefContent
import com.nfctagworkbench.diagnostic.DiagnosticNotice
import com.nfctagworkbench.diagnostic.DiagnosticReport
import com.nfctagworkbench.diagnostic.DiagnosticSchemaConstants
import com.nfctagworkbench.diagnostic.DocumentedReadOperation
import com.nfctagworkbench.diagnostic.HostDetails
import com.nfctagworkbench.diagnostic.NdefInspectionResult
import com.nfctagworkbench.diagnostic.NdefPayloadCodec
import com.nfctagworkbench.diagnostic.NdefRecordSummary
import com.nfctagworkbench.diagnostic.NfcAvailabilityState
import com.nfctagworkbench.diagnostic.ObservedCardDetails
import com.nfctagworkbench.diagnostic.ObservedPublicMetadata
import com.nfctagworkbench.diagnostic.ReaderDetails
import com.nfctagworkbench.diagnostic.UidMasker
import com.nfctagworkbench.diagnostic.WritableNdefDraft
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.UUID

data class DecodedRecordUi(
    val index: Int,
    val tnfName: String,
    val typeString: String,
    val payloadByteLength: Int,
    val decoded: DecodedNdefContent
)

data class TagInspectionSnapshot(
    val report: DiagnosticReport,
    val sessionRawUid: String?,
    val decodedRecords: List<DecodedRecordUi>,
    val canMakeReadOnly: Boolean,
    val usedNdefBytes: Int
)

sealed interface TagOperationOutcome {
    data class Success(
        val title: String,
        val detail: String,
        val snapshot: TagInspectionSnapshot
    ) : TagOperationOutcome

    data class Failure(
        val title: String,
        val message: String,
        val snapshot: TagInspectionSnapshot? = null
    ) : TagOperationOutcome
}

object NfcTagEngine {

    fun readTag(tag: Tag): TagOperationOutcome {
        return try {
            val snapshot = inspectTag(
                tag = tag,
                mode = "read_only_inspection",
                extraOperations = emptyList(),
                extraNotices = emptyList()
            )
            TagOperationOutcome.Success(
                title = "Tag Read Successfully",
                detail = snapshot.report.compatibilityAssessment.summary,
                snapshot = snapshot
            )
        } catch (e: IOException) {
            TagOperationOutcome.Failure(
                title = "Tag Lost During Read",
                message = "Keep the tag steady against the back of your device until reading finishes. (${e.message ?: "I/O error"})"
            )
        } catch (e: Exception) {
            TagOperationOutcome.Failure(
                title = "Read Failed",
                message = e.message ?: "Unexpected error while inspecting NFC tag."
            )
        }
    }

    fun writeTag(tag: Tag, drafts: List<WritableNdefDraft>): TagOperationOutcome {
        if (drafts.isEmpty()) {
            return TagOperationOutcome.Failure(
                title = "Nothing to Write",
                message = "Add at least one NDEF record before arming Write Mode."
            )
        }

        val ndefRecords = drafts.map { draft ->
            val encoded = NdefPayloadCodec.encode(draft)
            NdefRecord(encoded.tnfCode, encoded.typeBytes, encoded.idBytes, encoded.payloadBytes)
        }.toTypedArray()
        val messageToWrite = NdefMessage(ndefRecords)
        val requiredBytes = messageToWrite.toByteArray().size
        val ops = mutableListOf<DocumentedReadOperation>()

        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.use { tech ->
                    tech.connect()
                    if (!tech.isWritable) {
                        return TagOperationOutcome.Failure(
                            title = "Tag Is Read-Only",
                            message = "This tag is permanently locked or read-only and cannot be written to."
                        )
                    }
                    if (tech.maxSize in 1 until requiredBytes) {
                        return TagOperationOutcome.Failure(
                            title = "Message Too Large for Tag",
                            message = "Message requires $requiredBytes bytes, but this tag only holds ${tech.maxSize} bytes."
                        )
                    }
                    tech.writeNdefMessage(messageToWrite)
                    ops += DocumentedReadOperation(
                        operationId = "android_ndef_write",
                        description = "Wrote ${ndefRecords.size} standard NDEF record(s) ($requiredBytes bytes).",
                        standardOrApi = "android.nfc.tech.Ndef.writeNdefMessage",
                        succeeded = true,
                        protectedAccessAttempted = false,
                        writeAttempted = true
                    )

                    // Immediate read-back verification
                    val verifiedMessage = tech.ndefMessage
                    val verifiedBytes = verifiedMessage?.toByteArray()
                    val matched = verifiedBytes != null && verifiedBytes.contentEquals(messageToWrite.toByteArray())
                    ops += DocumentedReadOperation(
                        operationId = "android_ndef_readback_verify",
                        description = if (matched) {
                            "Read back NDEF message and verified exact byte-for-byte match."
                        } else {
                            "Read back NDEF message after write; payload differed from expected bytes."
                        },
                        standardOrApi = "android.nfc.tech.Ndef.getNdefMessage",
                        succeeded = matched,
                        protectedAccessAttempted = false,
                        writeAttempted = false
                    )
                    if (!matched) {
                        return TagOperationOutcome.Failure(
                            title = "Write Verification Mismatch",
                            message = "Data was written, but read-back verification did not match. Keep the tag steady and try again."
                        )
                    }
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return TagOperationOutcome.Failure(
                        title = "Tag Does Not Support NDEF Writes",
                        message = "This tag does not expose a standard writable NDEF or NdefFormatable interface."
                    )
                formatable.use { tech ->
                    tech.connect()
                    tech.format(messageToWrite)
                    ops += DocumentedReadOperation(
                        operationId = "android_ndef_format_and_write",
                        description = "Formatted blank NdefFormatable tag and wrote ${ndefRecords.size} NDEF record(s) ($requiredBytes bytes).",
                        standardOrApi = "android.nfc.tech.NdefFormatable.format",
                        succeeded = true,
                        protectedAccessAttempted = false,
                        writeAttempted = true
                    )
                }
            }

            val verifiedSnapshot = inspectTag(
                tag = tag,
                mode = "ndef_write_verified",
                extraOperations = ops,
                extraNotices = emptyList()
            )
            TagOperationOutcome.Success(
                title = "Write Verified",
                detail = "Wrote ${ndefRecords.size} record(s) ($requiredBytes bytes) and verified via read-back.",
                snapshot = verifiedSnapshot
            )
        } catch (e: FormatException) {
            TagOperationOutcome.Failure("NDEF Format Error", e.message ?: "Invalid NDEF format for this tag.")
        } catch (e: IOException) {
            TagOperationOutcome.Failure(
                title = "Tag Lost During Write",
                message = "Hold the tag steady until the write finishes. (${e.message ?: "I/O error"})"
            )
        } catch (e: Exception) {
            TagOperationOutcome.Failure("Write Failed", e.message ?: "Unable to write to this NFC tag.")
        }
    }

    fun clearTag(tag: Tag): TagOperationOutcome {
        val emptyRecordData = NdefPayloadCodec.encodeEmptyEraseRecord()
        val emptyMessage = NdefMessage(
            arrayOf(
                NdefRecord(
                    emptyRecordData.tnfCode,
                    emptyRecordData.typeBytes,
                    emptyRecordData.idBytes,
                    emptyRecordData.payloadBytes
                )
            )
        )
        val ops = mutableListOf<DocumentedReadOperation>()

        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.use { tech ->
                    tech.connect()
                    if (!tech.isWritable) {
                        return TagOperationOutcome.Failure(
                            title = "Cannot Clear Read-Only Tag",
                            message = "This tag is permanently locked / read-only and cannot be cleared."
                        )
                    }
                    tech.writeNdefMessage(emptyMessage)
                    ops += DocumentedReadOperation(
                        operationId = "android_ndef_clear",
                        description = "Cleared NDEF records by writing a standard empty NDEF message.",
                        standardOrApi = "android.nfc.tech.Ndef.writeNdefMessage(TNF_EMPTY)",
                        succeeded = true,
                        protectedAccessAttempted = false,
                        writeAttempted = true
                    )
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return TagOperationOutcome.Failure(
                        title = "Tag Cannot Be Cleared",
                        message = "This tag does not expose a writable NDEF or NdefFormatable interface. Proprietary or encrypted smart cards cannot be erased."
                    )
                formatable.use { tech ->
                    tech.connect()
                    tech.format(emptyMessage)
                    ops += DocumentedReadOperation(
                        operationId = "android_ndef_format_empty",
                        description = "Formatted tag with an empty NDEF message.",
                        standardOrApi = "android.nfc.tech.NdefFormatable.format(TNF_EMPTY)",
                        succeeded = true,
                        protectedAccessAttempted = false,
                        writeAttempted = true
                    )
                }
            }

            val snapshot = inspectTag(
                tag = tag,
                mode = "ndef_erase_verified",
                extraOperations = ops,
                extraNotices = emptyList()
            )
            TagOperationOutcome.Success(
                title = "Tag Cleared",
                detail = "All standard NDEF records were erased and verified empty.",
                snapshot = snapshot
            )
        } catch (e: IOException) {
            TagOperationOutcome.Failure(
                title = "Tag Lost During Clear",
                message = "Keep the tag steady until erasing completes. (${e.message ?: "I/O error"})"
            )
        } catch (e: Exception) {
            TagOperationOutcome.Failure("Clear Failed", e.message ?: "Unable to clear this NFC tag.")
        }
    }

    fun lockTag(tag: Tag): TagOperationOutcome {
        val ops = mutableListOf<DocumentedReadOperation>()
        return try {
            val ndef = Ndef.get(tag)
                ?: return TagOperationOutcome.Failure(
                    title = "Lock Unsupported",
                    message = "Only NDEF-formatted tags can be locked with makeReadOnly()."
                )

            ndef.use { tech ->
                tech.connect()
                if (!tech.isWritable) {
                    return TagOperationOutcome.Failure(
                        title = "Already Locked",
                        message = "This tag is already permanently read-only."
                    )
                }
                if (!tech.canMakeReadOnly()) {
                    return TagOperationOutcome.Failure(
                        title = "Tag Does Not Support Locking",
                        message = "This NFC chip reports that hardware read-only locking is not supported."
                    )
                }
                val locked = tech.makeReadOnly()
                ops += DocumentedReadOperation(
                    operationId = "android_ndef_make_readonly",
                    description = if (locked) {
                        "Permanently locked NDEF tag as read-only."
                    } else {
                        "makeReadOnly() returned false."
                    },
                    standardOrApi = "android.nfc.tech.Ndef.makeReadOnly",
                    succeeded = locked,
                    protectedAccessAttempted = false,
                    writeAttempted = true
                )
                if (!locked) {
                    return TagOperationOutcome.Failure(
                        title = "Lock Failed",
                        message = "The tag declined the read-only lock command."
                    )
                }
            }

            val snapshot = inspectTag(
                tag = tag,
                mode = "ndef_lock_verified",
                extraOperations = ops,
                extraNotices = listOf(
                    DiagnosticNotice(
                        code = "TAG_PERMANENTLY_LOCKED",
                        severity = "warning",
                        message = "This tag is now permanently read-only and can no longer be written to or cleared."
                    )
                )
            )
            TagOperationOutcome.Success(
                title = "Tag Permanently Locked",
                detail = "Tag is now read-only and verified.",
                snapshot = snapshot
            )
        } catch (e: IOException) {
            TagOperationOutcome.Failure(
                title = "Tag Lost During Lock",
                message = "Keep the tag steady until locking finishes. (${e.message ?: "I/O error"})"
            )
        } catch (e: Exception) {
            TagOperationOutcome.Failure("Lock Failed", e.message ?: "Unable to lock this NFC tag.")
        }
    }

    private fun inspectTag(
        tag: Tag,
        mode: String,
        extraOperations: List<DocumentedReadOperation>,
        extraNotices: List<DiagnosticNotice>
    ): TagInspectionSnapshot {
        val rawIdBytes = tag.id ?: ByteArray(0)
        val maskedUid = if (rawIdBytes.isNotEmpty()) UidMasker.mask(rawIdBytes) else null
        val sessionRawUid = if (rawIdBytes.isNotEmpty()) UidMasker.formatRaw(rawIdBytes) else null
        val techList = tag.techList?.toList() ?: emptyList()

        val operations = extraOperations.toMutableList()
        val notices = extraNotices.toMutableList()
        val extraFields = linkedMapOf<String, String>()

        operations += DocumentedReadOperation(
            operationId = "android_tag_tech_discovery",
            description = "Enumerated Android Tag technology classes in foreground reader mode.",
            standardOrApi = "android.nfc.Tag.getTechList",
            succeeded = true,
            protectedAccessAttempted = false,
            writeAttempted = false
        )

        var atqaHex: String? = null
        var sakHex: String? = null
        var protocol: String? = null
        var historicalBytesHex: String? = null
        var reportedMemoryBytes: Int? = null
        var reportedSectorCount: Int? = null

        NfcA.get(tag)?.let { nfcA ->
            atqaHex = nfcA.atqa?.let { bytes -> "0x" + bytes.joinToString("") { "%02X".format(it.toInt() and 0xFF) } }
            sakHex = "0x%02X".format(nfcA.sak.toInt() and 0xFF)
            protocol = "ISO_14443_3A"
            operations += DocumentedReadOperation(
                operationId = "android_nfca_public_params",
                description = "Read ISO 14443-3A ATQA and SAK parameters without authentication.",
                standardOrApi = "android.nfc.tech.NfcA",
                succeeded = true,
                protectedAccessAttempted = false,
                writeAttempted = false
            )
        }

        if (protocol == null && NfcB.get(tag) != null) protocol = "ISO_14443_3B"
        if (protocol == null && NfcV.get(tag) != null) protocol = "ISO_15693"
        if (protocol == null && NfcF.get(tag) != null) protocol = "JIS_X_6319_4_FELICA"

        IsoDep.get(tag)?.let { isoDep ->
            protocol = "ISO_14443_4_ISODEP"
            val hist = isoDep.historicalBytes ?: isoDep.hiLayerResponse
            if (hist != null && hist.isNotEmpty()) {
                historicalBytesHex = hist.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
            }
        }

        MifareClassic.get(tag)?.let { mfc ->
            reportedMemoryBytes = mfc.size
            reportedSectorCount = mfc.sectorCount
            extraFields["mifareClassicApiExposed"] = "true"
            notices += DiagnosticNotice(
                code = "PROTECTED_SECTORS_NOT_READ",
                severity = "info",
                message = "Protected memory sectors are not authenticated or read."
            )
        }

        MifareUltralight.get(tag)?.let { mfu ->
            val typeLabel = when (mfu.type) {
                MifareUltralight.TYPE_ULTRALIGHT -> "MIFARE_ULTRALIGHT"
                MifareUltralight.TYPE_ULTRALIGHT_C -> "MIFARE_ULTRALIGHT_C"
                else -> "ULTRALIGHT_COMPATIBLE"
            }
            extraFields["ultralightType"] = typeLabel
        }

        var ndefStatus = "not_supported"
        var isWritable: Boolean? = null
        var maxSizeBytes: Int? = null
        var canMakeReadOnly = false
        var usedBytes = 0
        val recordSummaries = mutableListOf<NdefRecordSummary>()
        val decodedUiRecords = mutableListOf<DecodedRecordUi>()

        val ndef = Ndef.get(tag)
        if (ndef != null) {
            try {
                ndef.use { tech ->
                    tech.connect()
                    isWritable = tech.isWritable
                    maxSizeBytes = tech.maxSize
                    canMakeReadOnly = tech.canMakeReadOnly()
                    if (reportedMemoryBytes == null && tech.maxSize > 0) {
                        reportedMemoryBytes = tech.maxSize
                    }
                    extraFields["ndefType"] = tech.type ?: "unknown"

                    val msg = tech.ndefMessage ?: tech.cachedNdefMessage
                    usedBytes = msg?.toByteArray()?.size ?: 0
                    val rawRecords = msg?.records?.toList() ?: emptyList()
                    val nonEmptyRecords = rawRecords.filterNot {
                        it.tnf == NdefRecord.TNF_EMPTY && it.payload.isEmpty()
                    }

                    if (nonEmptyRecords.isEmpty()) {
                        ndefStatus = "empty"
                    } else {
                        ndefStatus = "readable"
                        nonEmptyRecords.forEachIndexed { idx, rec ->
                            val typeStr = String(rec.type ?: ByteArray(0), StandardCharsets.US_ASCII)
                            val idStr = rec.id?.takeIf { it.isNotEmpty() }
                                ?.let { String(it, StandardCharsets.UTF_8) }
                            val decoded = NdefPayloadCodec.decode(rec.tnf, rec.type ?: ByteArray(0), rec.payload ?: ByteArray(0))
                            val tnfName = tnfToName(rec.tnf)
                            recordSummaries += NdefRecordSummary(
                                tnf = tnfName,
                                type = typeStr,
                                id = idStr,
                                payloadByteLength = rec.payload?.size ?: 0,
                                decodedPreview = decoded.primaryText,
                                languageCode = decoded.languageCode
                            )
                            decodedUiRecords += DecodedRecordUi(
                                index = idx + 1,
                                tnfName = tnfName,
                                typeString = typeStr,
                                payloadByteLength = rec.payload?.size ?: 0,
                                decoded = decoded
                            )
                        }
                    }

                    operations += DocumentedReadOperation(
                        operationId = "android_ndef_read",
                        description = "Inspected NDEF tag properties and public NDEF records.",
                        standardOrApi = "android.nfc.tech.Ndef",
                        succeeded = true,
                        protectedAccessAttempted = false,
                        writeAttempted = false
                    )
                }
            } catch (e: Exception) {
                ndefStatus = "error"
                notices += DiagnosticNotice(
                    code = "NDEF_READ_ERROR",
                    severity = "warning",
                    message = "Could not read NDEF message: ${e.message ?: "I/O error"}"
                )
            }
        } else if (NdefFormatable.get(tag) != null) {
            ndefStatus = "ndef_formatable_no_public_ndef"
            notices += DiagnosticNotice(
                code = "NO_READABLE_NDEF",
                severity = "info",
                message = "No public NDEF records found. Tag reports NdefFormatable."
            )
        }

        val compatStatus = when {
            ndefStatus == "readable" && isWritable == false -> "read_only_locked"
            ndefStatus == "readable" -> "ndef_readable"
            ndefStatus == "empty" && isWritable == true -> "blank_test_tag_candidate"
            ndefStatus == "empty" && isWritable == false -> "read_only_locked"
            else -> "detected_public_metadata_only"
        }

        val writeEligible = (isWritable == true) ||
            (ndef == null && NdefFormatable.get(tag) != null && MifareClassic.get(tag) == null)

        val summary = when (compatStatus) {
            "read_only_locked" -> "Read-only / permanently locked NDEF tag (${recordSummaries.size} record(s))."
            "ndef_readable" -> "Writable NDEF tag with ${recordSummaries.size} public record(s) ($usedBytes / ${maxSizeBytes ?: "?"} bytes)."
            "blank_test_tag_candidate" -> "Blank writable NDEF tag ready for writing (${maxSizeBytes ?: "?"} bytes capacity)."
            else -> "NFC tag detected with public metadata only; no public NDEF records present."
        }

        val observedBasis = buildList {
            if (rawIdBytes.isNotEmpty()) add("${rawIdBytes.size}-byte UID (masked)")
            atqaHex?.let { add("ATQA $it") }
            sakHex?.let { add("SAK $it") }
            add("NDEF status: $ndefStatus")
            isWritable?.let { add(if (it) "Tag writable" else "Tag read-only") }
        }

        val report = DiagnosticReport(
            schemaVersion = DiagnosticSchemaConstants.CURRENT_SCHEMA_VERSION,
            reportType = DiagnosticSchemaConstants.REPORT_TYPE,
            scanId = UUID.randomUUID().toString(),
            capturedAtUtc = Instant.now().toString(),
            platform = "android",
            appVersion = BuildConfig.VERSION_NAME,
            host = HostDetails(
                osName = "Android",
                osVersion = Build.VERSION.RELEASE ?: "unknown",
                apiLevel = Build.VERSION.SDK_INT,
                deviceManufacturer = Build.MANUFACTURER,
                deviceModel = Build.MODEL,
                architecture = Build.SUPPORTED_ABIS.firstOrNull()
            ),
            reader = ReaderDetails(
                source = "android_builtin_nfc",
                readerName = "${Build.MANUFACTURER} ${Build.MODEL} Built-in NFC".trim(),
                readerModel = null,
                firmwareVersion = null,
                connectionMode = "builtin",
                isConnected = true
            ),
            nfcState = NfcAvailabilityState(
                hardwareSupported = true,
                enabled = true,
                pcscServiceStatus = "not_applicable",
                scanMode = "foreground_reader_mode"
            ),
            card = ObservedCardDetails(
                cardDetected = true,
                uidMasked = maskedUid,
                uidByteLength = rawIdBytes.size,
                rawUidIncluded = false,
                rawUid = null,
                userCardLabel = null,
                technologies = techList,
                publicMetadata = ObservedPublicMetadata(
                    atqaHex = atqaHex,
                    sakHex = sakHex,
                    atrHex = null,
                    protocol = protocol,
                    reportedMemoryBytes = reportedMemoryBytes,
                    reportedSectorCount = reportedSectorCount,
                    historicalBytesHex = historicalBytesHex,
                    additionalObservedFields = extraFields
                )
            ),
            ndef = NdefInspectionResult(
                status = ndefStatus,
                isWritableFlag = isWritable,
                maxSizeBytes = maxSizeBytes,
                records = recordSummaries
            ),
            readOperationsPerformed = operations,
            errorsAndLimitations = notices,
            compatibilityAssessment = CompatibilityAssessment(
                status = compatStatus,
                cardDetectionSucceeded = true,
                publicContentReadable = ndefStatus == "readable",
                protectedContentAccessible = false,
                writeEligibleInTestLab = writeEligible,
                summary = summary,
                observedBasis = observedBasis
            ),
            authorizationContext = AuthorizationContext(
                mode = mode,
                operatorAuthorized = false,
                disclaimer = "NFC Tag Workbench report containing observed public tag metadata and standard NDEF records only. Raw UID is excluded by default and no protected memory sectors were accessed."
            )
        )

        return TagInspectionSnapshot(
            report = report,
            sessionRawUid = sessionRawUid,
            decodedRecords = decodedUiRecords,
            canMakeReadOnly = canMakeReadOnly,
            usedNdefBytes = usedBytes
        )
    }

    private fun tnfToName(tnf: Short): String = when (tnf) {
        NdefRecord.TNF_EMPTY -> "EMPTY"
        NdefRecord.TNF_WELL_KNOWN -> "WELL_KNOWN"
        NdefRecord.TNF_MIME_MEDIA -> "MIME_MEDIA"
        NdefRecord.TNF_ABSOLUTE_URI -> "ABSOLUTE_URI"
        NdefRecord.TNF_EXTERNAL_TYPE -> "EXTERNAL_TYPE"
        NdefRecord.TNF_UNCHANGED -> "UNCHANGED"
        else -> "UNKNOWN"
    }
}
