package sh.hnet.comfychair.civitai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The feed's images in memory, decoded downsampled to the width they're shown at — the app's
 * ResultThumbnails shape, for images from civitai.com instead of a ComfyUI server. The CDN does
 * the resizing ([CivitaiApi.sizedUrl]), so only what a cell shows is ever decoded; nothing is
 * written to disk.
 */
internal object CivitaiImageCache {
    // Cells are ~200 dp wide; a few MB hold a good scroll back
    private val cache = object : LruCache<String, ImageBitmap>(cacheSizeBytes()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    private fun cacheSizeBytes(): Int = minOf(24L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8).toInt()

    // Limits parallel downloads when a fast scroll queues many cells at once
    private val downloads = Semaphore(3)

    private val client = OkHttpClient()

    /** A cached image without loading; null when it isn't cached yet (or its load failed). */
    fun peek(url: String, widthPx: Int): ImageBitmap? = cache.get("$url@$widthPx")

    /**
     * [url] at about [widthPx] pixels wide, from cache when possible. Null when loading failed;
     * the cell keeps its placeholder.
     */
    suspend fun load(url: String, widthPx: Int): ImageBitmap? {
        val key = "$url@$widthPx"
        cache.get(key)?.let { return it }
        return downloads.withPermit {
            // Another caller may have loaded it while this one waited
            cache.get(key)?.let { return@withPermit it }
            val bitmap = withContext(Dispatchers.IO) {
                runCatching { fetch(url, widthPx) }.getOrNull()?.asImageBitmap()
            }
            if (bitmap != null) cache.put(key, bitmap)
            bitmap
        }
    }

    private fun fetch(url: String, widthPx: Int): Bitmap? {
        val bytes = client.newCall(Request.Builder().url(CivitaiApi.sizedUrl(url, widthPx)).build())
            .execute().use { response ->
                if (response.isSuccessful) response.body.bytes() else null
            } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, widthPx)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }

    private fun sampleSize(width: Int, height: Int, sizePx: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (w / 2 >= sizePx && h / 2 >= sizePx) {
            w /= 2
            h /= 2
            sample *= 2
        }
        return sample
    }
}