package com.zevan.soundparty.service

import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.media.AudioManager
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.zevan.soundparty.SoundPartyApplication
import com.zevan.soundparty.sync.PlayAction
import com.zevan.soundparty.sync.RoomPlaybackState
import com.zevan.soundparty.sync.SyncBrokerClient
import com.zevan.soundparty.sync.TimedPlaybackCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MediaPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private lateinit var audioFocusHandler: AudioFocusHandler
    private var noisyReceiverRegistered = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var syncBrokerClient: SyncBrokerClient
    private lateinit var playbackCoordinator: TimedPlaybackCoordinator
    private var lastAdvancedPlayback: Pair<String, Long>? = null

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) player.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()

        // 1. Initialize ExoPlayer with Music AudioAttributes
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, false) // AudioFocusHandler owns focus policy.
            .setHandleAudioBecomingNoisy(false)          // Register an explicit service receiver below.
            .build()

        audioFocusHandler = AudioFocusHandler(this, player)
        ContextCompat.registerReceiver(
            this,
            becomingNoisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        noisyReceiverRegistered = true

        // 2. Build the MediaSession wrapping ExoPlayer
        mediaSession = MediaSession.Builder(this, player).build()

        val app = application as SoundPartyApplication
        syncBrokerClient = app.syncBrokerClient
        playbackCoordinator = TimedPlaybackCoordinator(player, syncBrokerClient.clockSynchronizer, serviceScope)
        syncBrokerClient.connect()
        serviceScope.launch {
            syncBrokerClient.playActions.collect { action ->
                playbackCoordinator.schedulePlay(action, app.bluetoothLatencyPreferences.offsetMs.value.toLong())
            }
        }
        serviceScope.launch {
            combine(syncBrokerClient.roomState, syncBrokerClient.clockSynchronizer.syncState) { room, clock -> room to clock }
                .collect { (room, clock) ->
                    val playback = room?.playback ?: return@collect
                    val track = playback.track ?: return@collect
                    if (!clock.isSynchronized) return@collect
                    val streamUrl = syncBrokerClient.streamUrlForTrack(track.id)
                    if (playback.isPlaying) {
                        playbackCoordinator.schedulePlay(
                            PlayAction(playback.updatedAt, playback.positionMs, streamUrl),
                            app.bluetoothLatencyPreferences.offsetMs.value.toLong()
                        )
                    } else {
                        playbackCoordinator.schedulePause(playback.updatedAt, playback.positionMs, streamUrl)
                    }
                }
        }
        player.addListener(object : androidx.media3.common.Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState != androidx.media3.common.Player.STATE_ENDED) return
                val room = syncBrokerClient.roomState.value ?: return
                if (!room.isHost) return
                val currentTrackId = room.playback?.track?.id ?: return
                val playback = room.playback ?: return
                val completionKey = currentTrackId to playback.updatedAt
                if (lastAdvancedPlayback == completionKey) return
                lastAdvancedPlayback = completionKey
                val currentIndex = room.queue.indexOfFirst { it.track.id == currentTrackId }
                val nextEntry = when {
                    currentIndex >= 0 && currentIndex + 1 < room.queue.size -> room.queue[currentIndex + 1]
                    currentIndex < 0 -> room.queue.firstOrNull()
                    else -> null
                }
                if (nextEntry != null) {
                    syncBrokerClient.broadcastPlaybackState(
                        RoomPlaybackState(nextEntry.track, isPlaying = true, positionMs = 0L, updatedAt = 0L)
                    )
                }
            }
        })
    }

    // Return the active session when system or UI binds to this service
    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onDestroy() {
        playbackCoordinator.cancel()
        serviceScope.cancel()
        if (noisyReceiverRegistered) {
            unregisterReceiver(becomingNoisyReceiver)
            noisyReceiverRegistered = false
        }
        if (::audioFocusHandler.isInitialized) audioFocusHandler.close()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
