package com.tashu.player.di

import android.content.Context
import androidx.room.Room
import com.tashu.player.data.db.MIGRATION_1_2
import com.tashu.player.data.db.MIGRATION_2_3
import com.tashu.player.data.db.MIGRATION_3_4
import com.tashu.player.data.db.MIGRATION_4_5
import com.tashu.player.data.db.MIGRATION_5_6
import com.tashu.player.data.db.MIGRATION_6_7
import com.tashu.player.data.db.MIGRATION_7_8
import com.tashu.player.data.db.MIGRATION_8_9
import com.tashu.player.data.db.MIGRATION_9_10
import com.tashu.player.data.db.MusicDatabase
import com.tashu.player.local.MusicSourceStore
import com.tashu.player.data.lyrics.LyricsRepositoryImpl
import com.tashu.player.data.repo.LibraryRepositoryImpl
import com.tashu.player.data.repo.SettingsRepositoryImpl
import com.tashu.player.data.repo.StatsRepositoryImpl
import com.tashu.player.domain.repository.LibraryRepository
import com.tashu.player.domain.repository.LyricsRepository
import com.tashu.player.domain.repository.SettingsRepository
import com.tashu.player.domain.repository.StatsRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides @Singleton
    fun json(): Json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Provides @Singleton
    fun okHttp(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    @Provides @Singleton
    fun database(@ApplicationContext context: Context, source: MusicSourceStore): MusicDatabase =
        Room.databaseBuilder(context, MusicDatabase::class.java, source.opened.databaseName).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10).build()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class BindingsModule {
    @Binds abstract fun library(impl: LibraryRepositoryImpl): LibraryRepository
    @Binds abstract fun settings(impl: SettingsRepositoryImpl): SettingsRepository
    @Binds abstract fun lyrics(impl: LyricsRepositoryImpl): LyricsRepository
    @Binds abstract fun stats(impl: StatsRepositoryImpl): StatsRepository
}
