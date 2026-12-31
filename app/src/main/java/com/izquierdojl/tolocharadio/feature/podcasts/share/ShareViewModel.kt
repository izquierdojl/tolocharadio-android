package com.izquierdojl.tolocharadio.feature.podcasts.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.ui.components.ShareTarget
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.domain.podcasts.ResolveSharePodcastUseCase
import com.izquierdojl.tolocharadio.domain.podcasts.ShareContent
import com.izquierdojl.tolocharadio.domain.podcasts.buildEpisodeShare
import com.izquierdojl.tolocharadio.domain.podcasts.buildPodcastShare
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Comparte un episodio o un programa (spec 0076).
 *
 * Resuelve el programa si falta, compone el texto con la URL pública y emite
 * un único [ShareContent] por pulsación; una pulsación nueva cancela la
 * anterior.
 */
@HiltViewModel
class ShareViewModel
    @Inject
    constructor(
        private val resolve: ResolveSharePodcastUseCase,
        private val prefs: InstancePrefs,
    ) : ViewModel() {
        private val eventsChannel = Channel<ShareContent>(Channel.BUFFERED)
        private var shareJob: Job? = null

        val events: Flow<ShareContent> = eventsChannel.receiveAsFlow()

        fun share(target: ShareTarget) {
            shareJob?.cancel()
            shareJob =
                viewModelScope.launch {
                    val serverUrl = prefs.baseUrl.first()
                    val content =
                        when (target) {
                            is ShareTarget.Episode -> {
                                val podcast =
                                    resolve(target.episode.podcastId, target.podcast)
                                buildEpisodeShare(target.episode.title, podcast, serverUrl)
                            }
                            is ShareTarget.Podcast -> {
                                buildPodcastShare(target.podcast, serverUrl)
                            }
                        }
                    eventsChannel.send(content)
                }
        }
    }
