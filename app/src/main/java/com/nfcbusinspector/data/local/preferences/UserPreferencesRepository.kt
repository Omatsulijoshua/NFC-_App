package com.nfcbusinspector.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "inspector_preferences")

data class InspectorUserPreferences(
    val allowRawTestTagUidStorage: Boolean = false
)

interface UserPreferencesRepository {
    val preferencesFlow: Flow<InspectorUserPreferences>
    suspend fun setAllowRawTestTagUidStorage(enabled: Boolean)
}

@Singleton
class DataStoreUserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) : UserPreferencesRepository {

    private object Keys {
        val ALLOW_RAW_TEST_TAG_UID = booleanPreferencesKey("allow_raw_test_tag_uid_storage")
    }

    override val preferencesFlow: Flow<InspectorUserPreferences> =
        context.dataStore.data.map { prefs ->
            InspectorUserPreferences(
                allowRawTestTagUidStorage = prefs[Keys.ALLOW_RAW_TEST_TAG_UID] ?: false
            )
        }

    override suspend fun setAllowRawTestTagUidStorage(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALLOW_RAW_TEST_TAG_UID] = enabled
        }
    }
}
