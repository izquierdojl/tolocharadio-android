package com.izquierdojl.tolocharadio.data.local.podcasts

import android.content.Context
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Traslado de episodios completados fuera del gestor del sistema. */
class DownloadFilesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context = mockk(relaxed = true)
    private val key = DownloadKey("s1", 11L)

    private val files by lazy {
        every { context.getExternalFilesDir(any()) } returns folder.root
        DownloadFiles(context)
    }

    private fun kept() = File(folder.root, "kept/s1-11")

    @Test
    fun `renombra el archivo del directorio de la app`() {
        val source = folder.newFile("s1-11").apply { writeText("audio") }

        val uri = files.keep(key, source.absolutePath, "content://d/11")

        assertEquals("file://${kept().absolutePath}", uri)
        assertEquals("audio", kept().readText())
        assertFalse(source.exists())
        assertEquals(5L, files.size(key))
    }

    @Test
    fun `copia las descargas anteriores`() {
        every { context.contentResolver.openInputStream(any()) } returns "antiguo".byteInputStream()

        files.keep(key, "/otra/ruta", "content://d/11")

        assertEquals("antiguo", kept().readText())
    }

    @Test
    fun `una copia fallida no deja archivos a medias`() {
        every { context.contentResolver.openInputStream(any()) } returns
            object : InputStream() {
                override fun read(): Int = throw IOException("sin espacio")
            }

        assertNull(files.keep(key, null, "content://d/11"))
        assertNull(files.keptUri(key))
        assertEquals(emptyList<String>(), kept().parentFile!!.list()!!.toList())
    }

    @Test
    fun `delete borra el archivo`() {
        val source = folder.newFile("s1-11").apply { writeText("audio") }
        files.keep(key, source.absolutePath, "content://d/11")

        files.delete(key)

        assertNull(files.keptUri(key))
    }
}
