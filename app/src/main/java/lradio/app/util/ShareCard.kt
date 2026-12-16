package lradio.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import lradio.app.network.SiteApi
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Share image format: landscape card (1200×630, site createSocialTrackPreview) or Story (1080×1920). */
enum class ShareFormat { LANDSCAPE, PORTRAIT }

/** Everything needed to build the share image and the share text. */
data class ShareRequest(
    val title: String,
    val artist: String,
    val shareUrl: String,
    val coverUrl: String? = null,
    val subtitle: String? = null,
    val shareText: String,
    /** Top 40 chart position (1..40) — draws the site's rank badge on the cover area. */
    val rank: Int? = null
)

/**
 * Site-like share cards:
 *  - LANDSCAPE — 1200×630 (web `createSocialTrackPreview`): cover on the left, texts on the right;
 *  - PORTRAIT — 1080×1920 (web `createInstagramTrackStory`): blurred cover backdrop, big cover,
 *    title/artist and the "TUNE IN · LRADIO.IN" pill.
 */
object ShareCard {
    private const val CARD_W = 1200
    private const val CARD_H = 630
    private const val STORY_W = 1080
    private const val STORY_H = 1920

    /** Renders the image into cacheDir and returns (file, bitmap) for preview/sharing. */
    suspend fun renderFile(
        context: Context,
        request: ShareRequest,
        format: ShareFormat
    ): Pair<File, Bitmap>? = withContext(Dispatchers.IO) {
        val safeTitle = request.title.trim().ifBlank { "LUGA RADIO" }
        val safeArtist = request.artist.trim().ifBlank { "LUGA RADIO" }
        val line3 = request.subtitle?.trim()?.takeIf { it.isNotBlank() }
            ?: "Trance \u00B7 Progressive \u00B7 Dance"
        val cover = if (!request.coverUrl.isNullOrBlank()) downloadBitmap(context, request.coverUrl) else null
        val bmp = when (format) {
            ShareFormat.LANDSCAPE -> renderCard(safeTitle, safeArtist, line3, request.shareUrl, cover, request.rank)
            ShareFormat.PORTRAIT -> renderStory(safeTitle, safeArtist, line3, request.shareUrl, cover, request.rank)
        }
        try {
            val name = if (format == ShareFormat.PORTRAIT) "luga-radio-story.png" else "luga-radio-share.png"
            val f = File(context.cacheDir, name)
            f.outputStream().use { os -> bmp.compress(Bitmap.CompressFormat.PNG, 100, os) }
            f to bmp
        } catch (_: Throwable) {
            bmp.recycle()
            null
        }
    }

    /** Opens the system share sheet with the rendered PNG and the share text. */
    fun shareFile(context: Context, file: File, text: String) {
        val uri = runCatching {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }.getOrNull()
        if (uri == null) {
            ShareUtils.share(context, text)
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(
                Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure { ShareUtils.share(context, text) }
    }

    /** Direct share (landscape card) without preview — kept as a simple fallback. */
    suspend fun shareTrack(context: Context, request: ShareRequest) {
        val rendered = renderFile(context, request, ShareFormat.LANDSCAPE)
        if (rendered == null) {
            ShareUtils.share(context, request.shareText)
            return
        }
        shareFile(context, rendered.first, request.shareText)
        rendered.second.recycle()
    }

    /**
     * Loads the cover for the share card. Supports remote URLs (http/https) as well as local
     * `file://`, `content://` and plain file paths — the Top 40 / Tracks played rows hand over
     * disk-cached artwork URIs, which cannot be opened as HttpURLConnection.
     */
    private fun downloadBitmap(context: Context, urlStr: String): Bitmap? = try {
        val s = urlStr.trim()
        when {
            s.isEmpty() -> null
            s.startsWith("content://", ignoreCase = true) -> {
                context.contentResolver.openInputStream(android.net.Uri.parse(s))
                    ?.use { BitmapFactory.decodeStream(it) }
            }
            s.startsWith("file://", ignoreCase = true) -> {
                val path = android.net.Uri.parse(s).path
                if (path.isNullOrBlank()) null else BitmapFactory.decodeFile(path)
            }
            s.startsWith("/") -> BitmapFactory.decodeFile(s)
            else -> {
                val u = URL(SiteApi.httpLradio(s))
                val conn = (u.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0")
                }
                if (conn.responseCode != 200) null
                else conn.inputStream.use { BitmapFactory.decodeStream(it) }
            }
        }
    } catch (_: Throwable) {
        null
    }

    private fun renderCard(
        title: String,
        artist: String,
        line3: String,
        shareUrl: String,
        cover: Bitmap?,
        rank: Int? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(CARD_W, CARD_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Background gradient #9d1717 -> #531111 (58 %) -> #1b1010 (site colours).
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(),
                intArrayOf(0xFF9D1717.toInt(), 0xFF531111.toInt(), 0xFF1B1010.toInt()),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, CARD_W.toFloat(), CARD_H.toFloat(), bg)

        // Cover: 534×534 at (48, 48), rounded corners.
        val coverRect = RectF(48f, 48f, 48f + 534f, 48f + 534f)
        if (cover != null) {
            val path = Path().apply {
                addRoundRect(coverRect, 28f, 28f, Path.Direction.CW)
            }
            c.save()
            c.clipPath(path)
            c.drawBitmap(cover, null, coverRect, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        } else {
            val ph = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF242424.toInt() }
            c.drawRoundRect(coverRect, 28f, 28f, ph)
        }

        val x = 630f
        val maxW = 520f
        drawFitted(c, "LUGA RADIO  \u00B7  CYPRUS", x, 115f, 22f, 0xFFFFAD68.toInt(), true, maxW)
        drawFitted(c, "ON AIR  \u00B7  24/7", x, 157f, 20f, 0xFFFFFFFF.toInt(), true, maxW)
        val chartRank = rank?.takeIf { it in 1..40 }
        if (chartRank != null) {
            drawTop40RankBadge(c, chartRank, 630f, 178f, 140f, 110f)
        }
        val infoOffset = if (chartRank != null) 78f else 0f
        drawFitted(c, artist, x, 250f + infoOffset, 28f, 0xFFFFE0C5.toInt(), true, maxW)
        drawFitted(c, title, x, 320f + infoOffset, 42f, 0xFFFFFFFF.toInt(), true, maxW)
        drawFitted(c, line3, x, 375f + infoOffset, 20f, 0xC7FFFFFF.toInt(), false, maxW)
        drawFitted(c, "LRADIO.IN", x, 505f, 19f, 0xFFFFAD68.toInt(), true, maxW)
        drawFitted(c, shareUrl, x, 538f, 15f, 0xB8FFFFFF.toInt(), false, maxW)
        drawFitted(c, "Listen live from Cyprus", x, 568f, 16f, 0xB8FFFFFF.toInt(), false, maxW)
        return bmp
    }

    /**
     * Portrait "Story" card (web `createInstagramTrackStory`): 1080×1920 with the cover as a
     * dimmed backdrop, a shade gradient, the big cover, artist/title, the "TUNE IN" pill and link.
     */
    private fun renderStory(
        title: String,
        artist: String,
        line3: String,
        shareUrl: String,
        cover: Bitmap?,
        rank: Int? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(STORY_W, STORY_H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        // Background gradient #351111 -> #8e1111 (52 %) -> #190d12.
        val bg = Paint().apply {
            shader = LinearGradient(
                0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(),
                intArrayOf(0xFF351111.toInt(), 0xFF8E1111.toInt(), 0xFF190D12.toInt()),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(), bg)

        // Cover as a big dimmed backdrop (-100, 0, 1280×1280 at 30 % alpha).
        if (cover != null) {
            val bp = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = 77 }
            c.drawBitmap(cover, null, RectF(-100f, 0f, 1180f, 1280f), bp)
        }
        // Shade gradient: rgba(24,9,12,.48) -> .14 (50 %) -> .86.
        val shade = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, STORY_H.toFloat(),
                intArrayOf(0x7A18090C, 0x2418090C, 0xDB18090C.toInt()),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        c.drawRect(0f, 0f, STORY_W.toFloat(), STORY_H.toFloat(), shade)

        val cx = 540f
        drawFitted(c, "LUGA RADIO  \u00B7  CYPRUS", cx, 180f, 32f, 0xFFFFAD68.toInt(), true, 920f, centered = true)
        drawFitted(c, "ON AIR  \u00B7  24/7", cx, 235f, 26f, 0xFFFFFFFF.toInt(), true, 920f, centered = true)
        rank?.takeIf { it in 1..40 }?.let { chartRank ->
            drawTop40RankBadge(c, chartRank, 470f, 255f, 140f, 110f)
        }

        // Big cover: 880×880 at (100, 385), rounded.
        if (cover != null) {
            val rect = RectF(100f, 385f, 980f, 385f + 880f)
            val path = Path().apply { addRoundRect(rect, 44f, 44f, Path.Direction.CW) }
            c.save()
            c.clipPath(path)
            c.drawBitmap(cover, null, rect, Paint(Paint.FILTER_BITMAP_FLAG))
            c.restore()
        }

        drawFitted(c, artist, cx, 1370f, 30f, 0xFFFFAD68.toInt(), true, 920f, centered = true)
        drawFitted(c, title, cx, 1450f, 58f, 0xFFFFFFFF.toInt(), true, 960f, centered = true)
        drawFitted(c, "Listen live from Cyprus", cx, 1530f, 28f, 0xFFFFE0C5.toInt(), false, 920f, centered = true)

        // "TUNE IN · LRADIO.IN" pill (300..780 × 1620..1706, radius 43).
        val pill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFA51A1A.toInt() }
        c.drawRoundRect(RectF(300f, 1620f, 780f, 1706f), 43f, 43f, pill)
        drawFitted(c, "TUNE IN  \u00B7  LRADIO.IN", cx, 1675f, 30f, 0xFFFFFFFF.toInt(), true, 440f, centered = true)

        drawFitted(c, line3, cx, 1800f, 23f, 0xB8FFFFFF.toInt(), false, 960f, centered = true)
        drawFitted(c, shareUrl, cx, 1850f, 19f, 0x99FFFFFF.toInt(), false, 960f, centered = true)
        return bmp
    }

    /**
     * Top 40 rank badge (site drawTop40RankBadge): rounded dark plate with an orange border,
     * the orange "medal" with a star, "TOP 40" caption and "#N" (auto-shrinking to fit).
     */
    private fun drawTop40RankBadge(canvas: Canvas, rank: Int, x: Float, y: Float, width: Float, height: Float) {
        if (rank !in 1..40) return
        val radius = 14f
        // Plate: rgba(25,13,16,.94) with a 3 px #f97519 border.
        val plateFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xF0190D10.toInt() }
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), radius, radius, plateFill)
        val plateBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = 0xFFF97519.toInt()
        }
        canvas.drawRoundRect(RectF(x, y, x + width, y + height), radius, radius, plateBorder)

        val medalX = x + width / 2f
        val medalY = y + 22f
        val medalFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF97519.toInt() }
        canvas.drawCircle(medalX, medalY, 14f, medalFill)
        val medalBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = 0xFFFFD27A.toInt()
        }
        canvas.drawCircle(medalX, medalY, 14f, medalBorder)
        val star = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("\u2605", medalX, medalY + 6f, star)

        val caption = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFAD68.toInt()
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("TOP 40", medalX, y + 53f, caption)

        val rankText = "#$rank"
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        var rankSize = 42f
        val maxRankWidth = width - 16f
        rankPaint.textSize = rankSize
        while (rankSize > 12f && rankPaint.measureText(rankText) > maxRankWidth) {
            rankSize -= 1f
            rankPaint.textSize = rankSize
        }
        canvas.drawText(rankText, medalX, y + 101f, rankPaint)
    }

    /** Draws text at [x]/[y] (baseline), shrinking the font and ellipsizing to fit [maxWidth]. */
    private fun drawFitted(
        canvas: Canvas,
        text: String,
        x: Float,
        y: Float,
        sizePx: Float,
        color: Int,
        bold: Boolean,
        maxWidth: Float,
        centered: Boolean = false
    ) {
        if (text.isBlank()) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = sizePx
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }
        var t = text
        if (paint.measureText(t) > maxWidth) {
            paint.textSize = sizePx * 0.78f
        }
        if (paint.measureText(t) > maxWidth) {
            var lo = 1
            var hi = t.length
            var best = "\u2026"
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                val cand = t.substring(0, mid).trimEnd() + "\u2026"
                if (paint.measureText(cand) <= maxWidth) {
                    best = cand
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            t = best
        }
        val drawX = if (centered) x - paint.measureText(t) / 2f else x
        canvas.drawText(t, drawX, y, paint)
    }

}
