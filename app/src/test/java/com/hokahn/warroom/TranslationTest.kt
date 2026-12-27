package com.hokahn.warroom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Every language has the texts, icon marks and placeholders of the English file. */
class TranslationTest {
    private val res = File("src/main/res")
    private val token = Regex("""\[[a-z_]+]|%(\d+\$)?[sd%]""")
    // DiceActivity writes these after "label: ", a second colon would read wrong.
    private val noColon = listOf("who_assigns", "who_rolls", "left_count", "damaged_count", "lost_count")

    private fun texts(folder: String): Map<String, Element> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File(res, "$folder/strings.xml"))
        return listOf("string", "plurals").flatMap { tag ->
            val list = doc.getElementsByTagName(tag)
            (0 until list.length).map { list.item(it) as Element }
        }.filter { it.getAttribute("translatable") != "false" }.associateBy { it.getAttribute("name") }
    }

    private fun tokens(e: Element): List<String> {
        val all = token.findAll(e.textContent).map { it.value }.toList()
        // The number of plural forms differs between languages.
        return (if (e.tagName == "plurals") all.distinct() else all).sorted()
    }

    @Test
    fun everyLanguageMatchesEnglish() {
        val english = texts("values")
        val folders = res.list()!!.filter { it.startsWith("values-") && File(res, "$it/strings.xml").exists() }
        assertEquals(6, folders.size)
        for (folder in folders) {
            val other = texts(folder)
            assertEquals(folder, english.keys, other.keys)
            for ((name, e) in other) assertEquals("$folder $name", tokens(english.getValue(name)), tokens(e))
            for (name in noColon) assertFalse("$folder $name", other.getValue(name).textContent.any { it == ':' || it == '：' })
        }
    }
}
