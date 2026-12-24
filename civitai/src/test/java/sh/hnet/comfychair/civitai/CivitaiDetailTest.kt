package sh.hnet.comfychair.civitai

import org.junit.Assert.assertEquals
import org.junit.Test

class CivitaiDetailTest {

    private fun image(prompt: String?, negativePrompt: String?) = CivitaiImage(
        id = 1,
        url = "https://image.civitai.com/x/original=true/a.jpeg",
        width = 832,
        height = 1216,
        postId = 0,
        isImage = true,
        likeCount = 0,
        prompt = prompt,
        negativePrompt = negativePrompt,
    )

    @Test
    fun `both prompts show, positive first, each with its copied message`() {
        val prompts = detailPrompts(image("a girl", "lowres, blurry"))
        assertEquals(
            listOf(R.string.civitai_detail_positive, R.string.civitai_detail_negative),
            prompts.map { it.labelRes },
        )
        assertEquals("a girl", prompts[0].text)
        assertEquals("lowres, blurry", prompts[1].text)
        assertEquals(R.string.civitai_copied_positive, prompts[0].copiedRes)
        assertEquals(R.string.civitai_copied_negative, prompts[1].copiedRes)
    }

    @Test
    fun `a generation without a negative shows only its positive`() {
        val prompts = detailPrompts(image("a girl", null))
        assertEquals(listOf(R.string.civitai_detail_positive), prompts.map { it.labelRes })
        assertEquals("a girl", prompts[0].text)
    }

    @Test
    fun `an image without generation data shows no prompts`() {
        assertEquals(emptyList<DetailPrompt>(), detailPrompts(image(null, null)))
    }
}