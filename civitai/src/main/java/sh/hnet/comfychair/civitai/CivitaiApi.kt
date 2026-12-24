package sh.hnet.comfychair.civitai

import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Civitai's public image feed: its models and the one request that fetches a page of it. The feed
 * needs no key; [CivitaiImagesViewModel] is its only caller. Everything Civitai lives in this
 * module (see README.md).
 */

/** How the feed is ordered; [param] is the value the API's `sort` parameter takes. */
enum class CivitaiSort(val param: String) {
    HOT("Hot"),
    MOST_REACTIONS("Most Reactions"),
    MOST_COLLECTED("Most Collected"),
    NEWEST("Newest"),
    MOST_COMMENTS("Most Comments"),
    OLDEST("Oldest"),
}

/** One image of the feed, as far as the screen cares about it. */
data class CivitaiImage(
    val id: Long,
    /** Its full URL on Civitai's CDN; [CivitaiApi.sizedUrl] narrows it to the width shown. */
    val url: String,
    /** Its intrinsic size, for the cell's aspect ratio; 0 when the API didn't say. */
    val width: Int,
    val height: Int,
    /** The post it belongs to, for opening it on civitai.com; 0 when it has none. */
    val postId: Long,
    /** False for the feed's few videos, which show a badge instead of a frame. */
    val isImage: Boolean,
    val likeCount: Int,
)

/** One page of the feed: its images, and the cursor of the next page (null at the end). */
data class CivitaiPage(val images: List<CivitaiImage>, val nextCursor: String?)

/**
 * A page failed to load. [network] tells the two cases the screen words differently: the server
 * could not be reached, or it answered with something unexpected.
 */
class CivitaiApiException(val network: Boolean, message: String?) : Exception(message)

internal object CivitaiApi {
    private const val FEED_URL = "https://civitai.com/api/v1/images"
    private const val PAGE_SIZE = 30

    // The CDN resizes on demand: ".../original=true/<file>" serves ".../width=640/<file>" instead
    private const val ORIGINAL_SEGMENT = "/original=true/"

    private val client = OkHttpClient()

    /** Fetches one page of [sort]'s feed, the page after [cursor] (null: the first page). */
    suspend fun fetchPage(sort: CivitaiSort, cursor: String?): CivitaiPage = withContext(Dispatchers.IO) {
        val url = buildString {
            append(FEED_URL)
            append("?limit=").append(PAGE_SIZE)
            append("&sort=").append(URLEncoder.encode(sort.param, "UTF-8"))
            if (cursor != null) {
                append("&cursor=").append(URLEncoder.encode(cursor, "UTF-8"))
            }
        }
        val body = try {
            client.newCall(Request.Builder().url(url).build()).execute().use { response ->
                if (!response.isSuccessful) throw CivitaiApiException(network = false, "HTTP ${response.code}")
                response.body.string()
            }
        } catch (e: CivitaiApiException) {
            throw e
        } catch (e: Exception) {
            throw CivitaiApiException(network = true, e.message)
        }
        try {
            parsePage(body)
        } catch (e: CivitaiApiException) {
            throw e
        } catch (e: Exception) {
            throw CivitaiApiException(network = false, e.message)
        }
    }

    /** Parses one page of the feed's JSON; internal for the tests. */
    internal fun parsePage(json: String): CivitaiPage {
        val root = JSONObject(json)
        // Failed answers come as {"error": {...}}, {"error": "..."} or {"message": "..."}
        root.opt("error")?.let { throw CivitaiApiException(network = false, it.toString()) }
        root.optString("message").takeIf { it.isNotEmpty() }?.let { throw CivitaiApiException(network = false, it) }
        val items = root.optJSONArray("items") ?: return CivitaiPage(emptyList(), null)
        val images = (0 until items.length()).mapNotNull { i -> parseImage(items.optJSONObject(i)) }
        val nextCursor = root.optJSONObject("metadata")?.optString("nextCursor")?.takeIf { it.isNotEmpty() }
        return CivitaiPage(images, nextCursor)
    }

    private fun parseImage(json: JSONObject?): CivitaiImage? {
        json ?: return null
        val url = json.optString("url").takeIf { it.isNotEmpty() } ?: return null
        return CivitaiImage(
            id = json.optLong("id"),
            url = url,
            width = json.optInt("width"),
            height = json.optInt("height"),
            postId = json.optLong("postId"),
            isImage = json.optString("type", "image") == "image",
            likeCount = json.optJSONObject("stats")?.optInt("likeCount") ?: 0,
        )
    }

    /**
     * [url] narrowed to about [width] pixels, so a cell pulls what it shows instead of an
     * original; URLs of another shape are returned as they are.
     */
    internal fun sizedUrl(url: String, width: Int): String =
        url.replace(ORIGINAL_SEGMENT, "/width=$width/")
}