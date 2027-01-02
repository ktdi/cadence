package app.cadence.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import app.cadence.player.ui.components.AlbumArtLoader
import java.io.ByteArrayOutputStream
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.cadence.player.CadenceApp
import app.cadence.player.MainActivity
import app.cadence.player.data.prefs.CadenceSettings
import app.cadence.player.domain.AudioFormat
import app.cadence.player.domain.HeadsetAction
import app.cadence.player.domain.RepeatMode
import app.cadence.player.domain.ReplayGainParser
import app.cadence.player.domain.Track
import app.cadence.player.widget.PlaybackWidgetProvider
import app.cadence.player.widget.WidgetState
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlaybackService : MediaLibraryService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private var session: MediaLibrarySession? = null
    private val equalizer = EqualizerController()
    private lateinit var sleepTimer: SleepTimer
    private var progressJob: Job? = null
    private var settings: CadenceSettings = CadenceSettings()
    private var replayGainVolume = 1f
    private var fadeVolume = 1f
    private var sleepFade = 1f
    private var lastTrackId: Long? = null
    private var headsetClicks = 0
    private var headsetJob: Job? = null
    private var abPointA: Long? = null
    private var abPointB: Long? = null
    private var persistJob: Job? = null
    private var lastPersistedAtElapsedMs: Long = 0L

    private val app get() = application as CadenceApp

    override fun onCreate() {
        super.onCreate()
        // Do not enable Media3 index seeking: it builds the index by reading the
        // file sequentially, which stalls seeks in multi-hour MP3s. Until our
        // header scan finishes, Xing/VBRI or CBR seeking stays fast.
        val extractors = CadenceExtractorsFactory(
            DefaultExtractorsFactory()
                .setMp3ExtractorFlags(Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING)
                .setConstantBitrateSeekingEnabled(true)
                .setAdtsExtractorFlags(AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING),
            app.container.mp3Indexes,
        )
        player = ExoPlayer.Builder(this, DefaultMediaSourceFactory(this, extractors))
            .setSeekParameters(SeekParameters.EXACT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        player.setSeekParameters(SeekParameters.EXACT)
        player.addListener(playerListener)
        applySeekParameters(player.currentMediaItem)
        sleepTimer = SleepTimer(
            scope = scope,
            onFade = { sleepFade = it; applyVolume() },
            onExpire = { player.pause() },
        )
        val activityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        setMediaNotificationProvider(CadenceMediaNotificationProvider(this))
        session = MediaLibrarySession.Builder(this, player, libraryCallback)
            .setSessionActivity(activityIntent)
            .build()
        scope.launch {
            app.container.prefs.settings.collect { next ->
                settings = next
                player.playbackParameters = PlaybackParameters(next.playbackSpeed, next.playbackPitch)
                player.skipSilenceEnabled = next.skipSilence
                equalizer.setEnabled(next.eqEnabled)
                equalizer.setBassBoost(next.bassBoost)
                equalizer.setVirtualizer(next.virtualizer)
                equalizer.setReverb(next.reverb)
            }
        }
        startProgressLoop()
        restoreQueueIntoPlayer()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onDestroy() {
        progressJob?.cancel()
        persistJob?.cancel()
        val position = player.currentPosition.coerceAtLeast(0L)
        val index = player.currentMediaItemIndex
        app.container.appScope.launch {
            app.container.queues.updatePlaybackIndex(index, position)
        }
        equalizer.release()
        session?.release()
        player.release()
        scope.cancel()
        super.onDestroy()
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
            customCommands.forEach { commands.add(it) }
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            handleCustom(customCommand.customAction, args)
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent,
        ): Boolean {
            val event = intent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
            if (event.action != KeyEvent.ACTION_DOWN) return false
            val code = event.keyCode
            if (code != KeyEvent.KEYCODE_HEADSETHOOK && code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
                return false
            }
            headsetClicks += 1
            headsetJob?.cancel()
            headsetJob = scope.launch {
                delay(400)
                val action = when (headsetClicks) {
                    1 -> settings.headsetSingle
                    2 -> settings.headsetDouble
                    else -> settings.headsetTriple
                }
                headsetClicks = 0
                performHeadset(action)
            }
            return true
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId("root")
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setTitle("Cadence")
                        .build(),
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
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val tracks = app.container.library.tracks.value
            val size = pageSize.coerceIn(1, 200)
            val from = (page.toLong() * size.toLong()).coerceAtLeast(0L).toInt()
            val items = tracks.drop(from).take(size).map { it.toMediaItem() }
            return Futures.immediateFuture(LibraryResult.ofItemList(items, params))
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            equalizer.attach(audioSessionId)
            equalizer.setEnabled(settings.eqEnabled)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val trackId = mediaItem?.mediaId?.toLongOrNull()
            applySeekParameters(mediaItem)
            if (trackId != null && trackId != lastTrackId) {
                lastTrackId = trackId
                scope.launch {
                    app.container.library.recordPlay(trackId)
                    app.container.library.tracksByIds(listOf(trackId)).firstOrNull()?.let {
                        app.container.mp3Indexes.request(it)
                        applySeekParameters(mediaItem, it)
                    }
                }
                applyReplayGain(trackId)
                PlaybackWidgetProvider.requestUpdate(this@PlaybackService)
            }
            persistIndex()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            WidgetState.title = player.mediaMetadata.title?.toString().orEmpty().ifBlank { "Cadence" }
            WidgetState.artist = player.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Nothing playing" }
            WidgetState.playing = isPlaying
            PlaybackWidgetProvider.requestUpdate(this@PlaybackService)
            if (!isPlaying) persistPlayback()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED) {
                sleepTimer.onTrackEnded()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            SeekLog.log(
                "service discontinuity reason=$reason from=${oldPosition.positionMs} to=${newPosition.positionMs} state=${player.playbackState}",
            )
            if (reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION) {
                sleepTimer.onTrackEnded()
            }
        }
    }

    private fun handleCustom(action: String, args: Bundle) {
        when (action) {
            ACTION_RELOAD_QUEUE -> restoreQueueIntoPlayer(play = args.getBoolean("play", true))
            ACTION_PLAY_TRACKS -> {
                val ids = args.getLongArray("ids")?.toList().orEmpty()
                val start = args.getInt("start", 0)
                scope.launch {
                    app.container.queues.mutate { replaceActive(ids, start, 0L) }
                    restoreQueueIntoPlayer(play = true)
                }
            }
            ACTION_SLEEP_MINUTES -> sleepTimer.startMinutes(args.getInt("minutes", 15), args.getBoolean("fade", true))
            ACTION_SLEEP_TRACKS -> sleepTimer.startAfterTracks(args.getInt("count", 1), args.getBoolean("fade", true))
            ACTION_SLEEP_END -> sleepTimer.startEndOfTrack(args.getBoolean("fade", true))
            ACTION_SLEEP_CANCEL -> sleepTimer.cancel()
            ACTION_AB_SET_A -> abPointA = player.currentPosition
            ACTION_AB_SET_B -> abPointB = player.currentPosition
            ACTION_AB_CLEAR -> {
                abPointA = null
                abPointB = null
            }
            ACTION_EQ_BAND -> equalizer.setBand(args.getInt("index"), args.getInt("level"))
            ACTION_EQ_PRESET -> equalizer.usePreset(args.getInt("index"))
            ACTION_APPLY_SPEED -> player.playbackParameters = PlaybackParameters(
                args.getFloat("speed", 1f),
                args.getFloat("pitch", 1f),
            )
        }
    }

    private fun restoreQueueIntoPlayer(play: Boolean = false) {
        scope.launch {
            val snapshot = app.container.queues.snapshot()
            val tracks = withContext(Dispatchers.Default) {
                app.container.library.tracksByIds(snapshot.trackIds)
            }
            if (tracks.isEmpty()) {
                player.clearMediaItems()
                return@launch
            }
            val items = withContext(Dispatchers.Default) { tracks.map { it.toMediaItem() } }
            val index = snapshot.currentIndex.coerceIn(0, items.lastIndex)
            SeekLog.log("setMediaItems caller=restoreQueue index=$index position=${snapshot.positionMs} play=$play")
            player.setMediaItems(items, index, snapshot.positionMs)
            player.prepare()
            player.shuffleModeEnabled = false
            player.repeatMode = when (snapshot.repeatMode) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
            if (play) player.play()
        }
    }

    private fun startProgressLoop() {
        progressJob = scope.launch {
            while (isActive) {
                val playing = player.playWhenReady && player.playbackState != Player.STATE_ENDED
                delay(if (playing) 250 else 1_000)
                val a = abPointA
                val b = abPointB
                if (a != null && b != null && b > a && player.currentPosition >= b) {
                    SeekLog.log("seekTo caller=ab-repeat target=$a from=${player.currentPosition}")
                    SeekLog.beginPositionTrace()
                    player.seekTo(a)
                }
                if (playing) {
                    applyCrossfade()
                    persistPlayback(throttled = true)
                }
            }
        }
    }

    private fun applyCrossfade() {
        val fadeMs = settings.crossfadeMs
        if (fadeMs <= 0 || !player.isPlaying) {
            fadeVolume = 1f
            applyVolume()
            return
        }
        val duration = player.duration
        val position = player.currentPosition
        fadeVolume = when {
            duration > 0 && duration - position < fadeMs -> ((duration - position).toFloat() / fadeMs).coerceIn(0.05f, 1f)
            position < fadeMs -> (position.toFloat() / fadeMs).coerceIn(0.05f, 1f)
            else -> 1f
        }
        applyVolume()
    }

    private fun applyReplayGain(trackId: Long) {
        if (!settings.replayGainEnabled) {
            replayGainVolume = 1f
            applyVolume()
            return
        }
        scope.launch(Dispatchers.IO) {
            val track = app.container.library.track(trackId) ?: return@launch
            val info = app.container.tagEditor.readReplayGain(track)
            replayGainVolume = ReplayGainParser.volumeMultiplier(info, settings.replayGainAlbum)
            launch(Dispatchers.Main) { applyVolume() }
        }
    }

    private fun applySeekParameters(item: MediaItem?, track: Track? = null) {
        val path = track?.path.orEmpty()
        val uri = track?.uri ?: item?.localConfiguration?.uri?.toString().orEmpty()
        val mime = track?.mimeType ?: item?.localConfiguration?.mimeType.orEmpty()
        val mp4 = AudioFormat.isMp4Family(path, uri, mime)
        val parameters = if (mp4) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT
        player.setSeekParameters(parameters)
        SeekLog.log("seekParameters mp4=$mp4 uri=$uri mime=$mime")
    }

    private fun applyVolume() {
        player.volume = (replayGainVolume * fadeVolume * sleepFade).coerceIn(0f, 1f)
    }

    private fun persistPlayback(throttled: Boolean = false) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (throttled && now - lastPersistedAtElapsedMs < 2_000L) return
        if (persistJob?.isActive == true) return
        lastPersistedAtElapsedMs = now
        if (player.playbackState == Player.STATE_BUFFERING && player.currentPosition <= 0L) return
        val position = player.currentPosition.coerceAtLeast(0L)
        val index = player.currentMediaItemIndex
        persistJob = scope.launch(Dispatchers.IO) {
            app.container.queues.updatePlaybackIndex(index, position)
        }
    }

    private fun persistIndex() {
        persistPlayback()
    }

    private fun performHeadset(action: HeadsetAction) {
        when (action) {
            HeadsetAction.NONE -> Unit
            HeadsetAction.PLAY_PAUSE -> if (player.isPlaying) player.pause() else player.play()
            HeadsetAction.NEXT -> player.seekToNext()
            HeadsetAction.PREVIOUS -> player.seekToPrevious()
            HeadsetAction.FAST_FORWARD -> {
                val target = (player.currentPosition + 10_000).coerceAtMost(player.duration.coerceAtLeast(0))
                SeekLog.log("seekTo caller=headset-ff target=$target")
                player.seekTo(target)
            }
            HeadsetAction.REWIND -> {
                val target = (player.currentPosition - 10_000).coerceAtLeast(0)
                SeekLog.log("seekTo caller=headset-rew target=$target")
                player.seekTo(target)
            }
        }
    }

    private fun Track.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(PlaybackNotificationPolicy.title(title))
            .setArtist(PlaybackNotificationPolicy.artist(artist))
            .setDisplayTitle(PlaybackNotificationPolicy.title(title))
            .setAlbumTitle(album)
            .setAlbumArtist(albumArtist)
            .setGenre(genre)
            .setIsPlayable(true)
            .setIsBrowsable(false)
        notificationArtwork()?.let { bytes ->
            metadata.setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(metadata.build())
            .build()
    }

    private fun Track.notificationArtwork(): ByteArray? {
        val size = PlaybackNotificationPolicy.artworkSizePx()
        val bitmap = AlbumArtLoader.load(albumId, uri, size, thumbnail = true) ?: return null
        val scaled = if (bitmap.width > size || bitmap.height > size) {
            android.graphics.Bitmap.createScaledBitmap(bitmap, size, size, true)
        } else {
            bitmap
        }
        return ByteArrayOutputStream().use { out ->
            scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        }
    }

    companion object {
        const val ACTION_RELOAD_QUEUE = "reload_queue"
        const val ACTION_PLAY_TRACKS = "play_tracks"
        const val ACTION_SLEEP_MINUTES = "sleep_minutes"
        const val ACTION_SLEEP_TRACKS = "sleep_tracks"
        const val ACTION_SLEEP_END = "sleep_end"
        const val ACTION_SLEEP_CANCEL = "sleep_cancel"
        const val ACTION_AB_SET_A = "ab_set_a"
        const val ACTION_AB_SET_B = "ab_set_b"
        const val ACTION_AB_CLEAR = "ab_clear"
        const val ACTION_EQ_BAND = "eq_band"
        const val ACTION_EQ_PRESET = "eq_preset"
        const val ACTION_APPLY_SPEED = "apply_speed"

        val customCommands = listOf(
            ACTION_RELOAD_QUEUE,
            ACTION_PLAY_TRACKS,
            ACTION_SLEEP_MINUTES,
            ACTION_SLEEP_TRACKS,
            ACTION_SLEEP_END,
            ACTION_SLEEP_CANCEL,
            ACTION_AB_SET_A,
            ACTION_AB_SET_B,
            ACTION_AB_CLEAR,
            ACTION_EQ_BAND,
            ACTION_EQ_PRESET,
            ACTION_APPLY_SPEED,
        ).map { SessionCommand(it, Bundle.EMPTY) }
    }
}
