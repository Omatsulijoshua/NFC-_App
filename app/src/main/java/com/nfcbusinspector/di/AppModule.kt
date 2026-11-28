package com.nfcbusinspector.di

import android.content.Context
import androidx.room.Room
import com.nfcbusinspector.data.local.db.AppDatabase
import com.nfcbusinspector.data.local.db.ScanRecordDao
import com.nfcbusinspector.data.local.preferences.DataStoreUserPreferencesRepository
import com.nfcbusinspector.data.local.preferences.UserPreferencesRepository
import com.nfcbusinspector.data.repositories.RoomScanHistoryRepository
import com.nfcbusinspector.data.repositories.ScanHistoryRepository
import com.nfcbusinspector.nfc.AndroidNfcCapabilityChecker
import com.nfcbusinspector.nfc.AndroidNfcEnvironmentProbe
import com.nfcbusinspector.nfc.AndroidNfcReaderController
import com.nfcbusinspector.nfc.NfcCapabilityChecker
import com.nfcbusinspector.nfc.NfcEnvironmentProbe
import com.nfcbusinspector.nfc.NfcReaderController
import com.nfcbusinspector.nfc.TransportOperatorIntegration
import com.nfcbusinspector.nfc.UnconfiguredTransportOperatorIntegration
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            "nfc_bus_inspector.db"
        ).fallbackToDestructiveMigration().build()
    }

    @Provides
    fun provideScanRecordDao(database: AppDatabase): ScanRecordDao = database.scanRecordDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindScanHistoryRepository(
        impl: RoomScanHistoryRepository
    ): ScanHistoryRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(
        impl: DataStoreUserPreferencesRepository
    ): UserPreferencesRepository

    @Binds
    @Singleton
    abstract fun bindNfcEnvironmentProbe(
        impl: AndroidNfcEnvironmentProbe
    ): NfcEnvironmentProbe

    @Binds
    @Singleton
    abstract fun bindNfcCapabilityChecker(
        impl: AndroidNfcCapabilityChecker
    ): NfcCapabilityChecker

    @Binds
    @Singleton
    abstract fun bindNfcReaderController(
        impl: AndroidNfcReaderController
    ): NfcReaderController

    @Binds
    @Singleton
    abstract fun bindTransportOperatorIntegration(
        impl: UnconfiguredTransportOperatorIntegration
    ): TransportOperatorIntegration
}
