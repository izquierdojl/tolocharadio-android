package com.izquierdojl.tolocharadio.domain.updates

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Comparación de versiones para actualizaciones (spec 0066, FR-003). */
class VersionComparisonTest {
    @Test
    fun `normaliza etiqueta con v y tripleta limpia`() {
        assertEquals("1.31.0", VersionComparison.normalizar("v1.31.0"))
        assertEquals("1.31.0", VersionComparison.normalizar("V1.31.0"))
        assertEquals("1.31.0", VersionComparison.normalizar("  v1.31.0 "))
    }

    @Test
    fun `normaliza version local de dos componentes rellenando con ceros`() {
        assertEquals("1.0.0", VersionComparison.normalizar("1.0"))
        assertEquals("2.0.0", VersionComparison.normalizar("2"))
    }

    @Test
    fun `ignora sufijos de pre-release y de build`() {
        assertEquals("1.2.3", VersionComparison.normalizar("v1.2.3-rc1"))
        assertEquals("1.2.3", VersionComparison.normalizar("1.2.3+21"))
        assertEquals("0.10.1", VersionComparison.normalizar("0.10.1+21"))
    }

    @Test
    fun `etiqueta invalida devuelve null`() {
        assertNull(VersionComparison.normalizar(""))
        assertNull(VersionComparison.normalizar("v"))
        assertNull(VersionComparison.normalizar("v1.2.x"))
        assertNull(VersionComparison.normalizar("1.2.3.4"))
        assertNull(VersionComparison.normalizar("-1.2.3"))
    }

    @Test
    fun `esMayor solo cuando la candidata supera a la instalada`() {
        assertTrue(VersionComparison.esMayor("v0.11.0", "0.10.1"))
        assertTrue(VersionComparison.esMayor("1.0.1", "1.0"))
        assertFalse(VersionComparison.esMayor("v0.10.1", "0.10.1+21"))
        assertFalse(VersionComparison.esMayor("v0.9.0", "0.10.1"))
        assertFalse(VersionComparison.esMayor("basura", "1.0.0"))
        assertFalse(VersionComparison.esMayor("v1.2.3", "basura"))
    }

    @Test
    fun `decider respeta preferencia off y plazo automatico`() {
        val dia = UpdateCheckDecider.INTERVALO_MS
        assertTrue(UpdateCheckDecider.debeComprobar(ahoraMs = dia, ultimoMs = 0, automatico = true))
        assertTrue(UpdateCheckDecider.debeComprobar(ahoraMs = 1, ultimoMs = 0, automatico = true))
        assertFalse(UpdateCheckDecider.debeComprobar(ahoraMs = dia, ultimoMs = 1, automatico = true))
        assertTrue(UpdateCheckDecider.debeComprobar(ahoraMs = 2 * dia, ultimoMs = dia, automatico = true))
        assertFalse(UpdateCheckDecider.debeComprobar(ahoraMs = 3 * dia, ultimoMs = dia, automatico = false))
        assertFalse(UpdateCheckDecider.debeComprobar(ahoraMs = dia, ultimoMs = 2 * dia, automatico = true))
    }
}
