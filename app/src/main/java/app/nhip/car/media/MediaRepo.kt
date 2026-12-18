package app.nhip.car.media

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

data class MediaInfo(val appName: String, val title: String, val artist: String, val playing: Boolean)

/** Dịch vụ rỗng: chỉ để người dùng cấp quyền đọc phiên phát nhạc của app khác. */
class NhipNotificationListener : NotificationListenerService() {
    override fun onListenerConnected() {
        MediaRepo.refresh()
    }
}

/** Theo dõi app nhạc đang phát trên điện thoại và điều khiển nó. */
object MediaRepo {
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = mutableSetOf<() -> Unit>()
    private var appContext: Context? = null
    private var manager: MediaSessionManager? = null
    private var controller: MediaController? = null
    private var registered = false

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { list -> pick(list) }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = emit()
        override fun onPlaybackStateChanged(state: PlaybackState?) = emit()
        override fun onSessionDestroyed() = refresh()
    }

    private fun component(ctx: Context) = ComponentName(ctx, NhipNotificationListener::class.java)

    fun hasPermission(ctx: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

    fun attach(ctx: Context, listener: () -> Unit) {
        listeners += listener
        if (appContext == null) {
            appContext = ctx.applicationContext
            manager = ctx.getSystemService(MediaSessionManager::class.java)
        }
        refresh()
    }

    fun detach(listener: () -> Unit) {
        listeners -= listener
        if (listeners.isEmpty()) {
            setController(null)
            if (registered) manager?.removeOnActiveSessionsChangedListener(sessionsListener)
            registered = false
        }
    }

    fun refresh() {
        val ctx = appContext ?: return
        val m = manager ?: return
        if (!hasPermission(ctx)) {
            setController(null)
            return
        }
        try {
            if (!registered) {
                m.addOnActiveSessionsChangedListener(sessionsListener, component(ctx), handler)
                registered = true
            }
            pick(m.getActiveSessions(component(ctx)))
        } catch (e: SecurityException) {
            setController(null)
        }
    }

    private fun pick(list: List<MediaController>?) {
        val all = list.orEmpty()
        val best = all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: all.firstOrNull()
        setController(best)
    }

    private fun setController(next: MediaController?) {
        if (next != null && next.sessionToken == controller?.sessionToken) {
            emit()
            return
        }
        controller?.unregisterCallback(callback)
        controller = next
        next?.registerCallback(callback, handler)
        emit()
    }

    private fun emit() {
        listeners.toList().forEach { it() }
    }

    fun current(): MediaInfo? {
        val c = controller ?: return null
        val md = c.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: "Không rõ tên bài"
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        return MediaInfo(
            appName = appLabel(c.packageName),
            title = title,
            artist = artist,
            playing = c.playbackState?.state == PlaybackState.STATE_PLAYING,
        )
    }

    private fun appLabel(pkg: String): String {
        val pm = appContext?.packageManager ?: return pkg
        return try {
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            pkg
        }
    }

    fun playPause() {
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause()
        else c.transportControls.play()
    }

    fun next() {
        controller?.transportControls?.skipToNext()
    }

    fun previous() {
        controller?.transportControls?.skipToPrevious()
    }
}
