package com.mediabrowser.core.remote

import com.mediabrowser.core.remote.protocol.*
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString

sealed interface RemoteConnectionState {
    data object Disconnected : RemoteConnectionState
    data object Connecting : RemoteConnectionState
    data class Connected(val tvName: String, val host: String) : RemoteConnectionState
    data class Error(val message: String) : RemoteConnectionState
}

class MobileRemoteClient(
    private val pairingStore: PairingStore,
    private val deviceId: String,
    private val deviceName: String
) {
    private val client = HttpClient(CIO) {
        install(WebSockets)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var connectionJob: Job? = null
    private var activeSession: DefaultClientWebSocketSession? = null

    private val _connectionState = MutableStateFlow<RemoteConnectionState>(RemoteConnectionState.Disconnected)
    val connectionState: StateFlow<RemoteConnectionState> = _connectionState.asStateFlow()

    private val _tvState = MutableStateFlow<TvStatePayload?>(null)
    val tvState: StateFlow<TvStatePayload?> = _tvState.asStateFlow()

    fun connectAndPair(host: String, port: Int, pairingCode: String? = null, fallbackName: String = "Fire TV") {
        disconnect()
        _connectionState.value = RemoteConnectionState.Connecting
        connectionJob = scope.launch {
            try {
                client.webSocket(host = host, port = port, path = "/ws") {
                    activeSession = this
                    val savedToken = pairingStore.getClientToken(host)

                    if (!pairingCode.isNullOrBlank()) {
                        sendEnvelope(
                            RemoteEnvelope.of(
                                type = MessageTypes.PAIR_REQUEST,
                                payload = PairRequestPayload(
                                    code = pairingCode.trim(),
                                    deviceId = deviceId,
                                    deviceName = deviceName
                                )
                            )
                        )
                    } else if (!savedToken.isNullOrBlank()) {
                        sendEnvelope(
                            RemoteEnvelope.of(
                                type = MessageTypes.AUTH,
                                payload = AuthPayload(deviceId = deviceId, authToken = savedToken)
                            )
                        )
                    } else {
                        _connectionState.value = RemoteConnectionState.Error("Kein Pairing-Code oder Token vorhanden")
                        return@webSocket
                    }

                    for (frame in incoming) {
                        if (frame !is Frame.Text) continue
                        val env = runCatching {
                            RemoteJson.decodeFromString<RemoteEnvelope>(frame.readText())
                        }.getOrNull() ?: continue

                        when (env.type) {
                            MessageTypes.PAIR_SUCCESS -> {
                                val res = env.decodePayload<PairSuccessPayload>() ?: continue
                                pairingStore.saveClientToken(host, res.authToken)
                                _connectionState.value = RemoteConnectionState.Connected(res.tvName, host)
                            }
                            MessageTypes.AUTH_OK -> {
                                _connectionState.value = RemoteConnectionState.Connected(fallbackName, host)
                            }
                            MessageTypes.PAIR_ERROR, MessageTypes.AUTH_ERROR -> {
                                val err = env.decodePayload<ErrorPayload>()
                                _connectionState.value = RemoteConnectionState.Error(err?.reason ?: "Authentifizierung fehlgeschlagen")
                            }
                            MessageTypes.TV_STATE -> {
                                _tvState.value = env.decodePayload<TvStatePayload>()
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    _connectionState.value = RemoteConnectionState.Error(e.message ?: "Verbindung fehlgeschlagen")
                }
            } finally {
                activeSession = null
                if (_connectionState.value !is RemoteConnectionState.Error) {
                    _connectionState.value = RemoteConnectionState.Disconnected
                }
            }
        }
    }

    fun sendDpad(key: DpadKey, action: KeyAction = KeyAction.PRESS) {
        sendAsync(RemoteEnvelope.of(MessageTypes.DPAD_EVENT, DpadEventPayload(key, action)))
    }

    fun sendText(text: String, target: InputTarget = InputTarget.ACTIVE_FIELD, submit: Boolean = true) {
        sendAsync(RemoteEnvelope.of(MessageTypes.TEXT_INPUT, TextInputPayload(target = target, text = text, submit = submit)))
    }

    fun pushUrl(url: String, title: String? = null) {
        sendAsync(RemoteEnvelope.of(MessageTypes.URL_PUSH, UrlPushPayload(url = url, title = title)))
    }

    fun disconnect() {
        connectionJob?.cancel()
        connectionJob = null
        activeSession = null
        _connectionState.value = RemoteConnectionState.Disconnected
    }

    private fun sendAsync(envelope: RemoteEnvelope) {
        scope.launch {
            runCatching { activeSession?.sendEnvelope(envelope) }
        }
    }

    private suspend fun DefaultClientWebSocketSession.sendEnvelope(envelope: RemoteEnvelope) {
        send(Frame.Text(RemoteJson.encodeToString(envelope)))
    }
}
