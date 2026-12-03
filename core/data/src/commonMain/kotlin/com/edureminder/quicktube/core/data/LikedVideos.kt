package com.edureminder.quicktube.core.data

import com.edureminder.quicktube.core.database.LikedVideoDao
import com.edureminder.quicktube.core.database.LikedVideoEntity
import com.edureminder.quicktube.core.model.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Local-only likes stored in the app's Room database on this device. No account or server is involved. */
interface LikedVideosRepository {
    val liked: Flow<List<MediaItem>>
    fun isLiked(url: String): Flow<Boolean>
    suspend fun like(item: MediaItem)
    suspend fun unlike(url: String)
}

internal class LikedVideosRepositoryImpl(private val dao: LikedVideoDao) : LikedVideosRepository {
    override val liked: Flow<List<MediaItem>> = dao.observe().map { rows ->
        rows.map { MediaItem(url = it.url, title = it.title, thumbnail = it.thumbnail, uploader = it.uploader, durationSec = it.durationSec) }
    }

    override fun isLiked(url: String) = dao.isLiked(url)

    override suspend fun like(item: MediaItem) {
        dao.upsert(
            LikedVideoEntity(
                url = item.url,
                title = item.title,
                thumbnail = item.thumbnail,
                uploader = item.uploader,
                durationSec = item.durationSec,
                likedAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun unlike(url: String) = dao.unlike(url)
}
