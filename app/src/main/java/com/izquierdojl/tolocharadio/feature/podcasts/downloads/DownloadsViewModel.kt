package com.izquierdojl.tolocharadio.feature.podcasts.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.data.local.podcasts.DownloadStatus
import com.izquierdojl.tolocharadio.data.repo.DownloadKey
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import com.izquierdojl.tolocharadio.data.repo.key
import com.izquierdojl.tolocharadio.domain.podcasts.DeleteDownloadsUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadItem
import com.izquierdojl.tolocharadio.domain.podcasts.DownloadLibrary
import com.izquierdojl.tolocharadio.domain.podcasts.ObserveDownloadLibraryUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.toEpisode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val FAILED_MESSAGE = "No se pudo completar la descarga. Puedes reintentarla."

/** Estado de la pantalla «Descargas». */
sealed interface DownloadsUiState {
    data object Loading : DownloadsUiState

    data object Empty : DownloadsUiState

    data class Content(
        val library: DownloadLibrary,
        val selection: Set<DownloadKey>,
    ) : DownloadsUiState
}

/** Borrado pendiente de confirmar. */
data class DeleteRequest(
    val keys: Set<DownloadKey>,
    val count: Int,
    val bytes: Long,
    val stopsPlayback: Boolean,
)

/** Lista, selección, borrado y reintento de descargas (spec 0064). */
@HiltViewModel
@Suppress("TooManyFunctions")
class DownloadsViewModel
    @Inject
    constructor(
        observe: ObserveDownloadLibraryUseCase,
        private val delete: DeleteDownloadsUseCase,
        private val downloads: DownloadsRepo,
    ) : ViewModel() {
        private val _ui = MutableStateFlow<DownloadsUiState>(DownloadsUiState.Loading)
        val ui: StateFlow<DownloadsUiState> = _ui.asStateFlow()

        private val _confirm = MutableStateFlow<DeleteRequest?>(null)
        val confirm: StateFlow<DeleteRequest?> = _confirm.asStateFlow()

        private val _message = MutableStateFlow<String?>(null)
        val message: StateFlow<String?> = _message.asStateFlow()

        private var library: DownloadLibrary? = null
        private var selection: Set<DownloadKey> = emptySet()

        init {
            viewModelScope.launch {
                observe().collect { next ->
                    notifyFailures(library, next)
                    library = next
                    selection = selection intersect next.items.map { it.record.key }.toSet()
                    render()
                }
            }
            viewModelScope.launch { downloads.refresh() }
        }

        fun toggleSelection(key: DownloadKey) {
            selection = if (key in selection) selection - key else selection + key
            render()
        }

        fun clearSelection() {
            selection = emptySet()
            render()
        }

        fun requestDelete(keys: Set<DownloadKey>) {
            val items = library?.items.orEmpty().filter { it.record.key in keys }
            if (items.isEmpty()) return
            viewModelScope.launch {
                _confirm.value =
                    DeleteRequest(
                        keys = keys,
                        count = items.size,
                        bytes =
                            items
                                .filter { it.record.status == DownloadStatus.COMPLETE }
                                .sumOf { it.record.sizeBytes ?: 0L },
                        stopsPlayback = delete.stopsPlayback(keys),
                    )
            }
        }

        fun requestDeleteSelected() = requestDelete(selection)

        fun requestDeleteAll() = requestDelete(library?.items.orEmpty().map { it.record.key }.toSet())

        fun cancelDelete() {
            _confirm.value = null
        }

        fun confirmDelete() {
            val request = _confirm.value ?: return
            _confirm.value = null
            clearSelection()
            viewModelScope.launch {
                delete(request.keys)
                _message.value =
                    if (request.count == 1) "Descarga eliminada." else "${request.count} descargas eliminadas."
            }
        }

        fun retry(item: DownloadItem) {
            viewModelScope.launch {
                _message.update { null }
                _message.value =
                    when (val r = downloads.download(item.toEpisode())) {
                        is ApiResult.Ok -> "Descarga iniciada."
                        is ApiResult.Err -> r.error.userMessage()
                    }
            }
        }

        fun clearMessage() {
            _message.value = null
        }

        private fun render() {
            val current = library ?: return
            _ui.value =
                if (current.items.isEmpty()) {
                    DownloadsUiState.Empty
                } else {
                    DownloadsUiState.Content(current, selection)
                }
        }

        /** Avisa de las transferencias que han fallado con la pantalla abierta. */
        private fun notifyFailures(
            previous: DownloadLibrary?,
            next: DownloadLibrary,
        ) {
            val running =
                previous?.items.orEmpty()
                    .filter { it.record.status == DownloadStatus.RUNNING }
                    .map { it.record.key }
                    .toSet()
            if (next.items.any { it.record.key in running && it.record.status == DownloadStatus.FAILED }) {
                _message.value = FAILED_MESSAGE
            }
        }
    }
