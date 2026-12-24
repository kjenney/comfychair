package sh.hnet.comfychair.civitai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CivitaiApiTest {
    @Test
    fun `parses a feed page`() {
        val page = CivitaiApi.parsePage(
            """
            {"items":[
              {"id":12097475,"url":"https://image.civitai.com/x/original=true/abc.jpeg","width":1520,"height":1952,"type":"image","postId":2669960,"stats":{"likeCount":17310}},
              {"id":7,"url":"https://image.civitai.com/x/original=true/def.mp4","width":832,"height":1216,"type":"video","stats":{}}
            ],"metadata":{"nextCursor":"feed:23320:16382509"}}
            """.trimIndent(),
        )
        assertEquals(2, page.images.size)
        val first = page.images[0]
        assertEquals(12097475L, first.id)
        assertEquals(1520, first.width)
        assertEquals(1952, first.height)
        assertEquals(2669960L, first.postId)
        assertTrue(first.isImage)
        assertEquals(17310, first.likeCount)
        assertEquals(false, page.images[1].isImage)
        assertEquals("feed:23320:16382509", page.nextCursor)
    }

    @Test
    fun `a page without a cursor ends the feed`() {
        val page = CivitaiApi.parsePage("""{"items":[],"metadata":{}}""")
        assertTrue(page.images.isEmpty())
        assertNull(page.nextCursor)
    }

    @Test
    fun `an answer without items is an empty page`() {
        val page = CivitaiApi.parsePage("""{}""")
        assertTrue(page.images.isEmpty())
        assertNull(page.nextCursor)
    }

    @Test
    fun `an error object fails the page`() {
        val error = runCatching { CivitaiApi.parsePage("""{"error":{"name":"ZodError"}}""") }.exceptionOrNull()
        assertTrue(error is CivitaiApiException)
        assertEquals(false, (error as CivitaiApiException).network)
    }

    @Test
    fun `an error string fails the page`() {
        val error = runCatching { CivitaiApi.parsePage("""{"error":"This service is temporarily unavailable"}""") }
            .exceptionOrNull()
        assertTrue(error is CivitaiApiException)
    }

    @Test
    fun `a message fails the page`() {
        val error = runCatching { CivitaiApi.parsePage("""{"message":"Sort \"Random\" is not supported"}""") }
            .exceptionOrNull()
        assertTrue(error is CivitaiApiException)
    }

    @Test
    fun `the CDN url is narrowed to the requested width`() {
        assertEquals(
            "https://image.civitai.com/x/width=640/abc.jpeg",
            CivitaiApi.sizedUrl("https://image.civitai.com/x/original=true/abc.jpeg", 640),
        )
        // URLs of another shape are kept as they are
        assertEquals("https://example.com/a.jpg", CivitaiApi.sizedUrl("https://example.com/a.jpg", 640))
    }

    @Test
    fun `the feed url carries the sort, the next page and the nsfw filter`() {
        val first = CivitaiApi.feedUrl(CivitaiSort.HOT, null, includeNsfw = false)
        assertTrue(first.startsWith("https://civitai.com/api/v1/images?limit=30"))
        assertTrue(first.contains("sort=Hot"))
        assertTrue(!first.contains("nsfw"))

        val paged = CivitaiApi.feedUrl(CivitaiSort.MOST_REACTIONS, "feed:23320:16382509", includeNsfw = false)
        assertTrue(paged.contains("sort=Most+Reactions"))
        assertTrue(paged.contains("cursor=feed%3A23320%3A16382509"))

        // The NSFW switch widens the feed to the API's widest level
        assertTrue(CivitaiApi.feedUrl(CivitaiSort.NEWEST, null, includeNsfw = true).contains("nsfw=X"))
    }
}