package be.capicharge.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** X.2: Adblock Plus filter syntax as CapiCharge understands it. */
class FilterSetTest {

    private fun blocks(filters: String, url: String, page: String = "news.example", type: ResourceType? = null) =
        FilterSet.parse(filters.trimIndent()).shouldBlock(url, page, type)

    @Test
    fun `host anchor matches the domain and its subdomains, not lookalikes`() {
        val f = "||ads.example.com^"
        assertTrue(blocks(f, "https://ads.example.com/banner.js"))
        assertTrue(blocks(f, "https://eu.ads.example.com/x"))
        assertTrue(blocks(f, "http://ads.example.com"))
        assertFalse(blocks(f, "https://badads.example.com/x"))
        assertFalse(blocks(f, "https://ads.example.com.evil.net/x"))
        assertFalse(blocks(f, "https://example.com/?u=ads.example.com"))
    }

    @Test
    fun `separator, wildcard and anchors`() {
        assertTrue(blocks("/banner/*/img^", "https://x.org/banner/foo/img?1"))
        assertTrue(blocks("/banner/*/img^", "https://x.org/banner/foo/img"))
        assertFalse(blocks("/banner/*/img^", "https://x.org/banner/foo/imgs"))
        assertTrue(blocks("|https://track.", "https://track.x.org/p"))
        assertFalse(blocks("|https://track.", "https://x.org/?https://track."))
        assertTrue(blocks(".gif|", "https://x.org/pixel.gif"))
        assertFalse(blocks(".gif|", "https://x.org/pixel.gif?x"))
        assertTrue(blocks("ad_banner", "https://x.org/img/AD_BANNER.png"))
    }

    @Test
    fun `regex filters`() {
        assertTrue(blocks("""/\/ads?\/[0-9]+\//""", "https://x.org/ad/123/x.js"))
        assertFalse(blocks("""/\/ads?\/[0-9]+\//""", "https://x.org/ad/abc/x.js"))
    }

    @Test
    fun `exceptions and important`() {
        val f = """
            ||cdn.example^
            @@||cdn.example/player/
        """
        assertTrue(blocks(f, "https://cdn.example/ads/x.js"))
        assertFalse(blocks(f, "https://cdn.example/player/x.js"))
        val g = """
            ||cdn.example^${'$'}important
            @@||cdn.example/player/
        """
        assertTrue(blocks(g, "https://cdn.example/player/x.js"))
    }

    @Test
    fun `third-party and domain options`() {
        val f = "||tracker.net^\$third-party"
        assertTrue(blocks(f, "https://tracker.net/p", page = "news.example"))
        assertFalse(blocks(f, "https://tracker.net/p", page = "www.tracker.net"))
        val g = "/promo/\$domain=a.com|~shop.a.com"
        assertTrue(blocks(g, "https://cdn.x/promo/1", page = "www.a.com"))
        assertFalse(blocks(g, "https://cdn.x/promo/1", page = "shop.a.com"))
        assertFalse(blocks(g, "https://cdn.x/promo/1", page = "b.com"))
    }

    @Test
    fun `type options, with unknown types counting as script or xhr`() {
        val f = "/ads.\$script"
        assertTrue(blocks(f, "https://x.org/ads.js", type = ResourceType.SCRIPT))
        assertFalse(blocks(f, "https://x.org/ads.png", type = ResourceType.IMAGE))
        assertTrue(blocks(f, "https://x.org/ads.php", type = null))
        val g = "/ads.\$image"
        assertFalse(blocks(g, "https://x.org/ads.php", type = null))
        // "Every third-party ping" (EasyPrivacy) once blocked every request of unknown type.
        assertFalse(blocks("*\$ping,third-party", "https://embed.video.example/sdk?brand=x", type = null))
        val h = "/ads.\$~image"
        assertTrue(blocks(h, "https://x.org/ads.js", type = ResourceType.SCRIPT))
        assertFalse(blocks(h, "https://x.org/ads.png", type = ResourceType.IMAGE))
    }

    @Test
    fun `unsupported filters are skipped, not applied too widely`() {
        assertFalse(blocks("||popup.example^\$popup", "https://popup.example/x"))
        assertFalse(blocks("||site.example^\$csp=script-src 'none'", "https://site.example/x"))
        assertFalse(blocks("||site.example^\$redirect=noopjs", "https://site.example/x"))
        assertFalse(blocks("||site.example^\$document", "https://site.example/x"))
        assertFalse(blocks("\$third-party,~script,~image,~stylesheet,~font,~media,~subdocument,~xmlhttprequest,~other", "https://a.b/"))
    }

    @Test
    fun `document exception allows the whole page`() {
        val f = FilterSet.parse("||cdn.example^\n@@||safe.example^\$document")
        assertTrue(f.pageAllowed("www.safe.example"))
        assertFalse(f.pageAllowed("news.example"))
    }

    @Test
    fun `cosmetic filters for every site, one site, and exceptions`() {
        val f = FilterSet.parse(
            """
            ##.ad-banner
            ###sponsored
            example.com##.promo
            ~shop.example.com##.everywhere-but-shop
            example.com#@#.ad-banner
            other.org##div:has-text(Ad)
            other.org#?#.x
            other.org##+js(set, a, 1)
            """.trimIndent(),
        )
        val other = f.cosmeticCss("www.other.org")
        assertTrue(".ad-banner" in other)
        assertTrue("#sponsored" in other)
        assertTrue(".everywhere-but-shop" in other)
        assertFalse(".promo" in other)
        assertFalse("has-text" in other)
        assertFalse("+js" in other)

        val example = f.cosmeticCss("news.example.com")
        assertTrue(".promo" in example)
        assertFalse(".ad-banner" in example)
        assertTrue("#sponsored" in example)
        assertFalse(".everywhere-but-shop" in f.cosmeticCss("shop.example.com"))
        assertTrue(example.trim().lines().all { it.endsWith("{display:none!important}") })
    }

    @Test
    fun `elemhide and generichide exceptions`() {
        val f = FilterSet.parse(
            """
            ##.ad
            plain.org##.site-ad
            @@||plain.org^${'$'}generichide
            @@||clean.org^${'$'}elemhide
            """.trimIndent(),
        )
        assertEquals("", f.cosmeticCss("clean.org"))
        val plain = f.cosmeticCss("plain.org")
        assertTrue(".site-ad" in plain)
        assertFalse(".ad{" in plain || ".ad," in plain)
    }

    @Test
    fun `css groups hold at most 20 selectors`() {
        val css = FilterSet.css((1..45).map { ".a$it" })
        assertEquals(3, css.trim().lines().size)
    }

    @Test
    fun `list date comes from Last modified`() {
        val f = FilterSet.parse("[Adblock Plus 2.0]\n! Last modified: 03 Dec 2026 11:31 UTC\n||a.b^")
        assertEquals(1796297460000L, f.lastModified)
    }

    @Test
    fun `sites and hosts`() {
        assertEquals("nieuwsblad.be", Domains.siteOf("m.nieuwsblad.be"))
        assertEquals("bbc.co.uk", Domains.siteOf("www.bbc.co.uk"))
        assertEquals("192.168.1.2", Domains.siteOf("192.168.1.2"))
        assertEquals("www.vrt.be", Domains.hostOf("https://user@WWW.vrt.be:443/vrtnws?x"))
        assertEquals("vrt.be", Domains.siteOfUrl("https://www.vrt.be/"))
    }

    @Test
    fun `request types from headers and extension`() {
        assertEquals(ResourceType.SCRIPT, RequestTypes.of("https://a.b/x", mapOf("sec-fetch-dest" to "script")))
        assertEquals(ResourceType.IMAGE, RequestTypes.of("https://a.b/p", mapOf("Accept" to "image/avif,image/webp,*/*")))
        assertEquals(ResourceType.SCRIPT, RequestTypes.of("https://a.b/lib/app.js?v=2", emptyMap()))
        assertEquals(ResourceType.IMAGE, RequestTypes.of("https://a.b/p.GIF#x", emptyMap()))
        assertEquals(null, RequestTypes.of("https://a.b/collect?v=1", mapOf("Accept" to "*/*")))
        assertEquals(null, RequestTypes.of("https://cdn.example.com", emptyMap()))
    }

    /** The bundled lists themselves: they parse, and block what they're meant to. */
    @Test
    fun `bundled EasyList and EasyPrivacy`() {
        val dir = java.io.File("src/main/assets/adblock")
        val started = System.nanoTime()
        val f = FilterSet.parse(java.io.File(dir, "easylist.txt").readText(), java.io.File(dir, "easyprivacy.txt").readText())
        val parseMs = (System.nanoTime() - started) / 1_000_000
        println("Parsed ${f.networkRuleCount} network and ${f.cosmeticRuleCount} cosmetic filters in $parseMs ms")
        assertTrue(f.networkRuleCount > 30_000)
        assertNotNull(f.lastModified)

        val page = "www.nieuwsblad.be"
        assertTrue(f.shouldBlock("https://securepubads.g.doubleclick.net/tag/js/gpt.js", page, ResourceType.SCRIPT))
        assertTrue(f.shouldBlock("https://www.google-analytics.com/g/collect?v=2&tid=G-X", page, null))
        assertTrue(f.shouldBlock("https://www.googletagmanager.com/gtag/js?id=G-X", page, ResourceType.SCRIPT))
        assertFalse(f.shouldBlock("https://www.nieuwsblad.be/static/main.css", page, ResourceType.STYLESHEET))
        assertFalse(f.shouldBlock("https://www.vrt.be/vrtnws/nl/", page, ResourceType.SUBDOCUMENT))
        assertFalse(f.shouldBlock("https://fonts.gstatic.com/s/inter/v12/x.woff2", page, ResourceType.FONT))
        assertFalse(f.shouldBlock("https://www.youtube.com/embed/abc", page, ResourceType.SUBDOCUMENT))
        // Seen on hln.be: the video player and a video segment must load.
        assertFalse(f.shouldBlock("https://embed.mychannels.video/sdk?brand=hln", "www.hln.be", null))
        assertFalse(f.shouldBlock("https://sf-video.dpgmedia.net/a-640-600/00000/a-640-600_00001.ts", "www.hln.be", null))

        val css = f.cosmeticCss(page)
        println("Hiding CSS for $page: ${css.length / 1024} KB")
        assertTrue(css.isNotEmpty())

        // Speed: a page makes a hundred or more requests, each checked on WebView's network thread.
        val urls = listOf(
            "https://www.nieuwsblad.be/cnt/dmf20261203_9?x=1", "https://cdn.example.com/assets/app.3f2a.js",
            "https://images.example.net/photo/1200x800/abc.jpg", "https://securepubads.g.doubleclick.net/gampad/ads?iu=x",
        )
        val t = System.nanoTime()
        repeat(2500) { i -> f.shouldBlock(urls[i % urls.size], page, null) }
        val perRequestUs = (System.nanoTime() - t) / 2500 / 1000
        println("Checking a request takes $perRequestUs µs")
        assertTrue("checking a request takes $perRequestUs µs", perRequestUs < 500)
    }
}
