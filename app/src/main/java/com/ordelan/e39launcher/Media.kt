package com.ordelan.e39launcher

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationManagerCompat

data class MediaState(val title: String, val artist: String, val artwork: ImageBitmap?, val isPlaying: Boolean)

/** Mirrors the active media session. Needs notification-listener access, granted by the user in Settings. */
class MediaWatcher(private val context: Context) {
    private val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val component = ComponentName(context, MediaListener::class.java)
    private var controller: MediaController? = null

    var state by mutableStateOf<MediaState?>(null)
        private set
    var hasAccess by mutableStateOf(false)
        private set

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onSessionDestroyed() = pick(emptyList())
    }
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { pick(it.orEmpty()) }

    fun start() {
        hasAccess = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
        if (!hasAccess) return
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, component)
            pick(msm.getActiveSessions(component))
        } catch (e: SecurityException) { // access revoked between the check and the call
            hasAccess = false
        }
    }

    fun stop() {
        msm.removeOnActiveSessionsChangedListener(sessionsListener)
        controller?.unregisterCallback(callback)
        controller = null
        state = null
    }

    fun previous() = controller?.transportControls?.skipToPrevious()
    fun next() = controller?.transportControls?.skipToNext()
    fun togglePlay() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    private fun pick(sessions: List<MediaController>) {
        controller?.unregisterCallback(callback)
        controller = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: sessions.firstOrNull()
        controller?.registerCallback(callback)
        publish()
    }

    private fun publish() {
        val c = controller
        val md = c?.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        state = if (title == null) null else MediaState(
            title = title,
            artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "",
            artwork = (md.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART))?.asImageBitmap(),
            isPlaying = c.playbackState?.state == PlaybackState.STATE_PLAYING,
        )
    }
}
