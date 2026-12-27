package app.ontime

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import app.ontime.rules.Kind
import app.ontime.rules.Line
import app.ontime.rules.LineTable
import app.ontime.rules.Stop
import app.ontime.rules.linesAlong
import app.ontime.text.isNight
import app.ontime.text.linesOf

/** Verifies the bundled data files. The working directory is app/. */
class FilesTest {
    @Test fun `the line list is complete`() {
        val l = LineTable.parse(File("src/main/assets/lines.json").readText())
        assertTrue(l.lines.size > 300)
        assertTrue(l.date > 20260000)
        assertEquals(l.lines.size, l.lines.map { it.route }.toSet().size)
        LineTable.use(l)
        assertEquals(listOf("M1", "M2", "M3", "M4"), linesOf(Kind.SUBWAY).map { it.sn })
        assertEquals("BKK_3040", Line(TRAM_4).route) // without a stored route id
        assertEquals(listOf("4", "6"), linesAlong(listOf(STOP_A.copy(routes = listOf("BKK_3040", "BKK_3060")))).map { it.sn })
        // A line serving only one of three stops is not included
        val three = listOf("BKK_3040,BKK_3060", "BKK_3040,BKK_3060", "BKK_3040,BKK_3190").mapIndexed { i, r -> Stop("$i", "$i", routes = r.split(",")) }
        assertEquals(listOf("4" to 3, "6" to 2), linesAlong(three).map { it.sn to it.at.size })
        assertTrue(isNight(linesOf(Kind.BUS, night = true).first()))
    }

    /** Texts by name; plural forms as "name/quantity". */
    private fun texts(folder: String): Map<String, String> {
        val d = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/$folder/strings.xml"))
        fun all(tag: String) = d.getElementsByTagName(tag).let { n -> (0 until n.length).map { n.item(it) as org.w3c.dom.Element } }
        return all("string").associate { it.getAttribute("name") to it.textContent } +
            all("item").associate { (it.parentNode as org.w3c.dom.Element).getAttribute("name") + "/" + it.getAttribute("quantity") to it.textContent }
    }

    @Test fun `Hungarian and English have the same texts with the same placeholders`() {
        val hu = texts("values")
        val en = texts("values-en")
        assertEquals(hu.keys, en.keys)
        fun holes(s: String?) = Regex("%(\\d\\$)?[sd]").findAll(s.orEmpty()).map { it.value }.sorted().toList()
        hu.keys.forEach { assertEquals(it, holes(hu[it]), holes(en[it])) }
    }
}
