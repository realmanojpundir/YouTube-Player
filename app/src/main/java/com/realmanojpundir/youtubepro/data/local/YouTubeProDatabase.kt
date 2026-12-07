/*
 * PlayTube Project Original (2026)
 * realmanojpundir-hub (GitHub.com/realmanojpundir-hub)
 * Licenced Under GPL-3.0+
*/
package com.realmanojpundir.youtubepro.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        DownloadEntity::class,
        HistoryEntity::class,
        FavoriteEntity::class,
        SubscriptionEntity::class,
        SearchHistoryEntity::class,
        PlaylistFavoriteEntity::class,
        UserInterestEntity::class,
        BlacklistEntity::class,
        LocalPlaylistEntity::class,
        LocalPlaylistVideoEntity::class,
        FeedCacheEntity::class,
        DownloadMissionEntity::class,
        DownloadChunkEntity::class
    ],
    version = 16
)
@TypeConverters(Converters::class)
abstract class YouTubeProDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun missionDao(): MissionDao
    abstract fun historyDao(): HistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playlistFavoriteDao(): PlaylistFavoriteDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun userInterestDao(): UserInterestDao
    abstract fun blacklistDao(): BlacklistDao
    abstract fun localPlaylistDao(): LocalPlaylistDao
    abstract fun feedCacheDao(): FeedCacheDao
}
