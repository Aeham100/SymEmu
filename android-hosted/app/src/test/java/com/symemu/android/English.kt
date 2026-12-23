package com.symemu.android

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The app's English texts for the unit tests, from res/values/strings.xml (on Android they come from the resources). */
object English {
    private val texts: Map<String, String> by lazy { read("values") }
    private val names: Map<Int, String> by lazy { R.string::class.java.fields.associate { it.getInt(null) to it.name } }

    fun read(folder: String): Map<String, String> {
        val f = listOf(File("src/main/res/$folder/strings.xml"), File("app/src/main/res/$folder/strings.xml")).first { it.exists() }
        val l = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).getElementsByTagName("string")
        return (0 until l.length).associate { i -> l.item(i).let { it.attributes.getNamedItem("name").nodeValue to plain(it.textContent) } }
    }

    /** Android's own escapes in a string resource */
    private fun plain(s: String) = Regex("""\\(.)""").replace(s) { if (it.groupValues[1] == "n") "\n" else Regex.escapeReplacement(it.groupValues[1]).removePrefix("\\") }

    fun use() { Text.lookup = { texts.getValue(names.getValue(it)) } }
}

/** a test class that reads what the app says */
abstract class Words { init { English.use() } }
