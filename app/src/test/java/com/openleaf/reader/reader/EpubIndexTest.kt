package com.openleaf.reader.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EpubIndexTest {

    private val container = """
        <?xml version="1.0"?>
        <container xmlns="urn:oasis:names:tc:opendocument:xmlns:container" version="1.0">
          <rootfiles>
            <rootfile full-path="OEBPS/content.opf" media-type="application/oebps-package+xml"/>
          </rootfiles>
        </container>
    """.trimIndent()

    private fun opf(items: String, refs: String) = """
        <package xmlns="http://www.idpf.org/2007/opf" version="3.0">
          <manifest>$items</manifest>
          <spine>$refs</spine>
        </package>
    """.trimIndent()

    private fun key(s: String) = ArchivePageSource.naturalKey(s)

    @Test
    fun readsRootFilePath() {
        assertEquals("OEBPS/content.opf", EpubIndex.rootFilePath(container))
        assertNull(EpubIndex.rootFilePath("<container><rootfiles/></container>"))
    }

    @Test
    fun spineOrderWinsOverFileNameOrder() {
        val o = opf(
            """
            <item href="images/p3.png" media-type="image/png" id="i3"/>
            <item id="i1" href="images/p1.png" media-type="image/png"/>
            <item id="cover" href="images/cover.jpg" media-type="image/jpeg"/>
            <item id="txt" href="text/chap1.xhtml" media-type="application/xhtml+xml"/>
            """.trimIndent(),
            """
            <itemref idref="cover"/>
            <itemref idref="txt"/>
            <itemref idref="i3"/>
            <itemref idref="i1"/>
            """.trimIndent(),
        )
        val entries = listOf("OEBPS/images/p1.png", "OEBPS/images/p3.png", "OEBPS/images/cover.jpg")
        assertEquals(
            listOf("OEBPS/images/cover.jpg", "OEBPS/images/p3.png", "OEBPS/images/p1.png"),
            EpubIndex.imagePages(o, entries, "OEBPS/content.opf", ::key),
        )
    }

    @Test
    fun singleQuotesAndExtraAttributesStillParse() {
        val o = opf(
            "<item id='a' href='img/02.png' media-type='image/png' properties='page-map'/><item id=\"b\" href=\"img/10.png\" media-type=\"image/png\"/>",
            "<itemref idref='b'/><itemref idref='a'/>",
        )
        val entries = listOf("book/img/02.png", "book/img/10.png")
        assertEquals(listOf("book/img/10.png", "book/img/02.png"), EpubIndex.imagePages(o, entries, "book/content.opf", ::key))
    }

    @Test
    fun fallsBackToNaturalOrderWithoutUsableSpine() {
        val o = opf("<item id=\"x\" href=\"a.xhtml\" media-type=\"application/xhtml+xml\"/>", "<itemref idref=\"x\"/>")
        val entries = listOf("OEBPS/img/2.png", "OEBPS/img/10.png", "OEBPS/img/1.png", "OEBPS/style.css")
        assertEquals(
            listOf("OEBPS/img/1.png", "OEBPS/img/2.png", "OEBPS/img/10.png"),
            EpubIndex.imagePages(o, entries, "OEBPS/content.opf", ::key),
        )
    }

    @Test
    fun resolvesRelativeAndEscapedHrefs() {
        assertEquals("OEBPS/images/p 1.jpg", EpubIndex.resolve("images/p%201.jpg", "OEBPS/content.opf"))
        assertEquals("OEBPS/images/p.png", EpubIndex.resolve("../images/./p.png", "OEBPS/text/content.opf"))
        assertEquals("a/b.png", EpubIndex.resolve("b.png#page", "a/content.opf"))
        assertEquals("OEBPS/images/P1.PNG", EpubIndex.resolve("images/P1.PNG", "OEBPS/content.opf"))
        assertNull(EpubIndex.resolve("", "a/content.opf"))
    }

    @Test
    fun manifestAndSpineAreSeparable() {
        val o = opf("<item id=\"a\" href=\"1.png\" media-type=\"image/png\"/>", "<itemref idref=\"a\" linear=\"no\"/>")
        assertEquals(listOf(EpubIndex.Item("a", "1.png", "image/png")), EpubIndex.manifest(o))
        assertEquals(listOf("a"), EpubIndex.spine(o))
    }
}
