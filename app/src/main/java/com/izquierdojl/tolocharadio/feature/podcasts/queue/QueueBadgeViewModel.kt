package com.izquierdojl.tolocharadio.feature.podcasts.queue

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.data.repo.QueueRepo
import com.izquierdojl.tolocharadio.domain.podcasts.QueueBadge
import com.izquierdojl.tolocharadio.domain.podcasts.queueBadgeFor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Insignia de «a continuación» para la barra inferior (spec 0047, US5).
 * Se refresca al entrar en modo Podcasts y al volver a primer plano;
 * las mutaciones locales ya publican un `QueueState` nuevo.
 */
@HiltViewModel
class QueueBadgeViewModel
    @Inject
    constructor(
        private val queue: QueueRepo,
    ) : ViewModel() {
        val badge: StateFlow<QueueBadge> =
            queue.queue
                .map { queueBadgeFor(it.items) }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(5_000),
                    initialValue = QueueBadge(0),
                )

        /** Recarga la cola; un fallo conserva el último valor conocido. */
        fun refresh() {
            viewModelScope.launch { queue.load() }
        }
    }
