package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.lifecycle.SavedStateHandle
import com.izquierdojl.tolocharadio.MainDispatcherRule
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastList
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListPreview
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import com.izquierdojl.tolocharadio.data.repo.PodcastListDetail
import com.izquierdojl.tolocharadio.data.repo.PodcastListsRepo
import com.izquierdojl.tolocharadio.data.repo.PodcastSubscriptionsRepo
import com.izquierdojl.tolocharadio.domain.podcasts.SmartListRulesValidation
import com.izquierdojl.tolocharadio.domain.podcasts.ValidatePodcastListUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Editor de listas inteligentes (spec 0067, US1/US3): debounce, frescura y guardado. */
class SmartListEditorViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val repo: PodcastListsRepo = mockk()
    private val subscriptionsState = MutableStateFlow<List<PodcastSummary>>(emptyList())
    private val subscriptions: PodcastSubscriptionsRepo =
        mockk {
            every { this@mockk.subscriptions } returns subscriptionsState
            coEvery { list() } coAnswers { ApiResult.Ok(subscriptionsState.value) }
        }

    private fun podcast(
        id: Long,
        title: String = "Podcast $id",
    ) = PodcastSummary(id = id, feedUrl = "https://example.com/$id.xml", title = title)

    private fun episode(id: Long) = PodcastEpisode(id = id, podcastId = 7L, title = "E$id")

    private fun preview(total: Int = 3) =
        PodcastListPreview(totalCount = total, limit = 200, items = listOf(episode(1), episode(2), episode(3)))

    private fun viewModel(
        subscribed: List<PodcastSummary> = emptyList(),
        listId: Long = 0L,
    ): SmartListEditorViewModel {
        subscriptionsState.value = subscribed
        val saved =
            if (listId != 0L) SavedStateHandle(mapOf("listId" to listId)) else SavedStateHandle()
        return SmartListEditorViewModel(saved, repo, subscriptions, ValidatePodcastListUseCase())
    }

    private fun stubPreviewOK() {
        coEvery { repo.preview(any()) } returns ApiResult.Ok(preview())
    }

    @Test
    fun `las plantillas precargan las reglas del contrato`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val vm = viewModel()

            vm.applyTemplate(SmartTemplate.NOVEDADES)
            assertEquals(7, vm.ui.value.rules.publishedWithinDays)
            assertEquals("recent", vm.ui.value.rules.sort)
            assertEquals(SmartTemplate.NOVEDADES, vm.ui.value.template)

            vm.applyTemplate(SmartTemplate.SIN_ESCUCHAR)
            assertEquals(SmartListRulesValidation.templateSinEscuchar, vm.ui.value.rules)
            assertEquals("unplayed", vm.ui.value.rules.status)
        }

    @Test
    fun `cambios rapidos de reglas colapsan en una sola preview tras el debounce`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            var calls = 0
            coEvery { repo.preview(any()) } coAnswers {
                calls++
                ApiResult.Ok(preview())
            }
            val vm = viewModel()

            vm.applyTemplate(SmartTemplate.NOVEDADES)
            vm.setStatus("unplayed")
            vm.setFavoritesOnly(true)
            advanceTimeBy(399)
            assertEquals(0, calls)

            advanceTimeBy(1)
            runCurrent()
            assertEquals(1, calls)
            val ready = vm.ui.value.preview as SmartPreviewState.Ready
            assertEquals("unplayed", ready.rules.status)
            assertTrue(ready.rules.favoritesOnly)
            assertEquals(7, ready.rules.publishedWithinDays)
        }

    @Test
    fun `guardar solo se habilita con preview fresca y nombre valido`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val vm = viewModel()
            assertFalse(vm.ui.value.canSave)

            vm.setName("Mi smart")
            assertFalse(vm.ui.value.canSave)

            advanceTimeBy(400)
            runCurrent()
            assertTrue(vm.ui.value.preview is SmartPreviewState.Ready)
            assertTrue(vm.ui.value.canSave)

            vm.setStatus("completed")
            assertFalse(vm.ui.value.canSave)
        }

    @Test
    fun `preview en error bloquea guardar y muestra el mensaje`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            coEvery { repo.preview(any()) } returns
                ApiResult.Err(DomainError.Rejected("VALIDATION_ERROR", "raw"))
            val vm = viewModel()
            vm.setName("Mi smart")

            advanceTimeBy(400)
            runCurrent()

            val failed = vm.ui.value.preview as SmartPreviewState.Failed
            assertTrue(failed.message.contains("reglas válidas"))
            assertFalse(vm.ui.value.canSave)
        }

    @Test
    fun `la preview conserva el total completo y la pantalla muestra diez`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            coEvery { repo.preview(any()) } returns
                ApiResult.Ok(
                    PodcastListPreview(
                        totalCount = 250,
                        limit = 200,
                        items = (1..200).map { episode(it.toLong()) },
                    ),
                )
            val vm = viewModel()
            vm.setName("Grande")

            advanceTimeBy(400)
            runCurrent()

            val ready = vm.ui.value.preview as SmartPreviewState.Ready
            assertEquals(250, ready.preview.totalCount)
            assertEquals(200, ready.preview.items.size)
            assertEquals(10, SMART_PREVIEW_SHOWN)
        }

    @Test
    fun `el buscador filtra suscripciones sin acentos y acota a ocho`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val subs = (1L..10L).map { podcast(it, "El camión $it") } + podcast(99L, "Otro")
            val vm = viewModel(subs)
            runCurrent()

            vm.setSearchQuery("camion")
            assertEquals(8, vm.ui.value.suggestions.size)
            assertEquals(2, vm.ui.value.suggestionsMoreCount)

            val firstId = vm.ui.value.suggestions.first().id
            vm.addPodcast(firstId)
            assertEquals(listOf(firstId), vm.ui.value.rules.podcastIds)
            assertFalse(vm.ui.value.suggestions.any { it.id == firstId })
            assertFalse(vm.ui.value.hasUnsubscribedSelection)

            vm.removePodcast(firstId)
            assertEquals(emptyList<Long>(), vm.ui.value.rules.podcastIds)
        }

    @Test
    fun `chip no suscrito preexistente se conserva y avisa`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val vm = viewModel(listOf(podcast(1L)))
            runCurrent()

            vm.addPodcast(99L)
            assertTrue(vm.ui.value.hasUnsubscribedSelection)

            vm.removePodcast(99L)
            assertFalse(vm.ui.value.hasUnsubscribedSelection)
        }

    @Test
    fun `la duracion en minutos se envia en segundos y al crear va el objeto completo`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val rulesSlot = slot<SmartListRules>()
            val created =
                PodcastList(
                    id = 5L,
                    name = "Mi smart",
                    kind = "smart",
                    rules = SmartListRules(),
                )
            coEvery { repo.createSmart(any(), any(), any()) } coAnswers {
                rulesSlot.captured = thirdArg()
                ApiResult.Ok(created)
            }
            val vm = viewModel()
            vm.setName("Mi smart")
            vm.setMinMinutes(10)
            vm.setMaxMinutes(30)
            assertEquals(600, vm.ui.value.rules.minDurationSec)
            assertEquals(1800, vm.ui.value.rules.maxDurationSec)

            advanceTimeBy(400)
            runCurrent()
            vm.save()
            advanceUntilIdle()

            assertTrue(vm.ui.value.done)
            assertEquals(600, rulesSlot.captured.minDurationSec)
            assertEquals(1800, rulesSlot.captured.maxDurationSec)
            assertEquals(vm.ui.value.rules, rulesSlot.captured)
        }

    @Test
    fun `en edicion solo se guardan las reglas conservando el id`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val existingRules = SmartListRules(status = "in_progress", limit = 25)
            coEvery { repo.detail(9L) } returns
                ApiResult.Ok(
                    PodcastListDetail(
                        PodcastList(
                            id = 9L,
                            name = "Smart",
                            description = "Desc",
                            revision = 3,
                            kind = "smart",
                            rules = existingRules,
                        ),
                    ),
                )
            coEvery { repo.updateSmartRules(9L, any()) } returns
                ApiResult.Ok(
                    PodcastList(
                        id = 9L,
                        name = "Smart",
                        revision = 4,
                        kind = "smart",
                        rules = existingRules,
                    ),
                )
            val vm = viewModel(listId = 9L)
            advanceTimeBy(400)
            runCurrent()

            assertTrue(vm.ui.value.editMode)
            assertEquals("Smart", vm.ui.value.name)
            assertEquals(existingRules, vm.ui.value.rules)
            assertTrue(vm.ui.value.canSave)

            vm.save()
            advanceUntilIdle()

            assertTrue(vm.ui.value.done)
            coVerify(exactly = 1) { repo.updateSmartRules(9L, existingRules) }
            coVerify(exactly = 0) { repo.createSmart(any(), any(), any()) }
        }

    @Test
    fun `error al guardar en edicion no marca done y muestra el mensaje`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            coEvery { repo.detail(9L) } returns
                ApiResult.Ok(
                    PodcastListDetail(
                        PodcastList(id = 9L, name = "Smart", kind = "smart", rules = SmartListRules()),
                    ),
                )
            coEvery { repo.updateSmartRules(9L, any()) } returns
                ApiResult.Err(DomainError.Rejected("VALIDATION_ERROR", "raw"))
            val vm = viewModel(listId = 9L)
            advanceTimeBy(400)
            runCurrent()

            vm.save()
            advanceUntilIdle()

            assertFalse(vm.ui.value.done)
            assertTrue(vm.ui.value.nameError!!.contains("reglas válidas"))
            assertNull(vm.ui.value.formError)
        }

    @Test
    fun `sin preview fresca la validacion espejo tambien bloquea`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            stubPreviewOK()
            val vm = viewModel()
            vm.setName("Mi smart")
            vm.setMinMinutes(30)
            vm.setMaxMinutes(10)

            assertEquals(
                "La duración mínima no puede superar la máxima",
                vm.ui.value.validationError,
            )
            assertFalse(vm.ui.value.canSave)
            assertNull(vm.ui.value.validationError?.takeIf { it.isBlank() })
        }
}
