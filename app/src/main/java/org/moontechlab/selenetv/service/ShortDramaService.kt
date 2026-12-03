package org.moontechlab.selenetv.service

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.moontechlab.selenetv.model.ShortDrama
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * 红果短剧单源推荐。
 *
 * 请求结构参考用户提供的 LunaTV-Car APK：req_scene=short_play，
 * 数据只取 data.video_data，不把其它 CMS 搜索源拼进短剧列表。
 */
object ShortDramaService {
    private const val TAG = "ShortDramaService"
    private const val API_URL =
        "https://api5-normal-sinfonlineb.fqnovel.com/reading/distribution/category/landpage/v/" +
            "?aid=8662&app_name=novelread&version_code=73532&device_platform=android&os=android"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun getRecommendations(offset: Int = 0, limit: Int = 24): List<ShortDrama> =
        withContext(Dispatchers.IO) {
            val body = """
                {
                  "req_scene": "short_play",
                  "offset": ${offset.coerceAtLeast(0)},
                  "limit": ${limit.coerceIn(1, 50)},
                  "req_type": "only_content",
                  "need_selector_panel": false,
                  "client_req_type": "default",
                  "session_id": "",
                  "filter_ids": "",
                  "select_items": {
                    "genre": ["default"],
                    "sort": ["online_time"],
                    "gender": [],
                    "category_dim_theme": [],
                    "category_dim_role": [],
                    "category_dim_epoch": [],
                    "online_time": [],
                    "creation_status": []
                  }
                }
            """.trimIndent()

            val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("User-Agent", "com.dragon.read/7.3.5.32 (Linux; Android 14; zh_CN)")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-XS-From-Web", "1")
                setRequestProperty("Sdk-Version", "2")
            }

            try {
                connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body) }
                val status = connection.responseCode
                val responseText = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    .orEmpty()

                if (status !in 200..299) {
                    throw IOException("红果短剧接口请求失败：HTTP " + status)
                }

                val root = json.parseToJsonElement(responseText) as? JsonObject
                    ?: throw IOException("红果短剧接口返回格式不正确")
                val data = root["data"].asObject() ?: root
                val nestedData = data["data"].asObject()
                val items = data["video_data"].asArray()
                    ?: nestedData?.get("video_data").asArray()
                    ?: root["video_data"].asArray()
                    ?: JsonArray(emptyList())

                val dramas = items.mapNotNull { item ->
                    val obj = item.asObject() ?: return@mapNotNull null
                    val id = obj.text("series_id", "id", "drama_id")
                    val title = obj.text("title", "series_name", "name")
                    if (id.isBlank() || title.isBlank()) return@mapNotNull null

                    val cover = obj.text("cover", "horiz_cover", "series_cover", "cover_url")
                    val episodeCount = obj.number("episode_cnt", "total_episodes", "episode_count")
                    val score = obj.decimal("score", "rating")
                    val category = when {
                        obj.flag("comic_series") -> "漫剧"
                        obj.flag("ai_series") -> "AI剧"
                        else -> "真人剧"
                    }

                    ShortDrama(
                        id = id,
                        title = title,
                        cover = cover,
                        episodeCount = episodeCount,
                        score = score,
                        description = obj.text("video_desc", "series_intro", "intro"),
                        categoryName = category,
                    )
                }.distinctBy { it.id }

                Log.d(TAG, "红果短剧推荐加载完成：" + dramas.size + " 条，offset=" + offset)
                dramas
            } catch (e: Exception) {
                Log.e(TAG, "红果短剧推荐加载失败", e)
                throw e
            } finally {
                connection.disconnect()
            }
        }

    private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject
    private fun JsonElement?.asArray(): JsonArray? = this as? JsonArray

    private fun JsonObject.text(vararg keys: String): String =
        keys.firstNotNullOfOrNull { key ->
            this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
        }.orEmpty()

    private fun JsonObject.number(vararg keys: String): Int =
        keys.firstNotNullOfOrNull { key ->
            this[key]?.jsonPrimitive?.intOrNull
                ?: this[key]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
        } ?: 0

    private fun JsonObject.decimal(vararg keys: String): Double =
        keys.firstNotNullOfOrNull { key ->
            this[key]?.jsonPrimitive?.doubleOrNull
                ?: this[key]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()
        } ?: 0.0

    private fun JsonObject.flag(key: String): Boolean {
        val value = this[key]?.jsonPrimitive?.contentOrNull?.lowercase()
        return value == "1" || value == "true" || value == "yes"
    }
}
