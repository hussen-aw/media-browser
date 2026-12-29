package com.mediabrowser.core.vpn

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class VpnProfile(
    val id: String,
    val name: String,
    val endpoint: String
)

sealed interface VpnState {
    data object Disconnected : VpnState
    data object Connecting : VpnState
    data class Connected(val profile: VpnProfile) : VpnState
    data class Error(val message: String) : VpnState
}

interface VpnManager {
    val state: StateFlow<VpnState>
    val profiles: StateFlow<List<VpnProfile>>

    suspend fun importConfig(name: String, rawWireGuardConf: String): Result<VpnProfile>
    suspend fun connect(profileId: String): Result<Unit>
    suspend fun disconnect()
    suspend fun deleteProfile(profileId: String)
}

object LanBypassCidrs {
    val EXCLUDED_IPV4 = listOf(
        "127.0.0.0/8",
        "10.0.0.0/8",
        "172.16.0.0/12",
        "192.168.0.0/16",
        "169.254.0.0/16",
        "224.0.0.0/4"
    )
    val EXCLUDED_IPV6 = listOf(
        "fc00::/7",
        "fe80::/10"
    )
}

class StubVpnManager : VpnManager {
    private val _state = MutableStateFlow<VpnState>(VpnState.Disconnected)
    override val state: StateFlow<VpnState> = _state.asStateFlow()

    private val _profiles = MutableStateFlow<List<VpnProfile>>(emptyList())
    override val profiles: StateFlow<List<VpnProfile>> = _profiles.asStateFlow()

    override suspend fun importConfig(name: String, rawWireGuardConf: String): Result<VpnProfile> =
        Result.failure(UnsupportedOperationException("WireGuard-Import folgt in Phase 2"))

    override suspend fun connect(profileId: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("WireGuard-Tunnel folgt in Phase 2"))

    override suspend fun disconnect() {
        _state.value = VpnState.Disconnected
    }

    override suspend fun deleteProfile(profileId: String) {
        _profiles.value = _profiles.value.filterNot { it.id == profileId }
    }
}
