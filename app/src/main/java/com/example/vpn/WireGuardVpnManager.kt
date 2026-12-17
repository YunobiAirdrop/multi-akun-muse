package com.example.vpn

import android.content.Context
import android.content.Intent
import com.example.data.VpnProfileEntity
import com.wireguard.android.backend.Backend
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.StringReader

sealed interface VpnTunnelState {
    data object Disconnected : VpnTunnelState
    data class Connecting(val profileName: String) : VpnTunnelState
    data class Connected(
        val profileId: Long,
        val profileName: String,
        val endpoint: String,
        val rxBytes: Long,
        val txBytes: Long,
        val appOnlyScope: Boolean
    ) : VpnTunnelState
    data class Error(val message: String) : VpnTunnelState
}

class WireGuardVpnManager(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var statsJob: Job? = null

    private val backend: Backend by lazy { GoBackend(appContext) }

    private val _state = MutableStateFlow<VpnTunnelState>(VpnTunnelState.Disconnected)
    val state: StateFlow<VpnTunnelState> = _state.asStateFlow()

    private val activeTunnel = object : Tunnel {
        override fun getName(): String = "usvault_us_wg"

        override fun onStateChange(newState: Tunnel.State) {
            if (newState == Tunnel.State.DOWN) {
                statsJob?.cancel()
                if (_state.value !is VpnTunnelState.Error) {
                    _state.value = VpnTunnelState.Disconnected
                }
            }
        }
    }

    fun prepareVpnPermissionIntent(): Intent? {
        return try {
            GoBackend.VpnService.prepare(appContext)
        } catch (_: Throwable) {
            null
        }
    }

    fun parseAndValidateConfig(rawConfig: String): Result<ConfigSummary> {
        return try {
            val parsed = Config.parse(BufferedReader(StringReader(rawConfig.trim())))
            val endpoints = parsed.peers.mapNotNull { it.endpoint.orElse(null)?.toString() }
            val endpointText = endpoints.firstOrNull() ?: "Peer tanpa endpoint"
            Result.success(
                ConfigSummary(
                    config = parsed,
                    endpointHost = endpointText
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException(e.localizedMessage ?: "Format config WireGuard tidak valid"))
        }
    }

    suspend fun connect(
        profile: VpnProfileEntity,
        appOnlyScope: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        _state.value = VpnTunnelState.Connecting(profile.name)
        try {
            val effectiveConf = applyAppScopeIfNeeded(profile.wireGuardConfig, appOnlyScope)
            val parsedConfig = Config.parse(BufferedReader(StringReader(effectiveConf)))
            backend.setState(activeTunnel, Tunnel.State.UP, parsedConfig)
            val endpoint = parsedConfig.peers
                .firstOrNull()
                ?.endpoint
                ?.orElse(null)
                ?.toString()
                ?: profile.endpointHost

            _state.value = VpnTunnelState.Connected(
                profileId = profile.id,
                profileName = profile.name,
                endpoint = endpoint,
                rxBytes = 0L,
                txBytes = 0L,
                appOnlyScope = appOnlyScope
            )
            startStatsPolling(profile, endpoint, appOnlyScope)
            Result.success(Unit)
        } catch (e: Exception) {
            statsJob?.cancel()
            val msg = e.localizedMessage ?: "Gagal mengaktifkan tunnel WireGuard"
            _state.value = VpnTunnelState.Error(msg)
            Result.failure(e)
        }
    }

    suspend fun disconnect() = withContext(Dispatchers.IO) {
        statsJob?.cancel()
        try {
            backend.setState(activeTunnel, Tunnel.State.DOWN, null)
        } catch (_: Throwable) {
        }
        _state.value = VpnTunnelState.Disconnected
    }

    private fun startStatsPolling(
        profile: VpnProfileEntity,
        endpoint: String,
        appOnlyScope: Boolean
    ) {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                delay(1500L)
                try {
                    val stats = backend.getStatistics(activeTunnel)
                    if (_state.value is VpnTunnelState.Connected) {
                        _state.value = VpnTunnelState.Connected(
                            profileId = profile.id,
                            profileName = profile.name,
                            endpoint = endpoint,
                            rxBytes = stats.totalRx(),
                            txBytes = stats.totalTx(),
                            appOnlyScope = appOnlyScope
                        )
                    }
                } catch (_: Throwable) {
                    break
                }
            }
        }
    }

    private fun applyAppScopeIfNeeded(rawConfig: String, appOnlyScope: Boolean): String {
        if (!appOnlyScope) return rawConfig.trim()
        val hasAppFilter = rawConfig.contains("IncludedApplications", ignoreCase = true) ||
            rawConfig.contains("ExcludedApplications", ignoreCase = true)
        if (hasAppFilter) return rawConfig.trim()

        val lines = rawConfig.trim().lines().toMutableList()
        val interfaceIdx = lines.indexOfFirst { it.trim().equals("[Interface]", ignoreCase = true) }
        return if (interfaceIdx >= 0) {
            lines.add(interfaceIdx + 1, "IncludedApplications = ${appContext.packageName}")
            lines.joinToString("\n")
        } else {
            rawConfig.trim()
        }
    }

    data class ConfigSummary(
        val config: Config,
        val endpointHost: String
    )
}
