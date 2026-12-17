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
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class CloudVaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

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

    private fun accountsCollection(uid: String) =
        db.collection("users").document(uid).collection("accounts")

    private fun vpnCollection(uid: String) =
        db.collection("users").document(uid).collection("vpn_configs")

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
