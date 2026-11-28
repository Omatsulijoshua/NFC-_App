package com.nfcbusinspector

import com.google.common.truth.Truth.assertThat
import com.nfcbusinspector.security.PrivacyAndAboutContent
import org.junit.Test
import java.io.File

class Phase8ReleaseReadinessUnitTest {

    @Test
    fun `PrivacyAndAboutContent includes comprehensive privacy policy and compatibility limitations`() {
        assertThat(PrivacyAndAboutContent.APP_NAME).isEqualTo("NFC Bus Card Inspector")
        assertThat(PrivacyAndAboutContent.PACKAGE_ID).isEqualTo("com.nfcbusinspector")
        assertThat(PrivacyAndAboutContent.VERSION_NAME).isEqualTo("1.0.0")

        val privacyText = PrivacyAndAboutContent.PRIVACY_POLICY_SECTIONS
            .joinToString(" ") { "${it.first}: ${it.second}" }
        assertThat(privacyText).contains("stored strictly locally")
        assertThat(privacyText).contains("automatically masked")
        assertThat(privacyText).contains("disabled by default")
        assertThat(privacyText).contains("does not request the Android INTERNET permission")

        val limitationsText = PrivacyAndAboutContent.COMPATIBILITY_LIMITATIONS_SECTIONS
            .joinToString(" ") { "${it.first}: ${it.second}" }
        assertThat(limitationsText).contains("strictly read-only")
        assertThat(limitationsText).contains("MIFARE Classic")
        assertThat(limitationsText).contains("Samsung Galaxy model")
        assertThat(limitationsText).contains("require official transport-operator")
    }

    @Test
    fun `repository contains no committed keystore files or debug signing secrets`() {
        val gitignoreCandidates = listOf(
            File(".gitignore"),
            File("../.gitignore")
        )
        val gitignore = gitignoreCandidates.firstOrNull { it.exists() }
        assertThat(gitignore).isNotNull()

        val gitignoreText = gitignore!!.readText()
        assertThat(gitignoreText).contains("*.jks")
        assertThat(gitignoreText).contains("*.keystore")
        assertThat(gitignoreText).contains("keystore.properties")

        val rootDir = gitignore.parentFile ?: File(".")
        val committedKeystores = rootDir.walkTopDown()
            .maxDepth(3)
            .filter { it.isFile && (it.extension == "jks" || it.extension == "keystore") }
            .toList()
        assertThat(committedKeystores).isEmpty()
    }
}
