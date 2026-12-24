package n7.ad2.database_guides.api

import android.app.Application
import androidx.room.Room
import n7.ad2.dagger.ApplicationScope
import n7.ad2.database_guides.api.dao.GuidesDao

@dagger.Module
class DatabaseModule {

    @ApplicationScope
    @dagger.Provides
    fun provideDatabase(application: Application): AppDatabase = Room.databaseBuilder(
        application,
        AppDatabase::class.java,
        AppDatabase.DB_NAME,
    )
        .addMigrations(AppDatabase.MIGRATION_1_2)
        .fallbackToDestructiveMigration()
        .build()

    @dagger.Provides
    fun provideHeroesDao(database: AppDatabase): GuidesDao = database.guidesDao
}
