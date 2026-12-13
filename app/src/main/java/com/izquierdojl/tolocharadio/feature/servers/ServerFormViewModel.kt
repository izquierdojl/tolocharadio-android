package com.izquierdojl.tolocharadio.feature.servers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.izquierdojl.tolocharadio.core.network.ApiResult
import com.izquierdojl.tolocharadio.core.network.userMessage
import com.izquierdojl.tolocharadio.core.session.TokenStore
import com.izquierdojl.tolocharadio.data.local.InstancePrefs
import com.izquierdojl.tolocharadio.data.repo.servers.ServerRepository
import com.izquierdojl.tolocharadio.domain.servers.AddServerUseCase
import com.izquierdojl.tolocharadio.domain.servers.UpdateServerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Modo del formulario unificado. */
enum class ServerFormMode { ADD, EDIT }

/** Campo del formulario al que puede asociarse un error de validación (FR-010). */
enum class ServerFormField { URL, ALIAS, EMAIL, PASSWORD }

/** Estado UI del formulario unificado de servidor. */
data class ServerFormUi(
    val mode: ServerFormMode = ServerFormMode.ADD,
    val serverId: String? = null,
    val url: String = "",
    val alias: String = "",
    val email: String = "",
    val password: String = "",
    val isSaving: Boolean = false,
    /** Error general del servidor, sin campo claro (banner). */
    val error: String? = null,
    /** Errores de validación de cliente, junto a su campo (FR-010). */
    val fieldErrors: Map<ServerFormField, String> = emptyMap(),
    val saved: Boolean = false,
)

/**
 * Formulario unificado de servidor (alta y edición): URL, alias,
 * email y contraseña. En edición precarga la contraseña enmascarada
 * (FR-002/FR-007).
 */
@HiltViewModel
class ServerFormViewModel
    @Inject
    constructor(
        private val addServer: AddServerUseCase,
        private val updateServer: UpdateServerUseCase,
        private val repository: ServerRepository,
        private val tokens: TokenStore,
        private val prefs: InstancePrefs,
    ) : ViewModel() {
        private val _ui = MutableStateFlow(ServerFormUi())
        val ui: StateFlow<ServerFormUi> = _ui.asStateFlow()

        /** Carga el servidor para editar (incluye credenciales enmascaradas). */
        fun loadForEdit(serverId: String) {
            viewModelScope.launch {
                val server = repository.getById(serverId) ?: return@launch
                val creds = tokens.getCredentials(serverId)
                _ui.value =
                    ServerFormUi(
                        mode = ServerFormMode.EDIT,
                        serverId = serverId,
                        url = server.url,
                        alias = server.alias,
                        email = creds?.email.orEmpty(),
                        password = creds?.password.orEmpty(),
                    )
            }
        }

        fun onUrlChange(url: String) {
            _ui.value = clearFieldError(ServerFormField.URL).copy(url = url)
        }

        fun onAliasChange(alias: String) {
            _ui.value = clearFieldError(ServerFormField.ALIAS).copy(alias = alias)
        }

        fun onEmailChange(email: String) {
            _ui.value = clearFieldError(ServerFormField.EMAIL).copy(email = email)
        }

        fun onPasswordChange(password: String) {
            _ui.value = clearFieldError(ServerFormField.PASSWORD).copy(password = password)
        }

        /** Limpia el error general y solo el del campo que cambia (FR-010). */
        private fun clearFieldError(field: ServerFormField): ServerFormUi =
            _ui.value.copy(error = null, fieldErrors = _ui.value.fieldErrors - field)

        /** Guarda el servidor; valida en cliente y revalida con login. */
        fun save() {
            val state = _ui.value
            val fieldErrors = clientValidation(state)
            if (fieldErrors.isNotEmpty()) {
                _ui.value = state.copy(fieldErrors = fieldErrors, error = null)
                return
            }
            _ui.value = state.copy(isSaving = true, error = null, fieldErrors = emptyMap())
            viewModelScope.launch {
                val result =
                    if (state.mode == ServerFormMode.ADD) {
                        addServer(state.url, state.alias, state.email, state.password)
                    } else {
                        updateServer(state.serverId.orEmpty(), state.alias, state.email, state.password)
                    }
                when (result) {
                    is ApiResult.Ok -> {
                        if (state.mode == ServerFormMode.ADD) {
                            prefs.setBaseUrl(result.value.url)
                            prefs.setSetupDone(true)
                        }
                        _ui.value = _ui.value.copy(isSaving = false, saved = true)
                    }
                    is ApiResult.Err -> {
                        _ui.value =
                            _ui.value.copy(
                                isSaving = false,
                                error = result.error.userMessage(),
                                fieldErrors = emptyMap(),
                            )
                    }
                }
            }
        }

        private fun clientValidation(state: ServerFormUi): Map<ServerFormField, String> =
            buildMap {
                if (state.url.isBlank()) put(ServerFormField.URL, "Escribe la URL del servidor.")
                if (state.alias.isBlank()) put(ServerFormField.ALIAS, "Escribe un alias para el servidor.")
                if (state.email.isBlank()) put(ServerFormField.EMAIL, "Escribe el email de la cuenta.")
                if (state.password.isEmpty()) put(ServerFormField.PASSWORD, "Escribe la contraseña.")
            }
    }
