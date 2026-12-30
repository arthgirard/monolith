package com.monolith.app.di

import com.monolith.app.data.computers.ComputersStore
import com.monolith.app.data.computers.DataStoreComputersStore
import com.monolith.app.data.rescue.DataStoreRescueStore
import com.monolith.app.data.rescue.RescueStore
import com.monolith.app.data.computers.DataStoreSeenQuietStore
import com.monolith.app.data.computers.SeenQuietStore
import com.monolith.app.data.datastore.MonolithPreferences
import com.monolith.app.data.leaderboard.DataStoreIdentityStore
import com.monolith.app.data.leaderboard.DisplayNameStore
import com.monolith.app.data.leaderboard.HttpLeaderboardApi
import com.monolith.app.data.leaderboard.IdentityStore
import com.monolith.app.data.leaderboard.LeaderboardApi
import com.monolith.app.data.repository.AppRepositoryImpl
import com.monolith.app.data.repository.AppUnlockRepositoryImpl
import com.monolith.app.data.repository.BackupRepositoryImpl
import com.monolith.app.data.repository.BlockRepositoryImpl
import com.monolith.app.data.repository.ComputersRepositoryImpl
import com.monolith.app.data.repository.RescueRepositoryImpl
import com.monolith.app.data.repository.ImportantPersonRepositoryImpl
import com.monolith.app.data.repository.LeaderboardRepositoryImpl
import com.monolith.app.data.repository.ScheduleRepositoryImpl
import com.monolith.app.data.repository.ScreenTimeRepositoryImpl
import com.monolith.app.data.repository.StrictnessRepositoryImpl
import com.monolith.app.data.repository.UpdateRepositoryImpl
import com.monolith.app.domain.repository.AppRepository
import com.monolith.app.domain.repository.AppUnlockRepository
import com.monolith.app.domain.repository.BackupRepository
import com.monolith.app.domain.repository.BlockRepository
import com.monolith.app.domain.repository.ComputersRepository
import com.monolith.app.domain.repository.RescueRepository
import com.monolith.app.domain.repository.ImportantPersonRepository
import com.monolith.app.domain.repository.LeaderboardRepository
import com.monolith.app.domain.repository.ScheduleRepository
import com.monolith.app.domain.repository.ScreenTimeRepository
import com.monolith.app.domain.repository.StrictnessRepository
import com.monolith.app.domain.repository.TagProvisioner
import com.monolith.app.domain.repository.UpdateRepository
import com.monolith.app.nfc.NfcManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindAppRepository(impl: AppRepositoryImpl): AppRepository

    @Binds
    abstract fun bindBlockRepository(impl: BlockRepositoryImpl): BlockRepository

    @Binds
    abstract fun bindTagProvisioner(impl: NfcManager): TagProvisioner

    @Binds
    abstract fun bindUpdateRepository(impl: UpdateRepositoryImpl): UpdateRepository

    @Binds
    abstract fun bindImportantPersonRepository(impl: ImportantPersonRepositoryImpl): ImportantPersonRepository

    @Binds
    abstract fun bindAppUnlockRepository(impl: AppUnlockRepositoryImpl): AppUnlockRepository

    @Binds
    abstract fun bindScheduleRepository(impl: ScheduleRepositoryImpl): ScheduleRepository

    @Binds
    abstract fun bindStrictnessRepository(impl: StrictnessRepositoryImpl): StrictnessRepository

    @Binds
    abstract fun bindScreenTimeRepository(impl: ScreenTimeRepositoryImpl): ScreenTimeRepository

    @Binds
    abstract fun bindLeaderboardApi(impl: HttpLeaderboardApi): LeaderboardApi

    @Binds
    abstract fun bindDisplayNameStore(impl: MonolithPreferences): DisplayNameStore

    @Binds
    abstract fun bindIdentityStore(impl: DataStoreIdentityStore): IdentityStore

    @Binds
    abstract fun bindLeaderboardRepository(impl: LeaderboardRepositoryImpl): LeaderboardRepository

    @Binds
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    abstract fun bindComputersStore(impl: DataStoreComputersStore): ComputersStore

    @Binds
    abstract fun bindComputersRepository(impl: ComputersRepositoryImpl): ComputersRepository

    @Binds
    abstract fun bindRescueStore(impl: DataStoreRescueStore): RescueStore

    @Binds
    abstract fun bindRescueRepository(impl: RescueRepositoryImpl): RescueRepository

    @Binds
    abstract fun bindSeenQuietStore(impl: DataStoreSeenQuietStore): SeenQuietStore
}
