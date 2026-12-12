package com.izquierdojl.tolocharadio.feature.podcasts.lists

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.izquierdojl.tolocharadio.core.ui.components.TolochaTestTags
import com.izquierdojl.tolocharadio.core.ui.theme.TolochaTheme
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastEpisode
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastListPreview
import com.izquierdojl.tolocharadio.data.remote.dto.PodcastSummary
import com.izquierdojl.tolocharadio.data.remote.dto.SmartListRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Flujo crítico del editor inteligente (spec 0067, US1): plantilla → nombre →
 * vista previa visible antes de guardar; con error, Guardar bloqueado.
 */
class SmartListEditorScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private fun episode(id: Long) = PodcastEpisode(id = id, podcastId = 7L, title = "Episodio $id")

    private fun readyUi(rules: SmartListRules = SmartListRules()) =
        SmartListEditorUi(
            rules = rules,
            preview =
                SmartPreviewState.Ready(
                    rules,
                    PodcastListPreview(totalCount = 3, limit = 200, items = listOf(episode(1), episode(2))),
                ),
        )

    @Test
    fun creaDesdePlantillaYVeLaVistaPreviaAntesDeGuardar() {
        var template: SmartTemplate? = null
        var saved = false
        compose.setContent {
            var ui by remember { mutableStateOf(readyUi(SmartListRules(publishedWithinDays = 7))) }
            TolochaTheme {
                SmartListEditorContent(
                    ui = ui,
                    onBack = {},
                    actions =
                        SmartListEditorActions(
                            onNameChange = { ui = ui.copy(name = it, nameValid = it.isNotBlank()) },
                            onTemplate = { selected ->
                                template = selected
                                val rules =
                                    SmartListRules(publishedWithinDays = 7, sort = "recent")
                                ui =
                                    ui.copy(
                                        template = selected,
                                        rules = rules,
                                        preview =
                                            SmartPreviewState.Ready(
                                                rules,
                                                PodcastListPreview(
                                                    totalCount = 25,
                                                    limit = 200,
                                                    items = listOf(episode(1), episode(2)),
                                                ),
                                            ),
                                    )
                            },
                            onSave = { saved = true },
                        ),
                )
            }
        }

        compose.onNodeWithTag(TolochaTestTags.SMART_TEMPLATE_NOVEDADES).performClick()
        assertEquals(SmartTemplate.NOVEDADES, template)

        compose.onNodeWithTag(TolochaTestTags.SMART_EDITOR_NAME).performTextInput("Novedades")
        compose.onNodeWithTag(TolochaTestTags.SMART_EDITOR_PREVIEW).performScrollTo()
        compose.onNodeWithText("25 episodios cumplirían las reglas").assertIsDisplayed()
        compose.onNodeWithText("Episodio 1").assertIsDisplayed()

        compose
            .onNodeWithTag(TolochaTestTags.SMART_EDITOR_SAVE)
            .performScrollTo()
            .assertIsEnabled()
            .performClick()
        assertTrue(saved)
    }

    @Test
    fun losResultadosAparecenDebajoDelCampoAlEnfocar() {
        val added = mutableListOf<Long>()
        val subs =
            listOf(
                PodcastSummary(id = 1, feedUrl = "https://e/1", title = "Camión Uno"),
                PodcastSummary(id = 2, feedUrl = "https://e/2", title = "Camión Dos"),
            )
        compose.setContent {
            var query by remember { mutableStateOf("") }
            var selected by remember { mutableStateOf<List<Long>>(emptyList()) }
            val suggestions = subs.filter { it.id !in selected && (query.isBlank() || it.title.contains(query, true)) }
            TolochaTheme {
                SmartListEditorContent(
                    ui =
                        SmartListEditorUi(
                            rules = SmartListRules(podcastIds = selected),
                            searchQuery = query,
                            subscriptions = subs,
                            suggestions = suggestions,
                        ),
                    onBack = {},
                    actions =
                        SmartListEditorActions(
                            onSearchQuery = { query = it },
                            onAddPodcast = { id ->
                                added += id
                                selected = selected + id
                            },
                            onRemovePodcast = { id -> selected = selected - id },
                        ),
                )
            }
        }

        // Sin foco no hay resultados ni hueco fijo; al enfocar aparecen debajo.
        compose.onNodeWithText("Camión Uno").assertDoesNotExist()
        compose.onNodeWithTag(TolochaTestTags.SMART_EDITOR_SEARCH).performClick()
        compose.onNodeWithText("Camión Uno").assertIsDisplayed()
        compose.onNodeWithText("Camión Dos").assertIsDisplayed()

        compose.onNodeWithText("Camión Uno").performClick()

        assertEquals(listOf(1L), added)
    }

    @Test
    fun conErrorEnLaVistaPreviaGuardarEstaDeshabilitado() {
        val rules = SmartListRules()
        compose.setContent {
            TolochaTheme {
                SmartListEditorContent(
                    ui =
                        SmartListEditorUi(
                            name = "X",
                            nameValid = true,
                            rules = rules,
                            validationError = "La duración mínima no puede superar la máxima",
                            preview = SmartPreviewState.Failed(rules, "Revisa las reglas"),
                        ),
                    onBack = {},
                    actions = SmartListEditorActions(),
                )
            }
        }

        compose
            .onNodeWithTag(TolochaTestTags.SMART_EDITOR_SAVE)
            .performScrollTo()
            .assertIsNotEnabled()
        compose.onNodeWithText("La duración mínima no puede superar la máxima").assertExists()
    }
}
