package com.izquierdojl.tolocharadio.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.DomainError
import com.izquierdojl.tolocharadio.data.remote.dto.SharedLinkDto
import com.izquierdojl.tolocharadio.data.repo.SharesRepo
import com.izquierdojl.tolocharadio.domain.podcasts.shareMessage
import com.izquierdojl.tolocharadio.feature.podcasts.share.ShareErrorLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val SHARE_NOT_FOUND = "SHARE_NOT_FOUND"

/** Estado de la lista de enlaces compartidos. */
sealed interface SharedLinksState {
    data object Loading : SharedLinksState

    data object Empty : SharedLinksState

    data class Content(val items: List<SharedLinkDto>) : SharedLinksState

    /** [isAuth]: la acción abre la edición del servidor en vez de reintentar. */
    data class Error(
        val message: String,
        val isAuth: Boolean,
    ) : SharedLinksState
}

data class SharedLinksUi(
    val state: SharedLinksState = SharedLinksState.Loading,
    /** Enlace a la espera de confirmar su retirada. */
    val pendingRevoke: SharedLinkDto? = null,
)

/** «Enlaces compartidos»: lista los vigentes y los retira (spec 0076, US4). */
@HiltViewModel
class SharedLinksViewModel
    @Inject
    constructor(
        private val repo: SharesRepo,
        private val logger: ShareErrorLogger,
    ) : ViewModel() {
        private val _ui = MutableStateFlow(SharedLinksUi())
        val ui: StateFlow<SharedLinksUi> = _ui.asStateFlow()

        private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 1)
        val messages: SharedFlow<String> = _messages.asSharedFlow()

        init {
            load()
        }

        fun load() {
            _ui.update { it.copy(state = SharedLinksState.Loading) }
            viewModelScope.launch { refresh() }
        }

        fun askRevoke(link: SharedLinkDto) {
            _ui.update { it.copy(pendingRevoke = link) }
        }

        fun cancelRevoke() {
            _ui.update { it.copy(pendingRevoke = null) }
        }

        fun confirmRevoke() {
            val link = _ui.value.pendingRevoke ?: return
            cancelRevoke()
            viewModelScope.launch {
                when (val result = repo.revoke(link.id)) {
                    is ApiResult.Ok -> refresh()
                    is ApiResult.Err -> onRevokeError(result.error)
                }
            }
        }

        private suspend fun onRevokeError(error: DomainError) {
            logger.log("revoke", error)
            if (error is DomainError.Unauthorized) {
                showError(error)
                return
            }
            _messages.emit(error.shareMessage())
            if (error is DomainError.Rejected && error.code == SHARE_NOT_FOUND) refresh()
        }

        private suspend fun refresh() {
            when (val result = repo.list()) {
                is ApiResult.Ok -> {
                    val items = result.value
                    val state = if (items.isEmpty()) SharedLinksState.Empty else SharedLinksState.Content(items)
                    _ui.update { it.copy(state = state) }
                }
                is ApiResult.Err -> {
                    logger.log("list", result.error)
                    showError(result.error)
                }
            }
        }

        private fun showError(error: DomainError) {
            val state = SharedLinksState.Error(error.shareMessage(), error is DomainError.Unauthorized)
            _ui.update { it.copy(state = state) }
        }
    }
