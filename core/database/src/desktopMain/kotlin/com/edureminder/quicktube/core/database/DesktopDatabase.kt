package com.edureminder.quicktube.core.database

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import com.edureminder.quicktube.core.common.DesktopDirs
import java.io.File

internal actual fun buildDatabase(scope: org.koin.core.scope.Scope): QuickTubeDatabase =
    Room.databaseBuilder<QuickTubeDatabase>(File(DesktopDirs.data, "quicktube.db").absolutePath)
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .addMigrations(MIGRATION_10_11_DESKTOP)
        .fallbackToDestructiveMigrationOnDowngrade(true)
        .build()


/** Desktop counterpart of Android's v10→v11 local-liked-videos migration. */
private val MIGRATION_10_11_DESKTOP = object : Migration(10, 11) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE IF NOT EXISTS `liked_videos` (`url` TEXT NOT NULL, `title` TEXT NOT NULL, `thumbnail` TEXT, " +
                "`uploader` TEXT NOT NULL, `durationSec` INTEGER NOT NULL, `likedAt` INTEGER NOT NULL, PRIMARY KEY(`url`))",
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS `index_liked_videos_likedAt` ON `liked_videos` (`likedAt`)")
    }
}
