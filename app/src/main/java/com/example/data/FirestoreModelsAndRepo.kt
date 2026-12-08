package com.example.data

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.domain.AvatarVisualConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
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

    val auth = FirebaseAuth.getInstance()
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

/**
 * Jetpack Credential Manager Google Sign-In Helper (Separate single-option requests for API 36 safety).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuração de Login Google ausente: default_web_client_id não encontrado")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context as Activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Tipo de credencial inesperado.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Falha ao entrar com o Google")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

// --- FIRESTORE DATA MODELS (1:1 parity with firebase-blueprint.json & firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Truqueiro",
    val skinTone: String = "WARM_TAN",
    val faceShape: String = "CHISELED",
    val hairStyle: String = "SHORT_FADE",
    val hairColor: String = "DARK_BROWN",
    val beardStyle: String = "GOATEE",
    val bodyBuild: String = "ATHLETIC",
    val outfitStyle: String = "SAMBA_SHIRT",
    val outfitColor: String = "EMERALD_GOLD",
    val accessory: String = "AVIATOR_GLASSES",
    val expressionStyle: String = "CONFIDENT_SMIRK",
    val deckTheme: String = "ROYAL_DOURADO",
    val tableTheme: String = "FELTRO_VERDE_BOTECO",
    val cameraSensitivityPercent: Long = 100L,
    val demoCoins: Long = 1000L,
    val matchesPlayed: Long = 0L,
    val matchesWon: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAvatarVisualConfig(): AvatarVisualConfig = AvatarVisualConfig(
        skinTone = skinTone,
        faceShape = faceShape,
        hairStyle = hairStyle,
        hairColor = hairColor,
        beardStyle = beardStyle,
        bodyBuild = bodyBuild,
        outfitStyle = outfitStyle,
        outfitColor = outfitColor,
        accessory = accessory,
        expressionStyle = expressionStyle,
        deckTheme = deckTheme,
        tableTheme = tableTheme
    )
}

@Keep
@IgnoreExtraProperties
data class MatchHistoryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val variant: String = "PAULISTA",
    val mode: String = "TRIO_3V3",
    val environmentId: String = "BOTECO_BAIRRO",
    val roomCode: String = "BOTECO-3D",
    val teamAName: String = "Nossa Equipe",
    val teamBName: String = "Adversários",
    val teamAScore: Long = 0L,
    val teamBScore: Long = 0L,
    val winnerTeam: String = "TEAM_A",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetPlayerId: String = "",
    val targetPlayerName: String = "",
    val actionType: String = "BLOCK",
    val reason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrucoRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val roomCode: String = "",
    val mode: String = "TRIO_3V3",
    val variant: String = "PAULISTA",
    val visibility: String = "PRIVATE",
    val status: String = "WAITING",
    val environmentId: String = "BOTECO_BAIRRO",
    val memberUids: List<String> = emptyList(),
    val seatNames: List<String> = emptyList(),
    val teamAScore: Long = 0L,
    val teamBScore: Long = 0L,
    val currentStakes: Long = 1L,
    val turnSeatIndex: Long = 0L,
    val statePayload: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

/**
 * Firestore Repository strictly using the provisioned enterprise database ID
 * (`R.string.firestore_database_id`) and zero-trust rule-aligned payloads.
 */
class TrucoRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth: FirebaseAuth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário deve estar autenticado com Google Sign-In.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureOrCreateProfile(defaultDisplayName: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = defaultDisplayName.trim().take(40).let {
                    if (it.length < 2) "Truqueiro" else it
                }
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "skinTone" to "WARM_TAN",
                    "faceShape" to "CHISELED",
                    "hairStyle" to "SHORT_FADE",
                    "hairColor" to "DARK_BROWN",
                    "beardStyle" to "GOATEE",
                    "bodyBuild" to "ATHLETIC",
                    "outfitStyle" to "SAMBA_SHIRT",
                    "outfitColor" to "EMERALD_GOLD",
                    "accessory" to "AVIATOR_GLASSES",
                    "expressionStyle" to "CONFIDENT_SMIRK",
                    "deckTheme" to "ROYAL_DOURADO",
                    "tableTheme" to "FELTRO_VERDE_BOTECO",
                    "cameraSensitivityPercent" to 100L,
                    "demoCoins" to 1000L,
                    "matchesPlayed" to 0L,
                    "matchesWon" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAvatarAndPreferences(
        displayName: String,
        avatar: AvatarVisualConfig,
        cameraSensitivityPercent: Int
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val safeName = displayName.trim().take(40).let {
                if (it.length < 2) "Truqueiro" else it
            }
            val safeSens = cameraSensitivityPercent.coerceIn(20, 200).toLong()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to safeName,
                    "skinTone" to avatar.skinTone,
                    "faceShape" to avatar.faceShape,
                    "hairStyle" to avatar.hairStyle,
                    "hairColor" to avatar.hairColor,
                    "beardStyle" to avatar.beardStyle,
                    "bodyBuild" to avatar.bodyBuild,
                    "outfitStyle" to avatar.outfitStyle,
                    "outfitColor" to avatar.outfitColor,
                    "accessory" to avatar.accessory,
                    "expressionStyle" to avatar.expressionStyle,
                    "deckTheme" to avatar.deckTheme,
                    "tableTheme" to avatar.tableTheme,
                    "cameraSensitivityPercent" to safeSens,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMatchHistory(userId: String): Flow<List<MatchHistoryRecord>> = flow {
        val path = "users/$userId/match_history"
        emitAll(
            db.collection("users").document(userId).collection("match_history")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MatchHistoryRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun recordMatchResult(
        variant: String,
        mode: String,
        environmentId: String,
        roomCode: String,
        teamAName: String,
        teamBName: String,
        teamAScore: Int,
        teamBScore: Int,
        winnerTeam: String,
        summary: String,
        currentMatchesPlayed: Long,
        currentMatchesWon: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/match_history"
        return try {
            val uid = requireUserId()
            val historyRef = db.collection("users").document(uid).collection("match_history").document()
            docPath = historyRef.path
            val payload = mapOf(
                "userId" to uid,
                "variant" to variant,
                "mode" to mode,
                "environmentId" to environmentId.take(40),
                "roomCode" to roomCode.take(20).ifBlank { "BOTECO" },
                "teamAName" to teamAName.take(40).ifBlank { "Nossa Equipe" },
                "teamBName" to teamBName.take(40).ifBlank { "Adversários" },
                "teamAScore" to teamAScore.coerceIn(0, 24).toLong(),
                "teamBScore" to teamBScore.coerceIn(0, 24).toLong(),
                "winnerTeam" to if (winnerTeam == "TEAM_B") "TEAM_B" else "TEAM_A",
                "summary" to summary.take(300).ifBlank { "Partida concluída" },
                "createdAt" to FieldValue.serverTimestamp()
            )
            historyRef.set(payload).await()

            val userRef = db.collection("users").document(uid)
            val newPlayed = (currentMatchesPlayed + 1L).coerceIn(0L, 100000L)
            val newWon = (if (winnerTeam == "TEAM_A") currentMatchesWon + 1L else currentMatchesWon)
                .coerceIn(0L, 100000L)
            userRef.update(
                mapOf(
                    "matchesPlayed" to newPlayed,
                    "matchesWon" to newWon,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeModerationLogs(userId: String): Flow<List<ModerationLog>> = flow {
        val path = "users/$userId/moderation_logs"
        emitAll(
            db.collection("users").document(userId).collection("moderation_logs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ModerationLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun submitModerationAction(
        targetPlayerId: String,
        targetPlayerName: String,
        actionType: String,
        reason: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/moderation_logs"
        return try {
            val uid = requireUserId()
            val logRef = db.collection("users").document(uid).collection("moderation_logs").document()
            docPath = logRef.path
            val safeAction = if (actionType == "REPORT") "REPORT" else "BLOCK"
            val payload = mapOf(
                "userId" to uid,
                "targetPlayerId" to targetPlayerId.take(64).ifBlank { "player_unknown" },
                "targetPlayerName" to targetPlayerName.take(40).ifBlank { "Jogador" },
                "actionType" to safeAction,
                "reason" to reason.take(200).ifBlank { "Comportamento inadequado na mesa" },
                "createdAt" to FieldValue.serverTimestamp()
            )
            logRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeMyTrucoRooms(userId: String): Flow<List<TrucoRoom>> = flow {
        val path = "truco_rooms"
        emitAll(
            db.collection("truco_rooms")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        TrucoRoom::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun createOnlineTrucoRoom(
        roomCode: String,
        hostName: String,
        mode: String,
        variant: String,
        visibility: String,
        environmentId: String
    ): Result<String> {
        val cleanCode = roomCode.uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(12).let {
            if (it.length < 4) "TRUCO${(1000..9999).random()}" else it
        }
        var docPath = "truco_rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            val safeHostName = hostName.trim().take(40).let { if (it.length < 2) "Truqueiro" else it }
            val docRef = db.collection("truco_rooms").document(cleanCode)
            docPath = docRef.path
            val payload = mapOf(
                "hostId" to uid,
                "hostName" to safeHostName,
                "roomCode" to cleanCode,
                "mode" to if (mode in listOf("SOLO_1V1", "DUO_2V2", "TRIO_3V3")) mode else "TRIO_3V3",
                "variant" to if (variant == "MINEIRO") "MINEIRO" else "PAULISTA",
                "visibility" to if (visibility == "PUBLIC") "PUBLIC" else "PRIVATE",
                "status" to "WAITING",
                "environmentId" to environmentId.take(40).ifBlank { "BOTECO_BAIRRO" },
                "memberUids" to listOf(uid),
                "seatNames" to listOf(safeHostName),
                "teamAScore" to 0L,
                "teamBScore" to 0L,
                "currentStakes" to if (variant == "MINEIRO") 2L else 1L,
                "turnSeatIndex" to 0L,
                "statePayload" to "AGUARDANDO_JOGADORES",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun joinTrucoRoomByCode(roomCode: String, playerName: String): Result<TrucoRoom> {
        val cleanCode = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        val docPath = "truco_rooms/$cleanCode"
        return try {
            val uid = requireUserId()
            require(cleanCode.length in 4..16) { "Código de sala inválido (use 4 a 16 letras/números)." }
            val docRef = db.collection("truco_rooms").document(cleanCode)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Mesa '$cleanCode' não encontrada."))
            }
            val room = snap.toObject(TrucoRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Erro ao ler dados da mesa."))

            if (uid !in room.memberUids) {
                if (room.status != "WAITING") {
                    return Result.failure(IllegalStateException("Esta mesa já está em andamento ou encerrada."))
                }
                if (room.memberUids.size >= 6) {
                    return Result.failure(IllegalStateException("Esta mesa já está lotada (6 lugares)."))
                }
                val newMembers = (room.memberUids + uid).take(6)
                val safeName = playerName.trim().take(40).ifBlank { "Jogador" }
                val newNames = (room.seatNames + safeName).take(6)
                docRef.update(
                    mapOf(
                        "memberUids" to newMembers,
                        "seatNames" to newNames,
                        "status" to "WAITING",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(room.copy(memberUids = newMembers, seatNames = newNames))
            }
            Result.success(room)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncRoomState(
        roomCode: String,
        status: String,
        teamAScore: Int,
        teamBScore: Int,
        currentStakes: Int,
        turnSeatIndex: Int,
        statePayload: String
    ): Result<Unit> {
        val cleanCode = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (cleanCode.length !in 4..16 || cleanCode == "LOCAL" || cleanCode == "BOTECO-3D") {
            return Result.success(Unit)
        }
        val docPath = "truco_rooms/$cleanCode"
        return try {
            requireUserId()
            val docRef = db.collection("truco_rooms").document(cleanCode)
            docRef.update(
                mapOf(
                    "status" to status,
                    "teamAScore" to teamAScore.coerceIn(0, 24).toLong(),
                    "teamBScore" to teamBScore.coerceIn(0, 24).toLong(),
                    "currentStakes" to currentStakes.coerceIn(1, 12).toLong(),
                    "turnSeatIndex" to turnSeatIndex.coerceIn(0, 5).toLong(),
                    "statePayload" to statePayload.take(1500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
