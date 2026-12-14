package com.crux.auto.media

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.crux.core.Faith
import com.crux.core.FaithBridge
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

class CruxMediaService : MediaLibraryService() {

    private var player: ExoPlayer? = null
    private var session: MediaLibrarySession? = null

    private val categories = listOf(
        Faith.ISLAM to "Quran Radio",
        Faith.CHRISTIAN to "Christian Radio",
        Faith.JUDAISM to "Jewish Radio",
        Faith.HINDU to "Devotional Radio",
        Faith.SIKH to "Gurbani Radio"
    )

    private val callback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Crux Faith Radio")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items: List<MediaItem> = when {
                parentId == ROOT_ID -> {
                    categories.map { (mode, title) ->
                        MediaItem.Builder()
                            .setMediaId("$CAT_PREFIX$mode")
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(title)
                                    .setIsBrowsable(true)
                                    .setIsPlayable(false)
                                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                                    .build()
                            )
                            .build()
                    }
                }
                parentId.startsWith(CAT_PREFIX) -> {
                    val mode = parentId.removePrefix(CAT_PREFIX)
                    FaithBridge.getStations(mode).mapIndexed { idx, st ->
                        buildStationItem(mode, idx, st)
                    }
                }
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = resolveStationItem(mediaId)
            return if (item != null) {
                Futures.immediateFuture(LibraryResult.ofItem(item, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            }
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val resolved = mediaItems.map { item ->
                if (item.localConfiguration?.uri != null) item
                else resolveStationItem(item.mediaId) ?: item
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(attrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        player = exo
        session = MediaLibrarySession.Builder(this, exo, callback).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        session?.release()
        session = null
        player?.release()
        player = null
        super.onDestroy()
    }

    private fun resolveStationItem(mediaId: String): MediaItem? {
        if (!mediaId.startsWith(STATION_PREFIX)) return null
        val parts = mediaId.removePrefix(STATION_PREFIX).split(":", limit = 2)
        if (parts.size != 2) return null
        val mode = parts[0]
        val idx = parts[1].toIntOrNull() ?: return null
        val list = FaithBridge.getStations(mode)
        if (idx !in list.indices) return null
        return buildStationItem(mode, idx, list[idx])
    }

    private fun buildStationItem(mode: String, idx: Int, st: FaithBridge.StationInfo): MediaItem {
        return MediaItem.Builder()
            .setMediaId("$STATION_PREFIX$mode:$idx")
            .setUri(Uri.parse(st.url))
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(st.name)
                    .setSubtitle(st.subtitle)
                    .setArtist(FaithBridge.getRadioTitle(mode))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                    .setExtras(Bundle().apply { putString("mode", mode) })
                    .build()
            )
            .build()
    }

    companion object {
        private const val ROOT_ID = "crux_faith_root"
        private const val CAT_PREFIX = "cat:"
        private const val STATION_PREFIX = "station:"

        fun stationMediaItem(mode: String, index: Int, station: FaithBridge.StationInfo): MediaItem {
            return MediaItem.Builder()
                .setMediaId("$STATION_PREFIX$mode:$index")
                .setUri(Uri.parse(station.url))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(station.name)
                        .setSubtitle(station.subtitle)
                        .setArtist(FaithBridge.getRadioTitle(mode))
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                        .build()
                )
                .build()
        }
    }
}
