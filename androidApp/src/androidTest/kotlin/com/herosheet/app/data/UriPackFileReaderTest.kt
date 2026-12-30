package com.herosheet.app.data

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.File
import java.io.FileNotFoundException

class UriPackFileReaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val file = File(context.cacheDir, "pack.json")
    private val reader = UriPackFileReader(context)

    @After
    fun tearDown() {
        file.delete()
    }

    @Test
    fun readsTheFileAsUtf8() {
        file.writeText("""{"name":"Огненный шар"}""")
        assertEquals("""{"name":"Огненный шар"}""", reader.read(Uri.fromFile(file).toString()))
    }

    @Test
    fun aMissingFileIsAnError() {
        assertThrows(FileNotFoundException::class.java) { reader.read(Uri.fromFile(file).toString()) }
    }
}
