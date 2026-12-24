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
              {"id":12097475,"url":"https://image.civitai.com/x/original=true/abc.jpeg","width":1520,"height":1952,"type":"image","postId":2669960,"stats":{"likeCount":17310},"meta":{"prompt":"a girl"}},
              {"id":7,"url":"https://image.civitai.com/x/original=true/def.mp4","width":832,"height":1216,"type":"video","stats":{},"meta":{"prompt":"a cat"}}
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
    fun `the feed url carries the sort, the next page, the metadata request and the nsfw filter`() {
        val first = CivitaiApi.feedUrl(CivitaiSort.HOT, null, includeNsfw = false)
        assertTrue(first.startsWith("https://civitai.com/api/v1/images?limit=30"))
        assertTrue(first.contains("sort=Hot"))
        // Every page asks for the images' generation metadata, prompts included
        assertTrue(first.contains("withMeta=true"))
        assertTrue(!first.contains("nsfw"))

        val paged = CivitaiApi.feedUrl(CivitaiSort.MOST_REACTIONS, "feed:23320:16382509", includeNsfw = false)
        assertTrue(paged.contains("sort=Most+Reactions"))
        assertTrue(paged.contains("cursor=feed%3A23320%3A16382509"))

        // The NSFW switch widens the feed to the API's widest level
        assertTrue(CivitaiApi.feedUrl(CivitaiSort.NEWEST, null, includeNsfw = true).contains("nsfw=X"))
    }

    @Test
    fun `the meta object carries the prompts`() {
        val page = CivitaiApi.parsePage(
            """
            {"items":[
              {"id":1,"url":"https://image.civitai.com/x/original=true/a.jpeg","meta":{"prompt":"a girl","negativePrompt":"lowres, blurry"}},
              {"id":2,"url":"https://image.civitai.com/x/original=true/b.jpeg","meta":{"prompt":"no negative here"}}
            ]}
            """
        )
        assertEquals("a girl", page.images[0].prompt)
        assertEquals("lowres, blurry", page.images[0].negativePrompt)
        assertEquals("no negative here", page.images[1].prompt)
        assertNull(page.images[1].negativePrompt)
    }

    @Test
    fun `images without generation metadata leave the feed`() {
        val page = CivitaiApi.parsePage(
            """
            {"items":[
              {"id":1,"url":"https://image.civitai.com/x/original=true/a.jpeg","meta":{"prompt":"kept"}},
              {"id":2,"url":"https://image.civitai.com/x/original=true/b.jpeg","meta":null},
              {"id":3,"url":"https://image.civitai.com/x/original=true/c.jpeg"},
              {"id":4,"url":"https://image.civitai.com/x/original=true/d.jpeg","meta":"not json"}
            ],"metadata":{"nextCursor":"feed:1:4"}}
            """
        )
        // Only the image with metadata survives; the cursor still carries on
        assertEquals(listOf(1L), page.images.map { it.id })
        assertEquals("feed:1:4", page.nextCursor)
    }

    @Test
    fun `meta carried as a JSON string is parsed too`() {
        val page = CivitaiApi.parsePage(
            """
            {"items":[
              {"id":1,"url":"https://image.civitai.com/x/original=true/a.jpeg","meta":"{\"prompt\":\"string meta\",\"negativePrompt\":\"\"}"}
            ]}
            """
        )
        assertEquals("string meta", page.images[0].prompt)
        // An empty prompt counts as none
        assertNull(page.images[0].negativePrompt)
    }
}