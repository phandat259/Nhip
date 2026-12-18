package app.nhip.car.car

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import app.nhip.car.media.MediaInfo
import java.time.LocalDateTime
import kotlin.math.min

enum class Tap { PREV, PLAY_PAUSE, NEXT }

data class UiState(
    val speedKmh: Int?,
    val batteryPct: Int?,
    val isEv: Boolean,
    val rangeKm: Int?,
    val tripKm: Float?,
    val dark: Boolean,
    val media: MediaInfo?,
    val mediaAllowed: Boolean,
    val now: LocalDateTime,
)

private class Palette(
    val bg: Int, val tile: Int, val ink: Int, val quiet: Int,
    val accent: Int, val chip: Int, val onAccent: Int, val limit: Int,
)

private val DAY = Palette(
    bg = Color.parseColor("#EEF0EC"), tile = Color.WHITE, ink = Color.parseColor("#12161A"),
    quiet = Color.parseColor("#4A545D"), accent = Color.parseColor("#0B6B57"),
    chip = Color.parseColor("#EEF0EC"), onAccent = Color.WHITE, limit = Color.parseColor("#D2362B"),
)
private val NIGHT = Palette(
    bg = Color.parseColor("#070A0C"), tile = Color.parseColor("#12171B"), ink = Color.parseColor("#E9EDF0"),
    quiet = Color.parseColor("#9AA6B0"), accent = Color.parseColor("#5FD6B8"),
    chip = Color.parseColor("#1B2126"), onAccent = Color.parseColor("#0B0E11"), limit = Color.parseColor("#FF5A4E"),
)

private val WEEKDAYS = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")

/** Vẽ giao diện Nhịp lên Surface mà Android Auto cấp cho mẫu dẫn đường. */
class SurfaceRenderer(
    private val state: () -> UiState,
    private val onTap: (Tap) -> Unit,
) : SurfaceCallback {

    private var container: SurfaceContainer? = null
    private var visibleArea: Rect? = null
    private val buttons = mutableListOf<Pair<RectF, Tap>>()

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bold = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val regular = Typeface.DEFAULT

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        container = surfaceContainer
        render()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        container = null
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        this.visibleArea = visibleArea
        render()
    }

    override fun onStableAreaChanged(stableArea: Rect) {
        render()
    }

    /** Chạm trên màn xe (Android Auto bản mới). Xe cũ dùng các nút trên dải hành động. */
    override fun onClick(x: Float, y: Float) {
        buttons.firstOrNull { it.first.contains(x, y) }?.let { onTap(it.second) }
    }

    fun render() {
        val c = container ?: return
        val surface = c.surface ?: return
        if (!surface.isValid) return
        val canvas = try {
            surface.lockCanvas(null)
        } catch (e: Exception) {
            return
        } ?: return
        try {
            draw(canvas, c.width, c.height)
        } finally {
            surface.unlockCanvasAndPost(canvas)
        }
    }

    private fun draw(canvas: Canvas, width: Int, height: Int) {
        val s = state()
        val p = if (s.dark) NIGHT else DAY
        canvas.drawColor(p.bg)
        buttons.clear()

        val area = visibleArea?.takeIf { !it.isEmpty }?.let { RectF(it) }
            ?: RectF(0f, 0f, width.toFloat(), height.toFloat())
        val u = min(area.width() / 1100f, area.height() / 600f)
        val gap = 16 * u
        val inner = RectF(area.left + 20 * u, area.top + 20 * u, area.right - 20 * u, area.bottom - 20 * u)

        val speedTile = RectF(inner.left, inner.top, inner.left + inner.width() * 0.34f, inner.bottom)
        val right = speedTile.right + gap
        val clockTile = RectF(right, inner.top, inner.right, inner.top + inner.height() * 0.42f)
        val mediaTile = RectF(right, clockTile.bottom + gap, inner.right, inner.bottom)

        drawSpeed(canvas, speedTile, s, p, u)
        drawClock(canvas, clockTile, s, p, u)
        drawMedia(canvas, mediaTile, s, p, u)
    }

    private fun tile(canvas: Canvas, r: RectF, color: Int, u: Float) {
        fill.color = color
        canvas.drawRoundRect(r, 24 * u, 24 * u, fill)
    }

    private fun label(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int,
                      face: Typeface, maxWidth: Float, align: Paint.Align = Paint.Align.LEFT) {
        text.textSize = size
        text.color = color
        text.typeface = face
        text.textAlign = align
        val fitted = TextUtils.ellipsize(value, text, maxWidth, TextUtils.TruncateAt.END).toString()
        canvas.drawText(fitted, x, y, text)
    }

    private fun drawSpeed(canvas: Canvas, r: RectF, s: UiState, p: Palette, u: Float) {
        tile(canvas, r, p.tile, u)
        val pad = 28 * u
        label(canvas, "Tốc độ · cảm biến xe", r.left + pad, r.top + 44 * u, 18 * u, p.quiet, regular, r.width() - 2 * pad)
        val big = min(160 * u, r.height() * 0.36f)
        val baseline = r.top + r.height() * 0.62f
        label(canvas, s.speedKmh?.toString() ?: "--", r.left + pad, baseline, big, p.ink, bold, r.width() - 2 * pad)
        label(canvas, "km/h", r.left + pad, baseline + 40 * u, 24 * u, p.quiet, bold, r.width() - 2 * pad)

        // Hai ô nhỏ cuối khung: quãng đường còn lại (kèm % pin/xăng) và km của chuyến này
        val chipH = 78 * u
        val chipTop = r.bottom - pad - chipH
        if (chipTop < baseline + 56 * u) return   // màn quá thấp
        val chipW = (r.width() - 2 * pad - 12 * u) / 2
        val left = RectF(r.left + pad, chipTop, r.left + pad + chipW, chipTop + chipH)
        val rightChip = RectF(left.right + 12 * u, chipTop, r.right - pad, chipTop + chipH)
        val rangeLabel = when {
            s.batteryPct == null -> "Còn lại"
            s.isEv -> "Còn lại · pin ${s.batteryPct}%"
            else -> "Còn lại · xăng ${s.batteryPct}%"
        }
        val rangeValue = s.rangeKm?.let { "$it km" } ?: s.batteryPct?.let { "$it%" } ?: "--"
        val tripValue = s.tripKm?.let { "%.1f km".format(it).replace('.', ',') } ?: "--"
        chip(canvas, left, rangeLabel, rangeValue, p, u)
        chip(canvas, rightChip, "Chuyến này", tripValue, p, u)
    }

    private fun chip(canvas: Canvas, r: RectF, caption: String, value: String, p: Palette, u: Float) {
        fill.color = p.chip
        canvas.drawRoundRect(r, 16 * u, 16 * u, fill)
        val x = r.left + 14 * u
        val w = r.width() - 28 * u
        label(canvas, caption, x, r.top + 28 * u, 14 * u, p.quiet, regular, w)
        label(canvas, value, x, r.top + 60 * u, 22 * u, p.ink, bold, w)
    }

    private fun drawClock(canvas: Canvas, r: RectF, s: UiState, p: Palette, u: Float) {
        tile(canvas, r, p.tile, u)
        val pad = 28 * u
        val time = "%02d:%02d".format(s.now.hour, s.now.minute)
        val big = min(104 * u, r.height() * 0.5f)
        val baseline = r.top + r.height() * 0.58f
        label(canvas, time, r.left + pad, baseline, big, p.ink, bold, r.width() - 2 * pad)
        val date = "${WEEKDAYS[s.now.dayOfWeek.value - 1]}, %02d/%02d".format(s.now.dayOfMonth, s.now.monthValue)
        label(canvas, date, r.left + pad, baseline + 40 * u, 22 * u, p.quiet, regular, r.width() - 2 * pad)
    }

    private fun drawMedia(canvas: Canvas, r: RectF, s: UiState, p: Palette, u: Float) {
        tile(canvas, r, p.tile, u)
        val pad = 28 * u
        val w = r.width() - 2 * pad
        val m = s.media
        when {
            !s.mediaAllowed -> {
                label(canvas, "Nhạc", r.left + pad, r.top + 44 * u, 16 * u, p.accent, bold, w)
                label(canvas, "Chưa được phép đọc bài đang phát", r.left + pad, r.top + 88 * u, 26 * u, p.ink, bold, w)
                label(canvas, "Mở app Nhịp trên điện thoại để cho phép", r.left + pad, r.top + 122 * u, 20 * u, p.quiet, regular, w)
            }
            m == null -> {
                label(canvas, "Nhạc", r.left + pad, r.top + 44 * u, 16 * u, p.accent, bold, w)
                label(canvas, "Không có gì đang phát", r.left + pad, r.top + 88 * u, 26 * u, p.ink, bold, w)
                label(canvas, "Mở Spotify, YouTube Music, Zing MP3… trên điện thoại", r.left + pad, r.top + 122 * u, 20 * u, p.quiet, regular, w)
            }
            else -> {
                label(canvas, m.appName, r.left + pad, r.top + 44 * u, 16 * u, p.accent, bold, w)
                label(canvas, m.title, r.left + pad, r.top + 88 * u, 30 * u, p.ink, bold, w)
                label(canvas, m.artist, r.left + pad, r.top + 122 * u, 20 * u, p.quiet, regular, w)
            }
        }
        if (!s.mediaAllowed) return

        // Ba nút: bài trước, phát/dừng, bài sau
        val h = 72 * u
        val bottom = r.bottom - 24 * u
        val top = bottom - h
        if (top < r.top + 140 * u) return   // màn quá thấp: dùng dải nút của Android Auto
        val prev = RectF(r.left + pad, top, r.left + pad + 104 * u, bottom)
        val play = RectF(prev.right + 16 * u, top, prev.right + 16 * u + 136 * u, bottom)
        val next = RectF(play.right + 16 * u, top, play.right + 16 * u + 104 * u, bottom)
        val playing = m?.playing == true

        fill.color = p.chip
        canvas.drawRoundRect(prev, 18 * u, 18 * u, fill)
        canvas.drawRoundRect(next, 18 * u, 18 * u, fill)
        fill.color = p.ink
        canvas.drawRoundRect(play, 18 * u, 18 * u, fill)

        drawSkip(canvas, prev, p.ink, u, forward = false)
        drawSkip(canvas, next, p.ink, u, forward = true)
        if (playing) drawPause(canvas, play, p.tile, u) else drawPlay(canvas, play, p.tile, u)

        buttons += prev to Tap.PREV
        buttons += play to Tap.PLAY_PAUSE
        buttons += next to Tap.NEXT
    }

    private fun drawPlay(canvas: Canvas, r: RectF, color: Int, u: Float) {
        val cx = r.centerX(); val cy = r.centerY(); val k = 14 * u
        val path = Path().apply {
            moveTo(cx - k * 0.7f, cy - k); lineTo(cx + k, cy); lineTo(cx - k * 0.7f, cy + k); close()
        }
        fill.color = color
        canvas.drawPath(path, fill)
    }

    private fun drawPause(canvas: Canvas, r: RectF, color: Int, u: Float) {
        val cx = r.centerX(); val cy = r.centerY(); val k = 13 * u
        stroke.color = color
        stroke.strokeWidth = 6 * u
        canvas.drawLine(cx - 7 * u, cy - k, cx - 7 * u, cy + k, stroke)
        canvas.drawLine(cx + 7 * u, cy - k, cx + 7 * u, cy + k, stroke)
    }

    private fun drawSkip(canvas: Canvas, r: RectF, color: Int, u: Float, forward: Boolean) {
        val cx = r.centerX(); val cy = r.centerY(); val k = 12 * u
        val dir = if (forward) 1f else -1f
        val path = Path().apply {
            moveTo(cx - dir * k, cy - k); lineTo(cx + dir * k * 0.6f, cy); lineTo(cx - dir * k, cy + k); close()
        }
        fill.color = color
        canvas.drawPath(path, fill)
        stroke.color = color
        stroke.strokeWidth = 4.5f * u
        val bx = cx + dir * k
        canvas.drawLine(bx, cy - k, bx, cy + k, stroke)
    }
}
