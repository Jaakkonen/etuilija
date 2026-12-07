package fi.jaakkonen.etuilija.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Every language the app declares is complete: each text has a translation with the same
 * placeholders, and plurals have the forms the language needs.
 */
class TranslationsTest {

    private val res = File("src/main/res")

    /** Texts of one values directory: strings by name, and plurals as "name/quantity". */
    private fun texts(dir: String): Map<String, String> {
        val file = res.resolve("$dir/strings.xml")
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement
        val out = linkedMapOf<String, String>()
        root.elements("string").filter { it.getAttribute("translatable") != "false" }
            .forEach { out[it.getAttribute("name")] = it.textContent }
        root.elements("plurals").forEach { plural ->
            plural.elements("item").forEach { out["${plural.getAttribute("name")}/${it.getAttribute("quantity")}"] = it.textContent }
        }
        return out
    }

    private fun Element.elements(tag: String): List<Element> {
        val nodes = getElementsByTagName(tag)
        return (0 until nodes.length).map { nodes.item(it) as Element }
    }

    private fun placeholders(text: String) = Regex("""%\d+\$[sd]""").findAll(text).map { it.value }.toSortedSet()

    /** Plurals are compared by name; each language has its own set of quantities. */
    private fun Map<String, String>.byName() = entries.groupBy({ it.key.substringBefore('/') }, { it.value })

    @Test
    fun finnishTranslatesEveryTextWithTheSamePlaceholders() {
        val english = texts("values").byName()
        val finnish = texts("values-fi").byName()
        assertEquals("Texts without a Finnish translation, or Finnish texts nobody uses", english.keys, finnish.keys)
        for ((name, variants) in english) {
            val expected = variants.flatMap(::placeholders).toSortedSet()
            finnish.getValue(name).forEach { text ->
                assertEquals("Placeholders of $name in Finnish", expected, placeholders(text))
            }
        }
    }

    @Test
    fun pluralsHaveTheFormsEachLanguageNeeds() {
        for (dir in listOf("values", "values-fi")) {
            val quantities = texts(dir).keys.filter { '/' in it }.groupBy({ it.substringBefore('/') }, { it.substringAfter('/') })
            quantities.forEach { (name, forms) -> assertEquals("$dir $name", setOf("one", "other"), forms.toSet()) }
        }
    }

    /** The per-app language list, the packaged languages and the translations must agree. */
    @Test
    fun declaredLanguagesMatchTheTranslations() {
        val localeConfig = Regex("""android:name="(\w+)"""").findAll(res.resolve("xml/locales_config.xml").readText())
            .map { it.groupValues[1] }.toSet()
        val packaged = Regex("""resourceConfigurations \+= listOf\(([^)]*)\)""").find(File("build.gradle.kts").readText())!!
            .groupValues[1].split(',').map { it.trim().trim('"') }.toSet()
        val translated = res.listFiles()!!.map { it.name }.filter { it.startsWith("values-") && res.resolve("${it}/strings.xml").isFile }
            .map { it.removePrefix("values-") }.toSet() + "en"
        assertEquals(localeConfig, packaged)
        assertEquals(localeConfig, translated)
        assertTrue(File("src/main/AndroidManifest.xml").readText().contains("""android:localeConfig="@xml/locales_config""""))
    }
}
