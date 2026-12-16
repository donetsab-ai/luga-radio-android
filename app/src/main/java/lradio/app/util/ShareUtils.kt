package lradio.app.util

import android.content.Context
import android.content.Intent
import lradio.app.network.SiteApi

/** Sharing helpers matching the site's deep links (7.15). */
object ShareUtils {
    private const val SITE_PAGE_BASE = "https://lradio.in/new/index.php?page="

    fun trackUrl(trackName: String): String =
        SITE_PAGE_BASE + "track&t=" + SiteApi.enc(trackName)

    fun episodeUrl(title: String): String =
        SITE_PAGE_BASE + "episode&title=" + SiteApi.enc(title)

    fun mixShowUrl(author: String, title: String): String =
        SITE_PAGE_BASE + "podcasts&show=" + SiteApi.enc(author) + "&show_title=" + SiteApi.enc(title)

    fun battleUrl(battleId: String): String =
        SITE_PAGE_BASE + "battle&id=" + SiteApi.enc(battleId)

    fun share(context: Context, text: String, subject: String = "Luga Radio") {
        val t = text.trim()
        if (t.isBlank()) return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, t)
        }
        val chooser = Intent.createChooser(send, "Share via").apply {
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
