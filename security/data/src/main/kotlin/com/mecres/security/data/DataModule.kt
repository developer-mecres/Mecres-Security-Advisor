package com.mecres.security.data

import android.content.Context
import androidx.datastore.core.DataStoreFactory
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.time.Instant
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun db(@ApplicationContext context: Context): SecurityDatabase =
        Room.databaseBuilder(context, SecurityDatabase::class.java, SecurityDatabase.NAME).build()

    @Provides @Singleton
    fun settings(@ApplicationContext context: Context): SettingsRepository =
        SettingsRepository(DataStoreFactory.create(SettingsSerializer) { File(context.filesDir, "datastore/settings.json") })

    @Provides @Singleton fun findings(db: SecurityDatabase) = RoomFindingStore(db)
    @Provides @Singleton fun snapshots(db: SecurityDatabase) = RoomSnapshotStore(db)
    @Provides @Singleton fun sims(db: SecurityDatabase) = RoomSimStore(db) { Instant.now() }
    @Provides @Singleton fun alertLog(db: SecurityDatabase) = RoomAlertLog(db)
    @Provides @Singleton fun checklist(db: SecurityDatabase) = ChecklistRepository(db) { Instant.now() }
    @Provides @Singleton fun integrity(db: SecurityDatabase) = IntegrityStore(db)
    @Provides @Singleton fun housekeeping(db: SecurityDatabase) = RoomHousekeeping(db)
    @Provides @Singleton fun held(settings: SettingsRepository) = SettingsHeldStore(settings)
    @Provides @Singleton fun outbox(settings: SettingsRepository) = SettingsAlertOutbox(settings)
}
