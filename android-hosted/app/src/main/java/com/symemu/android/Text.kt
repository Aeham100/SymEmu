// Text.kt: the app's words, in the language the user chose. Everything a person reads is a string resource (res/values*/); code
// without a Context (the catalogue, the checks, the builder) gets it here too. Unit tests read res/values/strings.xml.
package com.symemu.android

import java.io.EOFException
import java.io.IOException
import java.util.Locale
import java.util.zip.ZipException

object Text {
    /** a string resource -> its text; the app sets it to the resources of the chosen language (Look.kt) */
    @Volatile var lookup: (Int) -> String = { "" }
}

fun tr(id: Int): String = Text.lookup(id)
/** %1$s … in the text; numbers are written the same way in every language */
fun tr(id: Int, vararg a: Any?): String = String.format(Locale.ROOT, Text.lookup(id), *a)

/** what to tell the user about an error: the app's own already say it in the user's language, the system's do not */
fun why(e: Throwable): String {
    val said = e.message ?: ""
    return when {
        e is BadPack || e is QmpError -> said
        e is OutOfMemoryError -> tr(R.string.err_memory)
        e is ZipException || e is EOFException -> tr(R.string.pack_broken, "ZIP")
        e is IOException && Regex("ENOSPC|EDQUOT|EROFS|No space left").containsMatchIn("$said ${e.cause?.message}") -> tr(R.string.err_storage)
        else -> tr(R.string.err_unexpected, e.javaClass.simpleName + if (said.isEmpty()) "" else ": $said")
    }
}
