package com.mediabrowser.core.remote.protocol

import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import java.util.UUID

val RemoteJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
}

@Serializable
data class RemoteEnvelope(
    val type: String,
    val id: String = UUID.randomUUID().toString().take(8),
    val ts: Long = System.currentTimeMillis(),
    val payload: JsonElement? = null
) {
    inline fun <reified T> decodePayload(): T? =
        payload?.let { RemoteJson.decodeFromJsonElement<T>(it) }

    companion object {
        inline fun <reified T> of(
            type: String,
            payload: T,
            id: String = UUID.randomUUID().toString().take(8)
        ): RemoteEnvelope =
            RemoteEnvelope(
                type = type,
                id = id,
                ts = System.currentTimeMillis(),
                payload = RemoteJson.encodeToJsonElement(payload)
            )
    }
}

object MessageTypes {
    const val PAIR_REQUEST = "PAIR_REQUEST"
    const val PAIR_SUCCESS = "PAIR_SUCCESS"
    const val PAIR_ERROR = "PAIR_ERROR"
    const val AUTH = "AUTH"
    const val AUTH_OK = "AUTH_OK"
    const val AUTH_ERROR = "AUTH_ERROR"
    const val DPAD_EVENT = "DPAD_EVENT"
    const val TEXT_INPUT = "TEXT_INPUT"
    const val URL_PUSH = "URL_PUSH"
    const val TV_STATE = "TV_STATE"
    const val PING = "PING"
    const val PONG = "PONG"
}

@Serializable
data class PairRequestPayload(
    val code: String,
    val deviceId: String,
    val deviceName: String,
    val platform: String = "android-mobile"
)

@Serializable
data class PairSuccessPayload(
    val authToken: String,
    val tvDeviceId: String,
    val tvName: String
)

@Serializable
data class ErrorPayload(
    val reason: String,
    val message: String? = null
)

@Serializable
data class AuthPayload(
    val deviceId: String,
    val authToken: String
)

@Serializable
enum class DpadKey {
    UP, DOWN, LEFT, RIGHT, OK, BACK, HOME, PLAY_PAUSE, REWIND, FAST_FORWARD
}

@Serializable
enum class KeyAction {
    PRESS, LONG_PRESS
}

@Serializable
data class DpadEventPayload(
    val key: DpadKey,
    val action: KeyAction = KeyAction.PRESS
)

@Serializable
enum class InputTarget {
    ADDRESS_BAR, ACTIVE_FIELD
}

@Serializable
enum class InputMode {
    REPLACE, APPEND
}

@Serializable
data class TextInputPayload(
    val target: InputTarget = InputTarget.ACTIVE_FIELD,
    val text: String,
    val mode: InputMode = InputMode.REPLACE,
    val submit: Boolean = true
)

@Serializable
data class UrlPushPayload(
    val url: String,
    val title: String? = null,
    val openMode: String = "IMMEDIATE"
)

@Serializable
data class TvStatePayload(
    val currentUrl: String = "",
    val pageTitle: String = "",
    val isFullscreenVideo: Boolean = false,
    val isPlaying: Boolean = false,
    val focusedInputActive: Boolean = false,
    val vpnConnected: Boolean = false
)

data class PairingUri(
    val ip: String,
    val port: Int,
    val code: String,
    val name: String
) {
    fun toUriString(): String =
        Uri.Builder()
            .scheme("mbpair")
            .authority("v1")
            .appendQueryParameter("ip", ip)
            .appendQueryParameter("port", port.toString())
            .appendQueryParameter("code", code)
            .appendQueryParameter("name", name)
            .build()
            .toString()

    companion object {
        fun parse(raw: String): PairingUri? = runCatching {
            val uri = Uri.parse(raw.trim())
            if (uri.scheme != "mbpair" || uri.authority != "v1") return null
            val ip = uri.getQueryParameter("ip") ?: return null
            val port = uri.getQueryParameter("port")?.toIntOrNull() ?: return null
            val code = uri.getQueryParameter("code") ?: return null
            val name = uri.getQueryParameter("name") ?: "Fire TV"
            PairingUri(ip = ip, port = port, code = code, name = name)
        }.getOrNull()
    }
}
