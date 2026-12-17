package com.izquierdojl.tolocharadio.data.repo

import app.cash.turbine.test
import com.izquierdojl.tolocharadio.data.remote.api.PodcastsApi
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class EpisodesRepoTest {
    @Test
    fun `invalidateHome emite en homeInvalidated`() =
        runTest {
            val repo = EpisodesRepo(mockk<PodcastsApi>(relaxed = true))

            repo.homeInvalidated.test {
                repo.invalidateHome()
                awaitItem()
            }
        }
}
