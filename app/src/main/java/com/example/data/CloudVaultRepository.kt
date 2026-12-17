package com.example.data

import android.content.Context
import com.example.R
import com.example.uslock.UsHub
import com.example.uslock.UsRegionLock
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class DeviceAntiCheatException(
    val boundUsername: String
) : IllegalStateException(
    "Perangkat ini sudah terdaftar ke akun @$boundUsername. Sistem 1-Perangkat Anti-Cheat mencegah pembuatan akun berulang."
)

class CloudVaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val ADMIN_EMAIL = "stokwebyakis@gmail.com"
    }

    fun isCurrentUserAdmin(): Boolean {
        val current = auth.currentUser ?: return false
        return current.isEmailVerified &&
            current.email.equals(ADMIN_EMAIL, ignoreCase = true)
    }

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        }
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Sesi akun Google berubah; operasi ditolak.")
        }
        return uid
    }

    private fun requireAdmin(): String {
        val uid = requireUserId()
        if (!isCurrentUserAdmin()) {
            throw SecurityException("Akses ditolak: hanya akun Admin terverifikasi yang diizinkan.")
        }
        return uid
    }

    private fun accountsCollection(uid: String) =
        db.collection("users").document(uid).collection("accounts")

    private fun vpnCollection(uid: String) =
        db.collection("users").document(uid).collection("vpn_configs")

    fun observeUserProfile(userId: String): Flow<UserVaultProfile?> = flow {
        val uid = requireUserId(userId)
        val docRef = db.collection("users").document(uid)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserVaultProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    suspend fun registerUserWithAntiCheat(
        userId: String,
        username: String,
        email: String,
        deviceHash: String
    ): Result<UserVaultProfile> {
        val cleanUsername = username.trim()
        val userDocPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            require(DeviceSecurityUtil.isValidUsername(cleanUsername)) {
                "Username harus 3–32 karakter (huruf, angka, titik, _ atau -)."
            }
            require(deviceHash.length == 64) { "Identitas perangkat tidak valid." }

            val lockRef = db.collection("device_locks").document(deviceHash)
            val lockSnap = lockRef.get().await()
            val adminUser = isCurrentUserAdmin()

            if (lockSnap.exists()) {
                val existingLock = lockSnap.toObject(
                    DeviceLock::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (existingLock != null && existingLock.ownerUid != uid && !adminUser) {
                    return Result.failure(DeviceAntiCheatException(existingLock.ownerUsername))
                }
            } else {
                lockRef.set(
                    DeviceLock.createPayload(
                        ownerUid = uid,
                        deviceHash = deviceHash,
                        ownerUsername = cleanUsername
                    )
                ).await()
            }

            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                userRef.set(
                    UserVaultProfile.createPayload(
                        userId = uid,
                        username = cleanUsername,
                        email = email,
                        deviceHash = deviceHash
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "username" to cleanUsername,
                        "email" to email.trim().take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val refreshed = userRef.get().await().toObject(
                UserVaultProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserVaultProfile(
                id = uid,
                userId = uid,
                username = cleanUsername,
                email = email,
                planTier = PlanTier.FREE.id,
                deviceHash = deviceHash
            )
            Result.success(refreshed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(e)
        }
    }

    fun observeStoreConfig(): Flow<StorePublicConfig?> = flow {
        requireUserId()
        val docRef = db.collection("public_config").document("store")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        StorePublicConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    fun observeUserOrders(userId: String): Flow<List<PaymentOrder>> = flow {
        val uid = requireUserId(userId)
        val path = "payment_orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createPremiumOrder(
        userId: String,
        username: String,
        email: String,
        gatewayProvider: String,
        paymentNote: String
    ): Result<PaymentOrder> {
        val refCode = "USV-${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"
        val orderId = "ord_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val docRef = db.collection("payment_orders").document(orderId)
        return try {
            val uid = requireUserId(userId)
            val payload = PaymentOrder.createPayload(
                userId = uid,
                username = username.ifBlank { "user" },
                email = email,
                gatewayProvider = gatewayProvider,
                referenceCode = refCode,
                paymentNote = paymentNote.ifBlank { "Permintaan Upgrade Premium Rp 50.000" }
            )
            docRef.set(payload).await()
            val created = PaymentOrder(
                id = orderId,
                userId = uid,
                username = username,
                email = email,
                planTier = PlanTier.PREMIUM.id,
                amountIdr = PlanTier.PREMIUM_PRICE_IDR,
                gatewayProvider = gatewayProvider.ifBlank { "Manual / QRIS" },
                referenceCode = refCode,
                paymentNote = paymentNote,
                status = "PENDING"
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun checkGatewayOrderStatus(
        checkoutUrl: String,
        referenceCode: String
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val trimmed = checkoutUrl.trim()
            if (!trimmed.startsWith("https://")) {
                return@withContext Result.failure(
                    IllegalArgumentException("URL gateway harus HTTPS.")
                )
            }
            val sep = if (trimmed.contains("?")) "&" else "?"
            val targetUrl = "$trimmed${sep}ref=$referenceCode"
            val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8000
                readTimeout = 8000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            val body = runCatching {
                conn.inputStream.bufferedReader().use { it.readText() }
            }.getOrDefault("")
            if (code in 200..299) {
                val parsedStatus = runCatching {
                    JSONObject(body).optString("status", "")
                }.getOrDefault("")
                Result.success(parsedStatus.ifBlank { "HTTP $code terhubung ke gateway" })
            } else {
                Result.failure(IllegalStateException("Gateway merespons HTTP $code"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== ADMIN OPERATIONS ====================

    fun observeAdminConfig(): Flow<AdminGatewayConfig?> = flow {
        requireAdmin()
        val docRef = db.collection("admin_config").document("settings")
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        AdminGatewayConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUsers(): Flow<List<UserVaultProfile>> = flow {
        requireAdmin()
        val path = "users"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserVaultProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllOrders(): Flow<List<PaymentOrder>> = flow {
        requireAdmin()
        val path = "payment_orders"
        emitAll(
            db.collection(path)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PaymentOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllDeviceLocks(): Flow<List<DeviceLock>> = flow {
        requireAdmin()
        val path = "device_locks"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        DeviceLock::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveAdminPasscodeAndDefaults(
        adminUsername: String,
        rawPasscode: String,
        existingConfig: AdminGatewayConfig?
    ): Result<AdminGatewayConfig> {
        val docPath = "admin_config/settings"
        return try {
            requireAdmin()
            val cleanUser = adminUsername.trim().ifEmpty { "yunobi" }.take(32)
            require(rawPasscode.length >= 6) { "Password admin minimal 6 karakter." }
            val salt = DeviceSecurityUtil.generateSalt()
            val hash = DeviceSecurityUtil.sha256WithSalt(salt, rawPasscode)
            val next = (existingConfig ?: AdminGatewayConfig()).copy(
                adminUsername = cleanUser,
                passcodeSalt = salt,
                passcodeHash = hash
            )
            db.collection("admin_config").document("settings")
                .set(next.toPayload())
                .await()
            Result.success(next)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveGatewayConfigs(
        adminConfig: AdminGatewayConfig,
        storeConfig: StorePublicConfig
    ): Result<Unit> {
        val docPath = "admin_config/settings"
        return try {
            requireAdmin()
            val batch = db.batch()
            batch.set(db.collection("admin_config").document("settings"), adminConfig.toPayload())
            batch.set(db.collection("public_config").document("store"), storeConfig.toPayload())
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approveOrderAndUpgradeUser(order: PaymentOrder): Result<Unit> {
        val docPath = "payment_orders/${order.id}"
        return try {
            requireAdmin()
            val batch = db.batch()
            val orderRef = db.collection("payment_orders").document(order.id)
            val userRef = db.collection("users").document(order.userId)
            batch.update(
                orderRef,
                mapOf(
                    "status" to "PAID",
                    "paymentNote" to "Disetujui Admin • Premium Lifetime Aktif",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                userRef,
                mapOf(
                    "planTier" to PlanTier.PREMIUM.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun rejectOrder(orderId: String, reason: String): Result<Unit> {
        val docPath = "payment_orders/$orderId"
        return try {
            requireAdmin()
            db.collection("payment_orders").document(orderId)
                .update(
                    mapOf(
                        "status" to "REJECTED",
                        "paymentNote" to reason.trim().ifEmpty { "Ditolak oleh Admin" }.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setUserPlanTier(targetUserId: String, tier: PlanTier): Result<Unit> {
        val docPath = "users/$targetUserId"
        return try {
            requireAdmin()
            db.collection("users").document(targetUserId)
                .update(
                    mapOf(
                        "planTier" to tier.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resetDeviceLock(deviceHash: String): Result<Unit> {
        val docPath = "device_locks/$deviceHash"
        return try {
            requireAdmin()
            db.collection("device_locks").document(deviceHash).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ==================== USER ACCOUNTS & VPN SYNC ====================

    fun observeCloudAccounts(userId: String): Flow<List<CloudAccountProfile>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            accountsCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudAccountProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCloudVpnConfigs(userId: String): Flow<List<CloudVpnConfig>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/vpn_configs"
        emitAll(
            vpnCollection(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudVpnConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createAccount(userId: String, profile: AccountProfileEntity): Result<Unit> {
        var docPath = "users/$userId/accounts/${profile.profileKey}"
        return try {
            val uid = requireUserId(userId)
            require(profile.profileKey.isNotBlank()) { "Profile key must not be blank" }
            require(profile.slotNumber in 1..AccountRepository.MAX_ACCOUNTS) {
                "Slot number must be between 1 and ${AccountRepository.MAX_ACCOUNTS}"
            }
            val docRef = accountsCollection(uid).document(profile.profileKey)
            docPath = docRef.path
            docRef.set(CloudAccountProfile.createPayload(uid, profile)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun batchCreateAccounts(userId: String, profiles: List<AccountProfileEntity>): Result<Unit> {
        val basePath = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            if (profiles.isEmpty()) return Result.success(Unit)
            profiles.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { profile ->
                    val docRef = accountsCollection(uid).document(profile.profileKey)
                    batch.set(docRef, CloudAccountProfile.createPayload(uid, profile))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun updateProfileFields(
        userId: String,
        profile: AccountProfileEntity
    ): Result<Unit> {
        var docPath = "users/$userId/accounts/${profile.profileKey}"
        return try {
            val uid = requireUserId(userId)
            require(profile.profileKey.isNotBlank()) { "Profile key must not be blank" }
            val docRef = accountsCollection(uid).document(profile.profileKey)
            docPath = docRef.path
            val safeHub = UsHub.fromId(profile.usHubId).id
            val updateMap = mapOf(
                "name" to profile.name.trim().ifEmpty { "Account #${profile.slotNumber}" }.take(120),
                "platformTag" to profile.platformTag.trim().ifEmpty { "Custom" }.take(40),
                "usernameHint" to profile.usernameHint.trim().take(160),
                "accentColorHex" to profile.accentColorHex,
                "lastUrl" to profile.lastUrl.trim().ifEmpty { UsRegionLock.DEFAULT_HOME_URL }.take(1024),
                "lastTitle" to profile.lastTitle.trim().take(200),
                "pinned" to profile.isPinned,
                "desktopMode" to profile.isDesktopMode,
                "usHubId" to safeHub,
                "proxyAddress" to profile.proxyAddress.trim().take(200),
                "hasActiveSession" to profile.hasActiveSession,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.update(updateMap).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                    docRef.set(CloudAccountProfile.createPayload(uid, profile)).await()
                } else {
                    throw e
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAccount(userId: String, profileKey: String): Result<Unit> {
        var docPath = "users/$userId/accounts/$profileKey"
        return try {
            val uid = requireUserId(userId)
            require(profileKey.isNotBlank()) { "Profile key must not be blank" }
            val docRef = accountsCollection(uid).document(profileKey)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveVpnConfig(userId: String, entity: VpnProfileEntity): Result<Unit> {
        val docId = sanitizeVpnDocId(entity)
        var docPath = "users/$userId/vpn_configs/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = vpnCollection(uid).document(docId)
            docPath = docRef.path
            docRef.set(CloudVpnConfig.createPayload(uid, entity)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVpnConfig(userId: String, entity: VpnProfileEntity): Result<Unit> {
        val docId = sanitizeVpnDocId(entity)
        var docPath = "users/$userId/vpn_configs/$docId"
        return try {
            val uid = requireUserId(userId)
            val docRef = vpnCollection(uid).document(docId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeVpnDocId(entity: VpnProfileEntity): String {
        val slug = entity.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(40)
        return "vpn_${slug.ifBlank { "us" }}_${entity.createdAt}"
    }
}
