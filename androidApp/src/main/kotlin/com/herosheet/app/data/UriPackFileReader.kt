package com.herosheet.app.data

import android.content.Context
import android.net.Uri
import com.herosheet.app.domain.PackFileReader
import dev.zacsweers.metro.Inject

/** Storage Access Framework documents: the picker grants the app access to the one file. */
@Inject
class UriPackFileReader(
    private val context: Context,
) : PackFileReader {
    override fun read(uri: String): String =
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("The file could not be opened")
}
