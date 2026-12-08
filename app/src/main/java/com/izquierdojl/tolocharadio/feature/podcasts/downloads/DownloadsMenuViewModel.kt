package com.izquierdojl.tolocharadio.feature.podcasts.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.data.repo.DownloadsRepo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Indica si el menú debe ofrecer «Descargas» aunque no haya conexión (FR-002). */
@HiltViewModel
class DownloadsMenuViewModel
    @Inject
    constructor(downloads: DownloadsRepo) : ViewModel() {
        val hasDownloads: StateFlow<Boolean> =
            downloads.all
                .map { it.isNotEmpty() }
                .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    }
