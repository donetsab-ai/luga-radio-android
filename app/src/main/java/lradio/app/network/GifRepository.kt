package lradio.app.network

import android.content.Context

/** Chat GIF search (site: gif_search.php, 7.7). Empty query returns trending GIFs. */
data class GifItem(
    val id: String,
    val preview: String,
    val url: String,
    val title: String
)

object GifRepository {
    suspend fun search(context: Context, query: String): List<GifItem> {
        val path = if (query.isBlank()) "gif_search.php" else "gif_search.php?q=${SiteApi.enc(query)}"
        val j = SiteApi.getJson(context, path).json ?: return emptyList()
        val arr = j.optJSONArray("items") ?: j.optJSONArray("results") ?: return emptyList()
        val out = ArrayList<GifItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val preview = o.optString("preview").trim()
            val url = o.optString("url").trim().ifBlank { preview }
            if (preview.isBlank() || url.isBlank()) continue
            out += GifItem(
                id = o.optString("id").trim(),
                preview = preview,
                url = url,
                title = o.optString("title").trim()
            )
        }
        return out
    }
}
