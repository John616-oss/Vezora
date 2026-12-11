package com.example.data.repository

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.BackupMetadataEntity
import com.example.data.local.VezoraDatabase
import com.example.util.CryptoBackupUtils
import com.example.util.EncryptedEnvelope
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = Firebase.auth
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class CloudBackupRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceLabel: String = "",
    val backupVersion: Long = 1L,
    val recordCount: Long = 0L,
    val checksumSha256: String = "",
    val ivBase64: String = "",
    val saltBase64: String = "",
    val ciphertextBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudBackupRepository(
    private val db: FirebaseFirestore,
    private val localDb: VezoraDatabase,
    private val backupRepository: BackupRepository,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, localDb: VezoraDatabase, backupRepository: BackupRepository) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb = localDb,
        backupRepository = backupRepository
    )

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing Cloud Backup.")
    }

    fun observeCloudBackups(userId: String): Flow<List<CloudBackupRecord>> = flow {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != userId) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/backups"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("backups")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CloudBackupRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun uploadEncryptedBackup(passphrase: String): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backups"
        return try {
            val uid = requireUserId()
            require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
            val snapshot = backupRepository.buildSnapshot()
            val rawJson = json.encodeToString(snapshot)
            val envelope = CryptoBackupUtils.encryptText(rawJson, passphrase)
            require(envelope.ciphertextBase64.length <= 900_000) {
                "Backup exceeds 900KB cloud document size limit. Use local encrypted export."
            }

            val backupId = "backup_${System.currentTimeMillis()}"
            val docRef = db.collection("users").document(uid).collection("backups").document(backupId)
            docPath = docRef.path

            val deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(120).ifEmpty { "Android Device" }
            val payload = mapOf(
                "userId" to uid,
                "deviceLabel" to deviceLabel,
                "backupVersion" to 1,
                "recordCount" to snapshot.totalRecordCount(),
                "checksumSha256" to envelope.checksumSha256,
                "ivBase64" to envelope.ivBase64,
                "saltBase64" to envelope.saltBase64,
                "ciphertextBase64" to envelope.ciphertextBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            localDb.backupMetadataDao().insert(
                BackupMetadataEntity(
                    backupType = "CLOUD_FIRESTORE",
                    fileNameOrDocId = backupId,
                    recordCount = snapshot.totalRecordCount(),
                    checksumSha256 = envelope.checksumSha256
                )
            )
            Result.success(backupId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromCloudBackup(record: CloudBackupRecord, passphrase: String): Result<Int> {
        return try {
            requireUserId()
            val decrypted = CryptoBackupUtils.decryptText(
                EncryptedEnvelope(
                    ivBase64 = record.ivBase64,
                    saltBase64 = record.saltBase64,
                    ciphertextBase64 = record.ciphertextBase64,
                    checksumSha256 = record.checksumSha256
                ),
                passphrase
            )
            val payload = json.decodeFromString<VezoraBackupPayload>(decrypted)
            val count = backupRepository.applySnapshotSafely(payload)
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteCloudBackup(backupId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/backups/$backupId"
        return try {
            val uid = requireUserId()
            require(backupId.isNotBlank()) { "Backup ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("backups").document(backupId)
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
}
