package org.moontechlab.selenetv.service

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import org.moontechlab.selenetv.model.ShortDrama
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

data class ShortDramaPage(
    val items: List<ShortDrama>,
    val hasMore: Boolean,
)

/**
 * 红果短剧目录服务。
 *
 * 不再请求之前容易被风控返回空 body 的 App landpage API；
 * 列表和榜单统一读取 hongguoduanju.com 的公开网页数据，
 * 与用户参考 APP 的「分类 / 四榜 / 海报网格」结构一致。
 */
object ShortDramaService {
    private const val SITE = "https://hongguoduanju.com"
    private const val WEB_UA =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 18_7 like Mac OS X) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/26.6 Mobile/15E148 Safari/604.1"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .callTimeout(24, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun category(category: String, page: Int): ShortDramaPage = withContext(Dispatchers.IO) {
        require(page in 1..100)
        if (category == "all") {
            val types = listOf("real-drama", "comic-drama", "ai-drama")
            val pages = types.mapNotNull { type ->
                runCatching { parseCategory(fetch("$SITE/category/$type?page=$page"), page) }.getOrNull()
            }
            if (pages.isEmpty()) throw IOException("红果短剧分类暂时无法连接，请稍后重试")
            ShortDramaPage(
                items = pages.flatMap { it.items }.distinctBy { it.id },
                hasMore = pages.any { it.hasMore },
            )
        } else {
            parseCategory(fetch("$SITE/category/$category?page=$page"), page)
        }
    }

    suspend fun ranking(board: String, page: Int): ShortDramaPage = withContext(Dispatchers.IO) {
        require(page in 1..100)
        val allowed = setOf("hot-drama", "hot-real-drama", "hot-comic-drama", "hot-ai-drama")
        if (board !in allowed) throw IOException("未知的短剧榜单")
        parseRanking(fetch("$SITE/rank/$board?page=$page"), page, board)
    }

    private fun fetch(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", WEB_UA)
            .header("Referer", "$SITE/")
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .header("Accept-Language", "zh-CN,zh;q=0.9")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("红果短剧请求失败（HTTP ${response.code}）")
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) throw IOException("红果短剧返回空数据")
            if (body.length > 12 * 1024 * 1024) throw IOException("红果短剧页面数据过大")
            return body
        }
    }

    private fun parseCategory(html: String, page: Int): ShortDramaPage {
        val router = extractRouter(html)
        val loader = router.optJSONObject("loaderData")
            ?: throw IOException("短剧分类页面缺少数据")
        val node = loader.optJSONObject("category_\$")
            ?: loader.keys().asSequence().mapNotNull { loader.optJSONObject(it) }
                .firstOrNull { it.has("recommendList") }
            ?: throw IOException("短剧分类数据结构已变化")
        if (node.has("isSuccess") && !node.optBoolean("isSuccess")) {
            throw IOException("红果短剧分类暂不可用")
        }
        val rows = node.optJSONArray("recommendList") ?: throw IOException("短剧分类列表为空")
        val pagination = node.optJSONObject("pagination")
        val totalPages = pagination?.optInt("totalPages", page) ?: page
        val items = (0 until rows.length()).mapNotNull { index ->
            rows.optJSONObject(index)?.let(::categoryItem)
        }.filter { it.id.isNotBlank() && it.title.isNotBlank() }.distinctBy { it.id }
        if (items.isEmpty() && page == 1) throw IOException("红果短剧分类暂时没有可显示内容")
        return ShortDramaPage(items, items.isNotEmpty() && page < totalPages.coerceAtMost(100))
    }

    // Rank pages serialize their payload under rank_{board}/page in deferred router scripts.
    private fun parseRanking(html: String, page: Int, board: String): ShortDramaPage {
        val routeKey = "rank_$board/page"
        val document = Jsoup.parse(html)
        for (script in document.select("script[data-fn-name][data-fn-args]")) {
            val name = script.attr("data-fn-name")
            if (name != "r" && name != "mergeLoaderData") continue
            val args = runCatching { JSONArray(script.attr("data-fn-args")) }.getOrNull() ?: continue
            if (args.optString(0) != routeKey) continue
            val raw: Any? = when {
                name == "r" && args.optString(1) == "content" -> args.opt(2)
                name == "mergeLoaderData" -> {
                    val entries = args.optJSONArray(1)
                    (0 until (entries?.length() ?: 0)).asSequence()
                        .mapNotNull { entries?.optJSONObject(it) }
                        .firstOrNull {
                            it.optString("key") == "content" &&
                                it.optString("routerDataFnName") == "p"
                        }?.optJSONArray("routerDataFnArgs")?.opt(0)
                }
                else -> null
            }
            val payload = when (raw) {
                is JSONObject -> raw
                is String -> runCatching { JSONObject(raw) }.getOrNull()
                else -> null
            } ?: continue
            if (!payload.optBoolean("isSuccess", true)) throw IOException("红果短剧榜单暂不可用")
            val rows = payload.optJSONArray("rankList") ?: continue
            val pagination = payload.optJSONObject("pagination")
            val totalPages = pagination?.optInt("totalPages", page) ?: page
            val items = (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let(::rankingItem)
            }.filter { it.id.isNotBlank() && it.title.isNotBlank() }.distinctBy { it.id }
            if (items.isEmpty() && page == 1) throw IOException("红果短剧榜单暂时没有内容")
            return ShortDramaPage(items, items.isNotEmpty() && page < totalPages.coerceAtMost(100))
        }

        // 部分页面会直接输出卡片 HTML，作为延迟数据脚本缺失时的兜底。
        val cards = document.select("article[aria-labelledby^=rank-title-]")
        val items = cards.mapNotNull { article ->
            val headingId = article.attr("aria-labelledby")
            val id = headingId.removePrefix("rank-title-")
            val title = article.getElementById(headingId)?.text().orEmpty()
            val cover = article.selectFirst("img[src]")?.attr("src").orEmpty()
            if (id.isBlank() || title.isBlank()) null else ShortDrama(
                id = id,
                title = title,
                cover = cleanUrl(cover),
                description = article.selectFirst("p[class*=description-]")?.text().orEmpty(),
                heat = article.selectFirst("p[class*=metrics-]")?.text().orEmpty(),
                rank = article.selectFirst("[class*=badge-number-]")?.text()?.toIntOrNull(),
            )
        }
        if (items.isNotEmpty()) return ShortDramaPage(items, false)
        throw IOException("红果短剧榜单页面格式已变化，请更新后重试")
    }

    private fun categoryItem(row: JSONObject): ShortDrama {
        val count = row.optInt(
            "episode_cnt",
            row.optJSONObject("series_episode_info")?.optInt("episode_cnt", 0) ?: 0,
        )
        val tags = row.optJSONArray("tags") ?: JSONArray()
        return ShortDrama(
            id = row.string("series_id"),
            title = row.string("series_name").ifBlank { row.string("series_title") },
            cover = cleanUrl(row.string("series_cover")),
            episodeCount = count,
            description = row.string("series_intro"),
            tags = tagsText(tags),
        )
    }

    private fun rankingItem(row: JSONObject): ShortDrama {
        val tags = row.optJSONArray("tags") ?: JSONArray()
        val count = row.optInt("episodeCount", row.optJSONArray("episodeVids")?.length() ?: 0)
        return ShortDrama(
            id = row.string("seriesId").ifBlank { row.string("id") },
            title = row.string("title"),
            cover = cleanUrl(row.string("cover")),
            episodeCount = count,
            description = row.string("description"),
            heat = row.string("heatText"),
            tags = tagsText(tags),
            rank = row.optInt("rank").takeIf { it > 0 },
        )
    }

    private fun tagsText(tags: JSONArray): String =
        (0 until minOf(tags.length(), 5)).mapNotNull { index ->
            val item = tags.opt(index)
            when (item) {
                is JSONObject -> item.string("name").takeIf { it.isNotBlank() }
                else -> item?.toString()?.takeIf { it.isNotBlank() && it != "null" }
            }
        }.joinToString(" · ")

    private fun extractRouter(html: String): JSONObject {
        val marker = html.indexOf("_ROUTER_DATA")
        if (marker < 0) throw IOException("红果短剧页面没有嵌入目录数据")
        val first = html.indexOf('{', marker)
        if (first < 0) throw IOException("红果短剧页面数据格式错误")
        var depth = 0
        var quoted = false
        var escaped = false
        for (index in first until html.length) {
            val char = html[index]
            if (quoted) {
                if (escaped) escaped = false
                else if (char == '\\') escaped = true
                else if (char == '"') quoted = false
                continue
            }
            when (char) {
                '"' -> quoted = true
                '{', '[' -> depth++
                '}', ']' -> {
                    depth--
                    if (depth == 0) return JSONObject(html.substring(first, index + 1))
                }
            }
        }
        throw IOException("红果短剧页面数据不完整")
    }

    private fun cleanUrl(value: String): String =
        value.replace("\\/", "/")
            .replace("\\u002F", "/", ignoreCase = true)
            .replace("\\u0026", "&", ignoreCase = true)
            .replace("&amp;", "&")

    private fun JSONObject.string(key: String): String =
        if (isNull(key)) "" else optString(key, "").trim()
}
