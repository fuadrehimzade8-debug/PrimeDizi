package com.example.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadRequest
import androidx.media3.exoplayer.offline.DownloadService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executors

data class OfflineDownloadEntry(
    val id: String,
    val title: String,
    val uri: String,
    val state: Int,
    val percentDownloaded: Float,
    val bytesDownloaded: Long
) {
    val isCompleted: Boolean get() = state == Download.STATE_COMPLETED
    val isDownloading: Boolean get() = state == Download.STATE_DOWNLOADING || state == Download.STATE_QUEUED
}

@OptIn(UnstableApi::class)
object PrimeDownloadTracker {

    const val DOWNLOAD_CHANNEL_ID = "primedizi_downloads"
    const val DOWNLOAD_NOTIFICATION_ID = 2001

    @Volatile
    private var databaseProvider: DatabaseProvider? = null

    @Volatile
    private var downloadCache: SimpleCache? = null

    @Volatile
    private var downloadManager: DownloadManager? = null

    @Volatile
    private var notificationHelper: DownloadNotificationHelper? = null

    private val _downloads = MutableStateFlow<Map<String, OfflineDownloadEntry>>(emptyMap())
    val downloads: StateFlow<Map<String, OfflineDownloadEntry>> = _downloads.asStateFlow()

    @Synchronized
    fun getDatabaseProvider(context: Context): DatabaseProvider {
        return databaseProvider ?: StandaloneDatabaseProvider(context.applicationContext).also {
            databaseProvider = it
        }
    }

    @Synchronized
    fun getDownloadCache(context: Context): SimpleCache {
        return downloadCache ?: run {
            val cacheDir = File(context.applicationContext.filesDir, "primedizi_offline_media")
            if (!cacheDir.exists()) cacheDir.mkdirs()
            SimpleCache(cacheDir, NoOpCacheEvictor(), getDatabaseProvider(context)).also {
                downloadCache = it
            }
        }
    }

    @Synchronized
    fun getNotificationHelper(context: Context): DownloadNotificationHelper {
        ensureNotificationChannel(context)
        return notificationHelper ?: DownloadNotificationHelper(
            context.applicationContext,
            DOWNLOAD_CHANNEL_ID
        ).also { notificationHelper = it }
    }

    @Synchronized
    fun getDownloadManager(context: Context): DownloadManager {
        return downloadManager ?: run {
            val appContext = context.applicationContext
            ensureNotificationChannel(appContext)
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
            val manager = DownloadManager(
                appContext,
                getDatabaseProvider(appContext),
                getDownloadCache(appContext),
                dataSourceFactory,
                Executors.newFixedThreadPool(2)
            )
            manager.maxParallelDownloads = 2
            manager.addListener(object : DownloadManager.Listener {
                override fun onDownloadChanged(
                    downloadManager: DownloadManager,
                    download: Download,
                    finalException: Exception?
                ) {
                    refreshDownloads(downloadManager)
                }

                override fun onDownloadRemoved(
                    downloadManager: DownloadManager,
                    download: Download
                ) {
                    refreshDownloads(downloadManager)
                }

                override fun onInitialized(downloadManager: DownloadManager) {
                    refreshDownloads(downloadManager)
                }
            })
            refreshDownloads(manager)
            downloadManager = manager
            manager
        }
    }

    fun buildCacheDataSourceFactory(context: Context): CacheDataSource.Factory {
        val upstream = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        return CacheDataSource.Factory()
            .setCache(getDownloadCache(context))
            .setUpstreamDataSourceFactory(upstream)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    fun startDownload(context: Context, contentId: String, title: String, videoUrl: String) {
        if (videoUrl.isBlank()) return
        val appContext = context.applicationContext
        getDownloadManager(appContext)
        val uri = Uri.parse(videoUrl)
        val request = DownloadRequest.Builder(contentId, uri)
            .setData(title.toByteArray(Charsets.UTF_8))
            .build()
        DownloadService.sendAddDownload(
            appContext,
            PrimeDownloadService::class.java,
            request,
            false
        )
    }

    fun removeDownload(context: Context, contentId: String) {
        val appContext = context.applicationContext
        getDownloadManager(appContext)
        DownloadService.sendRemoveDownload(
            appContext,
            PrimeDownloadService::class.java,
            contentId,
            false
        )
    }

    fun createMediaItem(context: Context, contentId: String, videoUrl: String): MediaItem {
        val manager = getDownloadManager(context)
        val existing = manager.downloadIndex.getDownload(contentId)
        return if (existing != null && existing.state == Download.STATE_COMPLETED) {
            existing.request.toMediaItem()
        } else {
            MediaItem.fromUri(videoUrl)
        }
    }

    private fun refreshDownloads(manager: DownloadManager) {
        val map = mutableMapOf<String, OfflineDownloadEntry>()
        val cursor = manager.downloadIndex.getDownloads()
        cursor.use {
            while (it.moveToNext()) {
                val dl = it.download
                val title = dl.request.data.toString(Charsets.UTF_8).ifBlank { dl.request.id }
                map[dl.request.id] = OfflineDownloadEntry(
                    id = dl.request.id,
                    title = title,
                    uri = dl.request.uri.toString(),
                    state = dl.state,
                    percentDownloaded = dl.percentDownloaded.coerceIn(0f, 100f),
                    bytesDownloaded = dl.bytesDownloaded
                )
            }
        }
        _downloads.value = map
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(DOWNLOAD_CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        DOWNLOAD_CHANNEL_ID,
                        "PrimeDizi Çevrimdışı İndirmeler",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
    }
}
