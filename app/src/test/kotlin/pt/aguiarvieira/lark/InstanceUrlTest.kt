package pt.aguiarvieira.lark

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import pt.aguiarvieira.lark.data.api.InstanceUrl
import pt.aguiarvieira.lark.data.api.media

class InstanceUrlTest {
    @Test
    fun `typed addresses are normalized`() {
        assertEquals("https://nitter.net/", InstanceUrl.parse(" nitter.net ").toString())
        assertEquals("https://nitter.net/", InstanceUrl.parse("https://nitter.net/jack?x=1#m").toString())
        assertEquals("http://192.168.1.2:8080/", InstanceUrl.parse("http://192.168.1.2:8080").toString())
        assertEquals("https://nitter.net/", InstanceUrl.parse("https://me:secret@nitter.net").toString())
    }

    @Test
    fun `nonsense is rejected`() {
        listOf("", "  ", "not a url", "ftp://nitter.net", "https://").forEach { assertNull(it, InstanceUrl.parse(it)) }
    }

    @Test
    fun `media paths keep their encoding`() {
        assertEquals(
            "https://nitter.aguiarvieira.pt/pic/media%2FA.jpg%3Fname%3Dsmall",
            InstanceUrl.default.media("/pic/media%2FA.jpg%3Fname%3Dsmall"),
        )
        assertNull(InstanceUrl.default.media(null))
    }
}
