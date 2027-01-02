package com.izquierdojl.tolocharadio.feature.podcasts.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.remote.dto.CreatedShareDto
import com.izquierdojl.tolocharadio.data.repo.ServerBaseUrl
import com.izquierdojl.tolocharadio.data.repo.ShareSubject
import com.izquierdojl.tolocharadio.data.repo.SharesRepo
import com.izquierdojl.tolocharadio.data.repo.SystemRepo
import com.izquierdojl.tolocharadio.domain.podcasts.EpisodeSessionCoordinator
import com.izquierdojl.tolocharadio.domain.podcasts.ResolveSharePodcastUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ShareContent
import com.izquierdojl.tolocharadio.domain.podcasts.buildEpisodeShare
import com.izquierdojl.tolocharadio.domain.podcasts.buildPodcastShare
import com.izquierdojl.tolocharadio.domain.podcasts.isPrivateServer
import com.izquierdojl.tolocharadio.domain.podcasts.shareLinkContent
import com.izquierdojl.tolocharadio.domain.podcasts.shareLinkUrl
import com.izquierdojl.tolocharadio.domain.podcasts.shareMessage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

private const val CAPABILITY_TIMEOUT_MS = 2_000L

/**
 * Comparte un episodio o un programa (spec 0076).
 *
 * Si el servidor admite enlaces compartidos abre el diálogo de creación
 * ([linkUi]); si no, o si no se puede confirmar, emite el texto con la web
 * pública. Cada confirmación crea como máximo un enlace, que no se guarda.
 */
@HiltViewModel
@Suppress("LongParameterList", "TooManyFunctions")
class ShareViewModel
    @Inject
    constructor(
        private val resolve: ResolveSharePodcastUseCase,
        private val prefs: InstancePrefs,
        private val system: SystemRepo,
        private val shares: SharesRepo,
        private val server: ServerBaseUrl,
        private val coordinator: EpisodeSessionCoordinator,
        private val logger: ShareErrorLogger,
    ) : ViewModel() {
        private val eventsChannel = Channel<ShareContent>(Channel.BUFFERED)
        private val editServerChannel = Channel<Unit>(Channel.BUFFERED)
        private val _linkUi = MutableStateFlow<ShareLinkUi>(ShareLinkUi.Hidden)
        private var shareJob: Job? = null
        private var subject: ShareSubject? = null
        private var createdContent: ShareContent? = null

        /** Contenido para abrir el panel de Android, una vez por emisión. */
        val events: Flow<ShareContent> = eventsChannel.receiveAsFlow()

        /** La persona pide revisar el servidor activo tras un fallo de credenciales. */
        val editServerRequests: Flow<Unit> = editServerChannel.receiveAsFlow()

        val linkUi: StateFlow<ShareLinkUi> = _linkUi.asStateFlow()

        fun share(target: ShareTarget) {
            if (_linkUi.value is ShareLinkUi.Creating) return
            shareJob?.cancel()
            shareJob =
                viewModelScope.launch {
                    val sharing = linksAvailable()
                    ensureActive()
                    if (sharing) openDialog(target) else eventsChannel.send(textContent(target))
                }
        }

        fun selectDays(days: Int) = updateChoice { it.copy(days = days) }

        fun selectStart(selected: Boolean) = updateChoice { it.copy(startSelected = selected) }

        /** Crea el enlace; solo actúa mientras se está eligiendo. */
        fun confirm() {
            val choice = _linkUi.value as? ShareLinkUi.Choosing ?: return
            val target = subject ?: return
            _linkUi.value = ShareLinkUi.Creating(choice)
            viewModelScope.launch {
                when (val r = shares.create(target, choice.days)) {
                    is ApiResult.Ok -> onCreated(r.value, choice)
                    is ApiResult.Err -> onFailed(r.error, choice)
                }
            }
        }

        /** Vuelve a abrir el panel con el enlace ya creado. */
        fun shareCreated() {
            val content = createdContent ?: return
            if (_linkUi.value is ShareLinkUi.Created) eventsChannel.trySend(content)
        }

        fun dismiss() {
            if (_linkUi.value is ShareLinkUi.Creating) return
            createdContent = null
            _linkUi.value = ShareLinkUi.Hidden
        }

        fun requestEditServer() {
            val choice = _linkUi.value as? ShareLinkUi.Choosing
            if (choice?.canEditServer != true) return
            dismiss()
            editServerChannel.trySend(Unit)
        }

        private suspend fun linksAvailable(): Boolean {
            val result = withTimeoutOrNull(CAPABILITY_TIMEOUT_MS) { system.podcastCapabilities() }
            return (result as? ApiResult.Ok)?.value?.sharing == true
        }

        private fun openDialog(target: ShareTarget) {
            subject =
                when (target) {
                    is ShareTarget.Episode -> ShareSubject.Episode(target.episode.id)
                    is ShareTarget.Podcast -> ShareSubject.Podcast(target.podcast.id)
                }
            val episodeId = (target as? ShareTarget.Episode)?.episode?.id
            createdContent = null
            _linkUi.value =
                ShareLinkUi.Choosing(
                    startSec = episodeId?.let(coordinator::positionSecOf),
                    privateServer = isPrivateServer(server.value),
                )
        }

        private suspend fun textContent(target: ShareTarget): ShareContent {
            val serverUrl = prefs.baseUrl.first()
            return when (target) {
                is ShareTarget.Episode -> {
                    val podcast = resolve(target.episode.podcastId, target.podcast)
                    buildEpisodeShare(target.episode.title, podcast, serverUrl)
                }
                is ShareTarget.Podcast -> buildPodcastShare(target.podcast, serverUrl)
            }
        }

        private fun updateChoice(change: (ShareLinkUi.Choosing) -> ShareLinkUi.Choosing) {
            val choice = _linkUi.value as? ShareLinkUi.Choosing ?: return
            _linkUi.value = change(choice)
        }

        private suspend fun onCreated(
            created: CreatedShareDto,
            choice: ShareLinkUi.Choosing,
        ) {
            val startSec = choice.startSec.takeIf { choice.startSelected }
            val url = shareLinkUrl(server.value, created.path, startSec)
            val content = shareLinkContent(created.share, url)
            createdContent = content
            _linkUi.value = ShareLinkUi.Created(url, choice.privateServer)
            eventsChannel.send(content)
        }

        private fun onFailed(
            error: DomainError,
            choice: ShareLinkUi.Choosing,
        ) {
            logger.log("create", error)
            _linkUi.value =
                choice.copy(
                    error = error.shareMessage(),
                    canEditServer = error is DomainError.Unauthorized,
                )
        }
    }
