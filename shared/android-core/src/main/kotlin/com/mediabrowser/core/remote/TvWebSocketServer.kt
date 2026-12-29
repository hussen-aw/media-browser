package com.mediabrowser.core.remote

import com.mediabrowser.core.remote.protocol.*
import io.ktor.server.application.*
import io.ktor.server.cio.*
import io.ktor.server.engine.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import java.util.concurrent.CopyOnWriteArraySet
import kotlin.time.Duration.Companion.seconds

sealed interface RemoteCommand {
    data class Dpad(val payload: DpadEventPayload) : RemoteCommand
    data class Text(val payload: TextInputPayload) : RemoteCommand
    data class Url(val payload: UrlPushPayload) : RemoteCommand
}

class TvWebSocketServer(
    private val pairingStore: PairingStore,
    private val tvDeviceId: String,
    private val tvName: String,
    val port: Int = DEFAULT_PORT
) {
    private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private val authenticatedSessions = CopyOnWriteArraySet<WebSocketServerSession>()

    private val _commands = MutableSharedFlow<RemoteCommand>(extraBufferCapacity = 32)
    val commands: SharedFlow<RemoteCommand> = _commands.asSharedFlow()

    private val _connectedClients = MutableStateFlow(0)
    val connectedClients: StateFlow<Int> = _connectedClients.asStateFlow()

    private var latestTvState = TvStatePayload()

    fun start() {
        if (engine != null) return
        engine = embeddedServer(CIO, host = "0.0.0.0", port = port) {
            install(WebSockets) {
                pingPeriod = 15.seconds
                timeout = 30.seconds
                maxFrameSize = Long.MAX_VALUE
            }
            routing {
                webSocket("/ws") {
                    var isAuthenticated = false
                    try {
                        for (frame in incoming) {
                            if (frame !is Frame.Text) continue
                            val envelope = runCatching {
                                RemoteJson.decodeFromString<RemoteEnvelope>(frame.readText())
                            }.getOrNull() ?: continue

                            when (envelope.type) {
                                MessageTypes.PING -> {
                                    sendEnvelope(RemoteEnvelope(type = MessageTypes.PONG, id = envelope.id))
                                }

                                MessageTypes.PAIR_REQUEST -> {
                                    val req = envelope.decodePayload<PairRequestPayload>() ?: continue
                                    val tokenResult = pairingStore.verifyAndIssueToken(req.deviceId, req.code)
                                    tokenResult.onSuccess { token ->
                                        isAuthenticated = true
                                        authenticatedSessions.add(this)
                                        _connectedClients.value = authenticatedSessions.size
                                        sendEnvelope(
                                            RemoteEnvelope.of(
                                                type = MessageTypes.PAIR_SUCCESS,
                                                payload = PairSuccessPayload(token, tvDeviceId, tvName),
                                                id = envelope.id
                                            )
                                        )
                                        sendEnvelope(RemoteEnvelope.of(MessageTypes.TV_STATE, latestTvState))
                                    }.onFailure { err ->
                                        sendEnvelope(
                                            RemoteEnvelope.of(
                                                type = MessageTypes.PAIR_ERROR,
                                                payload = ErrorPayload(reason = err.message ?: "INVALID_CODE"),
                                                id = envelope.id
                                            )
                                        )
                                    }
                                }

                                MessageTypes.AUTH -> {
                                    val req = envelope.decodePayload<AuthPayload>() ?: continue
                                    if (pairingStore.isValidToken(req.deviceId, req.authToken)) {
                                        isAuthenticated = true
                                        authenticatedSessions.add(this)
                                        _connectedClients.value = authenticatedSessions.size
                                        sendEnvelope(RemoteEnvelope(type = MessageTypes.AUTH_OK, id = envelope.id))
                                        sendEnvelope(RemoteEnvelope.of(MessageTypes.TV_STATE, latestTvState))
                                    } else {
                                        sendEnvelope(
                                            RemoteEnvelope.of(
                                                type = MessageTypes.AUTH_ERROR,
                                                payload = ErrorPayload(reason = "INVALID_TOKEN"),
                                                id = envelope.id
                                            )
                                        )
                                    }
                                }

                                MessageTypes.DPAD_EVENT -> if (isAuthenticated) {
                                    envelope.decodePayload<DpadEventPayload>()?.let {
                                        _commands.tryEmit(RemoteCommand.Dpad(it))
                                    }
                                }

                                MessageTypes.TEXT_INPUT -> if (isAuthenticated) {
                                    envelope.decodePayload<TextInputPayload>()?.let {
                                        _commands.tryEmit(RemoteCommand.Text(it))
                                    }
                                }

                                MessageTypes.URL_PUSH -> if (isAuthenticated) {
                                    envelope.decodePayload<UrlPushPayload>()?.let {
                                        _commands.tryEmit(RemoteCommand.Url(it))
                                    }
                                }
                            }
                        }
                    } finally {
                        authenticatedSessions.remove(this)
                        _connectedClients.value = authenticatedSessions.size
                    }
                }
            }
        }.start(wait = false)
    }

    suspend fun broadcastTvState(state: TvStatePayload) {
        latestTvState = state
        val msg = RemoteJson.encodeToString(RemoteEnvelope.of(MessageTypes.TV_STATE, state))
        authenticatedSessions.forEach { session ->
            runCatching { session.send(Frame.Text(msg)) }
        }
    }

    fun stop() {
        engine?.stop(gracePeriodMillis = 500, timeoutMillis = 1500)
        engine = null
        authenticatedSessions.clear()
        _connectedClients.value = 0
    }

    private suspend fun WebSocketServerSession.sendEnvelope(envelope: RemoteEnvelope) {
        send(Frame.Text(RemoteJson.encodeToString(envelope)))
    }

    companion object {
        const val DEFAULT_PORT = 8765
    }
}
