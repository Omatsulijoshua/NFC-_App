package com.nfctagworkbench.app.ads

import android.app.Activity
import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

object AdMobManager {
    private val sdkInitialized = AtomicBoolean(false)
    private val consentStarted = AtomicBoolean(false)
    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _canRequestAds = MutableStateFlow(false)
    val canRequestAds: StateFlow<Boolean> = _canRequestAds.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    fun requestConsentAndInitialize(activity: Activity) {
        val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
        updatePrivacyOptionsState(consentInfo)

        if (consentInfo.canRequestAds()) {
            initializeMobileAdsOnce(activity.applicationContext)
        }

        if (!consentStarted.compareAndSet(false, true)) return

        val params = ConsentRequestParameters.Builder().build()
        consentInfo.requestConsentInfoUpdate(
            activity,
            params,
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { _ ->
                    updatePrivacyOptionsState(consentInfo)
                    if (consentInfo.canRequestAds()) {
                        initializeMobileAdsOnce(activity.applicationContext)
                    }
                }
            },
            {
                // Even if consent network update fails (e.g., offline), respect cached consent state
                updatePrivacyOptionsState(consentInfo)
                if (consentInfo.canRequestAds()) {
                    initializeMobileAdsOnce(activity.applicationContext)
                }
            }
        )
    }

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { _ ->
            val consentInfo = UserMessagingPlatform.getConsentInformation(activity)
            updatePrivacyOptionsState(consentInfo)
            if (consentInfo.canRequestAds()) {
                initializeMobileAdsOnce(activity.applicationContext)
            }
        }
    }

    private fun updatePrivacyOptionsState(consentInfo: ConsentInformation) {
        _privacyOptionsRequired.value =
            consentInfo.privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED
    }

    private fun initializeMobileAdsOnce(appContext: Context) {
        _canRequestAds.value = true
        if (sdkInitialized.compareAndSet(false, true)) {
            initScope.launch {
                MobileAds.initialize(appContext) {}
            }
        }
    }
}
