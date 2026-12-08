package com.izquierdojl.tolocharadio.feature.podcasts.downloads

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadRecord
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Visibilidad de «Descargas» en el menú (spec 0064, FR-002). */
class DownloadsMenuViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val stored = MutableStateFlow<List<DownloadRecord>>(emptyList())
    private val repo: DownloadsRepo = mockk { every { all } returns stored }

    @Test
    fun `hay descargas mientras quede alguna de cualquier servidor`() =
        runTest {
            DownloadsMenuViewModel(repo).hasDownloads.test {
                assertFalse(awaitItem())
                stored.value = listOf(DownloadRecord("otro", 1, -1, DownloadStatus.FAILED, null, 0))
                assertTrue(awaitItem())
                stored.value = emptyList()
                assertFalse(awaitItem())
            }
        }
}
