package com.example.tempmail

import android.content.Context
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

class TempMailManager(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _preferredProvider = MutableStateFlow(
        TempMailProvider.fromId(prefs.getString(KEY_PROVIDER, TempMailProvider.MAIL_TM.id))
    )
    val preferredProvider: StateFlow<TempMailProvider> = _preferredProvider.asStateFlow()

    private val _account = MutableStateFlow(loadSavedAccount())
    val account: StateFlow<TempMailAccount?> = _account.asStateFlow()

    private val _messages = MutableStateFlow<List<TempMailMessage>>(emptyList())
    val messages: StateFlow<List<TempMailMessage>> = _messages.asStateFlow()

    private val _selectedMessage = MutableStateFlow<TempMailMessage?>(null)
    val selectedMessage: StateFlow<TempMailMessage?> = _selectedMessage.asStateFlow()

    private val _latestOtp = MutableStateFlow<String?>(null)
    val latestOtp: StateFlow<String?> = _latestOtp.asStateFlow()

    private val _latestOtpMessageId = MutableStateFlow<String?>(null)
    val latestOtpMessageId: StateFlow<String?> = _latestOtpMessageId.asStateFlow()

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _isPolling = MutableStateFlow(false)
    val isPolling: StateFlow<Boolean> = _isPolling.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val seenMessageIds = mutableSetOf<String>()
    private var hasCompletedInitialPoll = false
    private var pollJob: Job? = null

    init {
        TempMailNotificationHelper.ensureChannel(appContext)
        if (_account.value != null) {
            startPolling()
        }
    }

    fun setProvider(provider: TempMailProvider) {
        _preferredProvider.value = provider
        prefs.edit().putString(KEY_PROVIDER, provider.id).apply()
    }

    suspend fun ensureAccountReady(): Result<TempMailAccount> {
        val current = _account.value
        if (current != null && current.address.isNotBlank() && current.token.isNotBlank()) {
            startPolling()
            return Result.success(current)
        }
        return generateNewAddressSuspend()
    }

    fun generateNewAddress(customPrefix: String? = null) {
        scope.launch {
            generateNewAddressSuspend(customPrefix)
        }
    }

    suspend fun generateNewAddressSuspend(customPrefix: String? = null): Result<TempMailAccount> {
        _isLoading.value = true
        _errorMessage.value = null
        val res = TempMailApiClient.createRandomAccount(_preferredProvider.value, customPrefix)
        res.onSuccess { newAccount ->
            _account.value = newAccount
            saveAccount(newAccount)
            _messages.value = emptyList()
            _selectedMessage.value = null
            _latestOtp.value = null
            _latestOtpMessageId.value = null
            _unreadCount.value = 0
            seenMessageIds.clear()
            hasCompletedInitialPoll = true
            _statusMessage.value = "Temp Mail aktif (${newAccount.provider.label}): ${newAccount.address}"
            startPolling()
        }.onFailure { err ->
            _errorMessage.value = err.message ?: "Gagal membuat Temp Mail baru"
        }
        _isLoading.value = false
        return res
    }

    fun startPolling() {
        if (pollJob?.isActive == true) return
        if (_account.value == null) return
        _isPolling.value = true
        pollJob = scope.launch {
            while (isActive) {
                val acc = _account.value ?: break
                pollOnce(acc, manual = false)
                delay(POLL_INTERVAL_MS)
            }
            _isPolling.value = false
        }
    }

    fun stopPolling() {
        pollJob?.cancel()
        pollJob = null
        _isPolling.value = false
    }

    fun refreshNow() {
        val acc = _account.value ?: return
        scope.launch {
            pollOnce(acc, manual = true)
        }
    }

    fun clearStatusAndError() {
        _statusMessage.value = null
        _errorMessage.value = null
    }

    fun clearLatestOtp() {
        _latestOtp.value = null
        _latestOtpMessageId.value = null
    }

    fun openMessage(message: TempMailMessage) {
        val acc = _account.value ?: return
        _selectedMessage.value = message
        scope.launch {
            _isLoading.value = true
            val res = TempMailApiClient.fetchMessageDetail(acc, message.id)
            res.onSuccess { full ->
                _selectedMessage.value = full
                _messages.value = _messages.value.map { if (it.id == full.id) full.copy(seen = true) else it }
                if (!full.detectedOtp.isNullOrBlank()) {
                    _latestOtp.value = full.detectedOtp
                    _latestOtpMessageId.value = full.id
                }
            }.onFailure { err ->
                if (err is TempMailApiClient.UnauthorizedException) {
                    val refreshed = TempMailApiClient.refreshToken(acc)
                    refreshed.onSuccess { newToken ->
                        val updatedAcc = acc.copy(token = newToken)
                        _account.value = updatedAcc
                        saveAccount(updatedAcc)
                        TempMailApiClient.fetchMessageDetail(updatedAcc, message.id).onSuccess { full ->
                            _selectedMessage.value = full
                        }
                    }
                } else {
                    _errorMessage.value = err.message ?: "Gagal membuka isi email"
                }
            }
            _isLoading.value = false
        }
    }

    fun closeMessageDetail() {
        _selectedMessage.value = null
    }

    fun deleteMessage(messageId: String) {
        val acc = _account.value ?: return
        scope.launch {
            TempMailApiClient.deleteMessage(acc, messageId).onSuccess {
                _messages.value = _messages.value.filterNot { it.id == messageId }
                if (_selectedMessage.value?.id == messageId) {
                    _selectedMessage.value = null
                }
                if (_latestOtpMessageId.value == messageId) {
                    _latestOtp.value = null
                    _latestOtpMessageId.value = null
                }
                _statusMessage.value = "Email dihapus dari inbox Temp Mail"
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Gagal menghapus email"
            }
        }
    }

    fun markAllRead() {
        _unreadCount.value = 0
    }

    private suspend fun pollOnce(account: TempMailAccount, manual: Boolean) {
        if (manual) {
            _isLoading.value = true
            _errorMessage.value = null
        }
        var activeAcc = account
        var result = TempMailApiClient.fetchMessages(activeAcc)
        if (result.exceptionOrNull() is TempMailApiClient.UnauthorizedException) {
            val tokenRes = TempMailApiClient.refreshToken(activeAcc)
            val newToken = tokenRes.getOrNull()
            if (!newToken.isNullOrBlank()) {
                activeAcc = activeAcc.copy(token = newToken)
                _account.value = activeAcc
                saveAccount(activeAcc)
                result = TempMailApiClient.fetchMessages(activeAcc)
            }
        }

        result.onSuccess { list ->
            val brandNew = list.filter { it.id !in seenMessageIds }
            if (brandNew.isNotEmpty()) {
                // Enrich new messages with full body so OTP extraction is accurate even if intro omits the code
                val enrichedList = list.map { msg ->
                    if (msg.id in brandNew.map { it.id }.toSet() && msg.detectedOtp.isNullOrBlank()) {
                        TempMailApiClient.fetchMessageDetail(activeAcc, msg.id).getOrDefault(msg)
                    } else {
                        msg
                    }
                }
                _messages.value = enrichedList
                val enrichedNew = enrichedList.filter { it.id !in seenMessageIds }
                seenMessageIds.addAll(enrichedList.map { it.id })

                if (hasCompletedInitialPoll) {
                    _unreadCount.value = _unreadCount.value + enrichedNew.size
                    val newestOtpMsg = enrichedNew.firstOrNull { !it.detectedOtp.isNullOrBlank() }
                    if (newestOtpMsg != null) {
                        _latestOtp.value = newestOtpMsg.detectedOtp
                        _latestOtpMessageId.value = newestOtpMsg.id
                        _statusMessage.value = "OTP masuk dari Temp Mail: ${newestOtpMsg.detectedOtp}"
                    }
                    enrichedNew.take(3).forEach { msg ->
                        TempMailNotificationHelper.showIncomingMailNotification(
                            context = appContext,
                            message = msg,
                            emailAddress = activeAcc.address
                        )
                    }
                } else {
                    val newestExistingOtp = enrichedList.firstOrNull { !it.detectedOtp.isNullOrBlank() }
                    if (newestExistingOtp != null && _latestOtp.value.isNullOrBlank()) {
                        _latestOtp.value = newestExistingOtp.detectedOtp
                        _latestOtpMessageId.value = newestExistingOtp.id
                    }
                }
            } else {
                _messages.value = list
            }
            hasCompletedInitialPoll = true
        }.onFailure { err ->
            if (manual) {
                _errorMessage.value = err.message ?: "Gagal memeriksa inbox Temp Mail"
            }
        }

        if (manual) {
            _isLoading.value = false
        }
    }

    private fun saveAccount(account: TempMailAccount) {
        prefs.edit()
            .putString(KEY_ID, account.id)
            .putString(KEY_ADDRESS, account.address)
            .putString(KEY_PASSWORD, account.password)
            .putString(KEY_TOKEN, account.token)
            .putString(KEY_ACCOUNT_PROVIDER, account.provider.id)
            .putLong(KEY_CREATED_AT, account.createdAtMs)
            .apply()
    }

    private fun loadSavedAccount(): TempMailAccount? {
        val address = prefs.getString(KEY_ADDRESS, null)?.takeIf { it.isNotBlank() } ?: return null
        val password = prefs.getString(KEY_PASSWORD, null)?.takeIf { it.isNotBlank() } ?: return null
        val token = prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        return TempMailAccount(
            id = prefs.getString(KEY_ID, "").orEmpty(),
            address = address,
            password = password,
            token = token,
            provider = TempMailProvider.fromId(prefs.getString(KEY_ACCOUNT_PROVIDER, TempMailProvider.MAIL_TM.id)),
            createdAtMs = prefs.getLong(KEY_CREATED_AT, System.currentTimeMillis())
        )
    }

    companion object {
        private const val PREFS_NAME = "usvault_tempmail_prefs"
        private const val KEY_PROVIDER = "preferred_provider"
        private const val KEY_ID = "account_id"
        private const val KEY_ADDRESS = "account_address"
        private const val KEY_PASSWORD = "account_password"
        private const val KEY_TOKEN = "account_token"
        private const val KEY_ACCOUNT_PROVIDER = "account_provider"
        private const val KEY_CREATED_AT = "account_created_at"
        private const val POLL_INTERVAL_MS = 4000L
    }
}
